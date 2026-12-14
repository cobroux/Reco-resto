#!/usr/bin/env python3
"""Drops from a restaurants.geojsonseq.gz the restaurants without SIRET whose address is held only by closed businesses.

Usage: drop_closed_nearby.py in.gz out.gz [--cache nearby-cache.jsonl]. Run on a developer machine, never on the server.
Complements drop_closed.py, which checks the restaurants that carry a ref:FR:SIRET. Standard library only. Free API,
no key: https://recherche-entreprises.api.gouv.fr/near_point (restaurants, bars and caterers registered within 50 m).

A restaurant is dropped when Sirene knows a closed establishment at its spot and no open one, and that closure is
confirmed (see confirmed(): similar name, or closed since 2021). Anything else (nothing registered there, an open
establishment, an old closure under another name, a crowded answer, a network failure) keeps the restaurant. The answers are kept
in the cache file with the closed establishments found, so an interrupted run resumes and the choice can be reviewed.

shortcut: no name comparison, only the place. A new restaurant that opened in a closed one's premises, registered under
another activity code or not registered yet, is dropped although it exists. Check a sample before deploying the file.
"""
import argparse
import gzip
import json
import math
import sys
import threading
import re
import time
import unicodedata
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from drop_closed import PAUSE_SECONDS, sirets_of

API = "https://recherche-entreprises.api.gouv.fr/near_point"
ACTIVITIES = "56.10A,56.10B,56.30Z"  # restaurants, fast food, bars
RADIUS_METRES = 50
PER_PAGE = 25
RECENT_FROM = "2021-01-01"  # a closure this recent is trusted without a name match


def metres_between(lat1, lon1, lat2, lon2):
    x = math.radians(lon2 - lon1) * math.cos(math.radians((lat1 + lat2) / 2))
    return 6371000 * math.hypot(x, math.radians(lat2 - lat1))


def classify(data, lat, lon):
    """('open' | 'closed' | 'none' | '?', closed establishments) from a near_point answer."""
    results = data.get("results", [])
    if data.get("total_results", len(results)) > len(results):
        return "?", []
    seen, opened, closed = set(), False, []
    for company in results:
        for establishment in [company.get("siege") or {}] + (company.get("matching_etablissements") or []):
            siret = establishment.get("siret")
            try:
                place = float(establishment["latitude"]), float(establishment["longitude"])
            except (KeyError, TypeError, ValueError):
                continue
            if siret in seen or metres_between(lat, lon, *place) > RADIUS_METRES:
                continue
            seen.add(siret)
            if establishment.get("etat_administratif") == "A":
                opened = True
            elif establishment.get("etat_administratif") == "F":
                closed.append({"siret": siret, "closed": establishment.get("date_fermeture"),
                               "name": company.get("nom_complet")})
    if opened:
        return "open", []
    return ("closed", closed) if closed else ("none", [])


GENERIC = {"chez", "restaurant", "pizzeria", "pizza", "brasserie", "creperie", "cafe", "bistro", "bistrot", "grill",
           "kebab", "burger", "snack", "sushi", "cuisine", "maison", "relais", "auberge", "hotel", "place", "tabac"}


def words(text):
    plain = unicodedata.normalize("NFKD", (text or "").lower()).encode("ascii", "ignore").decode()
    return set(re.findall(r"[a-z]{4,}", plain)) - GENERIC


def confirmed(name, closed):
    """True when the closed establishments really look like this restaurant: same word in the names, or closed recently.

    shortcut: Sirene often holds the owner's name, not the sign, so the name test misses real matches; the recent-closure
    test covers most of them. An old closure with another name is kept. Raise RECENT_FROM as the data ages.
    """
    return any(words(name) & words(c.get("name")) or (c.get("closed") or "") >= RECENT_FROM for c in closed)


def nearby_status(lat, lon):
    url = f"{API}?lat={lat}&long={lon}&radius={RADIUS_METRES / 1000}&activite_principale={ACTIVITIES}&per_page={PER_PAGE}"
    for attempt in range(4):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "RecoResto/0.1 (data check)"})
            with urllib.request.urlopen(request, timeout=30) as response:
                return classify(json.load(response), lat, lon)
        except urllib.error.HTTPError as e:
            if e.code != 429:
                return "?", []
            time.sleep(5 * (attempt + 1))
        except (OSError, json.JSONDecodeError):  # network failure; socket.timeout is not a TimeoutError before Python 3.10
            time.sleep(2 * (attempt + 1))
    return "?", []


def point_of(line):
    """(lat, lon) of a record line that has no SIRET and a point geometry, else None."""
    if sirets_of(line):
        return None
    try:
        geometry = json.loads(line[1:])["geometry"]
        lon, lat = geometry["coordinates"][:2]
        return (lat, lon) if geometry["type"] == "Point" else None
    except (ValueError, KeyError, TypeError):
        return None


def name_of(line):
    try:
        return json.loads(line[1:])["properties"].get("name")
    except (ValueError, KeyError):
        return None


def key_of(lat, lon):
    return f"{lat},{lon}"


def load_cache(path):
    cache = {}
    if path.exists():
        for line in path.read_text().splitlines():
            try:
                entry = json.loads(line)
                cache[entry["key"]] = (entry["state"], entry["closed"])
            except (json.JSONDecodeError, KeyError):
                continue
    return cache


def prefetch(source, status, cache_path, workers=5, pause=PAUSE_SECONDS):
    """Asks Sirene, in parallel but within its rate limit, for each spot of the file not in the cache yet."""
    seen = set(load_cache(cache_path))
    wanted = []
    with gzip.open(source, "rb") as reader:
        for line in reader:
            point = point_of(line) if line.startswith(b"\x1e") else None
            if point and key_of(*point) not in seen:
                seen.add(key_of(*point))
                wanted.append(point)
    lock = threading.Lock()
    next_slot = [time.monotonic()]
    answers = {}

    def ask(point):
        with lock:
            now = time.monotonic()
            slot = max(next_slot[0], now)
            next_slot[0] = slot + pause
        time.sleep(max(0.0, slot - now))
        try:
            state, closed = status(*point)
        except Exception as error:  # one failing request must not stop the 50 000 others
            print(f"{point}: {type(error).__name__}", file=sys.stderr)
            state, closed = "?", []
        with lock:
            if state != "?":
                answers[key_of(*point)] = (state, closed)
                log.write(json.dumps({"key": key_of(*point), "state": state, "closed": closed}) + "\n")
                log.flush()
            if len(answers) % 500 == 0:
                print(f"{len(answers)} of {len(wanted)} spots answered", file=sys.stderr)

    with open(cache_path, "a") as log, ThreadPoolExecutor(workers) as pool:
        list(pool.map(ask, wanted))
    return answers


def drop_closed_nearby(source, target, status, cache_path):
    cache = load_cache(cache_path)
    counts = {"restaurants": 0, "asked": 0, "dropped": 0, "unknown": 0}
    temporary = Path(str(target) + ".tmp")
    with gzip.open(source, "rb") as reader, gzip.open(temporary, "wb") as writer, open(cache_path, "a") as log:
        for line in reader:
            if not line.startswith(b"\x1e"):
                writer.write(line)
                continue
            counts["restaurants"] += 1
            point = point_of(line)
            if point:
                counts["asked"] += 1
                key = key_of(*point)
                if key not in cache:
                    state, closed = status(*point)
                    if state != "?":
                        cache[key] = (state, closed)
                        log.write(json.dumps({"key": key, "state": state, "closed": closed}) + "\n")
                        log.flush()
                else:
                    state, closed = cache[key]
                if state == "closed" and confirmed(name_of(line), closed):
                    counts["dropped"] += 1
                    continue
                if state == "?":
                    counts["unknown"] += 1
            writer.write(line)
    temporary.replace(target)
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("--cache", type=Path, default=Path("nearby-cache.jsonl"))
    args = parser.parse_args()
    answers = prefetch(args.source, nearby_status, args.cache)
    print(drop_closed_nearby(args.source, args.target, lambda lat, lon: answers.get(key_of(lat, lon), ("?", [])),
                             args.cache))


if __name__ == "__main__":
    main()
