#!/usr/bin/env python3
"""Gives an address to the restaurants of a restaurants.geojsonseq.gz that have no street in OpenStreetMap.

Usage: fill_addresses.py in.gz out.gz. Run on a developer machine, never on the server. Standard library only.
Free service, no key: the reverse geocoding of the Base Adresse Nationale (https://data.geopf.fr/geocodage/reverse/csv/),
which gives the nearest address of each point. The address is written as addr:* tags, where OpenStreetMap has none;
what OpenStreetMap holds is never replaced.

shortcut: the nearest address is taken when it is within 60 m, so a restaurant at a corner can get the street next
to its own; the Base Adresse Nationale is under the Licence Ouverte 2.0 (credit it where the data is credited).
"""
import argparse
import csv
import gzip
import io
import json
import sys
import time
import urllib.request
import uuid
from pathlib import Path

API = "https://data.geopf.fr/geocodage/reverse/csv/"
MAX_DISTANCE_METRES = 60
CHUNK = 5000
STREET_TAGS = ("addr:street", "contact:street")


def key_of(lat, lon):
    return f"{lat},{lon}"


def parse_csv(text):
    """{id: address} of the rows the geocoder answered, with the distance in metres."""
    answers = {}
    for row in csv.DictReader(io.StringIO(text)):
        if row.get("result_status") == "ok" and row.get("result_street") and row.get("result_distance"):
            answers[row["id"]] = {"housenumber": row.get("result_housenumber"), "street": row["result_street"],
                                  "postcode": row.get("result_postcode"), "city": row.get("result_city"),
                                  "distance": int(float(row["result_distance"]))}
    return answers


def geocode(points):
    """Asks the Base Adresse Nationale, chunk by chunk, for the nearest address of each (key, lat, lon)."""
    answers = {}
    for start in range(0, len(points), CHUNK):
        chunk = points[start:start + CHUNK]
        body = io.StringIO()
        writer = csv.writer(body)
        writer.writerow(["id", "lat", "lon"])
        writer.writerows(chunk)
        boundary = uuid.uuid4().hex
        parts = [("data", "points.csv", body.getvalue()), ("lat", None, "lat"), ("lon", None, "lon")]
        payload = b"".join(
            f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"'
            f'{f"; filename={chr(34)}{file}{chr(34)}" if file else ""}\r\n\r\n{value}\r\n'.encode()
            for name, file, value in parts) + f"--{boundary}--\r\n".encode()
        for attempt in range(4):
            try:
                request = urllib.request.Request(
                    API, payload, {"Content-Type": f"multipart/form-data; boundary={boundary}",
                                   "User-Agent": "RecoResto/0.1 (data check)"})
                with urllib.request.urlopen(request, timeout=300) as response:
                    answers.update(parse_csv(response.read().decode()))
                break
            except OSError as error:  # network failure or HTTP error; the restaurants of the chunk are left as they are
                print(f"chunk {start}: {error}", file=sys.stderr)
                time.sleep(5 * (attempt + 1))
        print(f"{min(start + CHUNK, len(points))} of {len(points)} points asked", file=sys.stderr)
    return answers


def point_of(feature):
    """(lat, lon) of a point feature whose tags hold no street, else None."""
    tags = feature.get("properties", {})
    geometry = feature.get("geometry", {})
    if geometry.get("type") != "Point" or any(tags.get(tag) for tag in STREET_TAGS):
        return None
    lon, lat = geometry["coordinates"][:2]
    return lat, lon


def fill_addresses(source, target, geocoder):
    counts = {"restaurants": 0, "asked": 0, "filled": 0}
    wanted = {}
    with gzip.open(source, "rb") as reader:
        for line in reader:
            if line.startswith(b"\x1e"):
                try:
                    point = point_of(json.loads(line[1:]))
                except (ValueError, KeyError, TypeError):
                    continue
                if point:
                    wanted.setdefault(key_of(*point), point)
    answers = geocoder([(key, lat, lon) for key, (lat, lon) in wanted.items()])
    counts["asked"] = len(wanted)
    temporary = Path(str(target) + ".tmp")
    with gzip.open(source, "rb") as reader, gzip.open(temporary, "wb") as writer:
        for line in reader:
            if line.startswith(b"\x1e"):
                counts["restaurants"] += 1
                try:
                    feature = json.loads(line[1:])
                    point = point_of(feature)
                    found = answers.get(key_of(*point)) if point else None
                    if found and found["distance"] <= MAX_DISTANCE_METRES:
                        for tag, value in (("housenumber", found["housenumber"]), ("street", found["street"]),
                                           ("postcode", found["postcode"]), ("city", found["city"])):
                            if value and not feature["properties"].get(f"addr:{tag}"):
                                feature["properties"][f"addr:{tag}"] = value
                        line = b"\x1e" + json.dumps(feature, ensure_ascii=False).encode() + b"\n"
                        counts["filled"] += 1
                except (ValueError, KeyError, TypeError):
                    pass
            writer.write(line)
    temporary.replace(target)
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    args = parser.parse_args()
    print(fill_addresses(args.source, args.target, geocode))


if __name__ == "__main__":
    main()
