"""Test of fill_addresses.py: cd infra/osm && python3 -m unittest fill_addresses_test"""
import gzip
import json
import tempfile
import unittest
from pathlib import Path

import fill_addresses as fill

HEADER = b'{"osm_timestamp":"2026-12-03T23:00:51Z"}\n'


def record(name, lat, lon, **tags):
    feature = {"type": "Feature", "geometry": {"type": "Point", "coordinates": [lon, lat]},
               "properties": {"@type": "node", "@id": 1, "amenity": "restaurant", "name": name, **tags}}
    return b"\x1e" + json.dumps(feature).encode() + b"\n"


def found(distance=5):
    return {"housenumber": "6", "street": "Rue Rallier du Baty", "postcode": "35000", "city": "Rennes",
            "distance": distance}


class FillTest(unittest.TestCase):
    def run_with(self, records, answers):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        source, target = Path(directory.name) / "in.gz", Path(directory.name) / "out.gz"
        with gzip.open(source, "wb") as f:
            f.write(HEADER + b"".join(records))
        asked = []

        def geocode(points):
            asked.extend(points)
            return {key: answers[key] for key, _, _ in points if key in answers}

        counts = fill.fill_addresses(source, target, geocode)
        with gzip.open(target, "rb") as f:
            lines = f.read().split(b"\n")
        return [json.loads(line[1:])["properties"] for line in lines if line.startswith(b"\x1e")], counts, asked

    def test_gives_an_address_to_a_restaurant_without_street(self):
        tags, counts, _ = self.run_with([record("A", 48.1, -1.6)], {"48.1,-1.6": found()})

        self.assertEqual(tags[0]["addr:street"], "Rue Rallier du Baty")
        self.assertEqual(tags[0]["addr:housenumber"], "6")
        self.assertEqual(tags[0]["addr:postcode"], "35000")
        self.assertEqual(tags[0]["addr:city"], "Rennes")
        self.assertEqual(counts["filled"], 1)

    def test_keeps_the_address_osm_already_has_and_does_not_ask_for_it(self):
        tags, _, asked = self.run_with([record("A", 48.1, -1.6, **{"addr:street": "Rue X"})], {"48.1,-1.6": found()})

        self.assertEqual(tags[0]["addr:street"], "Rue X")
        self.assertEqual(asked, [])

    def test_a_far_address_is_not_used(self):
        tags, counts, _ = self.run_with([record("A", 48.1, -1.6)], {"48.1,-1.6": found(distance=120)})

        self.assertNotIn("addr:street", tags[0])
        self.assertEqual(counts["filled"], 0)

    def test_a_restaurant_with_no_answer_is_kept_as_it_was(self):
        tags, _, _ = self.run_with([record("A", 48.1, -1.6)], {})

        self.assertEqual(tags[0]["name"], "A")
        self.assertNotIn("addr:street", tags[0])

    def test_keeps_the_header(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        source, target = Path(directory.name) / "in.gz", Path(directory.name) / "out.gz"
        with gzip.open(source, "wb") as f:
            f.write(HEADER + record("A", 1.0, 1.0))
        fill.fill_addresses(source, target, lambda points: {})
        with gzip.open(target, "rb") as f:
            self.assertTrue(f.read().startswith(HEADER + b"\x1e"))

    def test_reads_the_csv_answer_of_the_geocoder(self):
        csv_text = ("id,lat,lon,result_distance,result_housenumber,result_street,result_postcode,result_city,result_status\n"
                    "a,48.1,-1.6,3,6,Rue Rallier du Baty,35000,Rennes,ok\n"
                    "b,0,0,,,,,,skipped\n")

        answers = fill.parse_csv(csv_text)

        self.assertEqual(answers["a"]["street"], "Rue Rallier du Baty")
        self.assertEqual(answers["a"]["distance"], 3)
        self.assertNotIn("b", answers)


if __name__ == "__main__":
    unittest.main()
