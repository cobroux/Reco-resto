"""Test of drop_closed_nearby.py: cd infra/osm && python3 -m unittest drop_closed_nearby_test"""
import gzip
import json
import tempfile
import unittest
from pathlib import Path

import drop_closed_nearby as nearby

HEADER = b'{"osm_timestamp":"2026-12-03T23:00:51Z"}\n'
LAT, LON = 48.1319, -1.5362


def establishment(state, lat=LAT, lon=LON, siret="11111111111111", closed="2025-06-16"):
    return {"siret": siret, "etat_administratif": state, "latitude": str(lat), "longitude": str(lon),
            "date_fermeture": closed if state == "F" else None}


def answer(*establishments, total=None):
    results = [{"nom_complet": "X", "siege": e, "matching_etablissements": []} for e in establishments]
    return {"results": results, "total_results": len(results) if total is None else total}


def record(name, lat=LAT, lon=LON, siret=None):
    tags = {"@type": "node", "@id": 1, "amenity": "restaurant", "name": name}
    if siret:
        tags["ref:FR:SIRET"] = siret
    feature = {"type": "Feature", "geometry": {"type": "Point", "coordinates": [lon, lat]}, "properties": tags}
    return b"\x1e" + json.dumps(feature).encode() + b"\n"


class ClassifyTest(unittest.TestCase):
    def test_only_a_closed_establishment_at_the_spot_means_closed(self):
        state, closed = nearby.classify(answer(establishment("F")), LAT, LON)

        self.assertEqual(state, "closed")
        self.assertEqual(closed[0]["siret"], "11111111111111")

    def test_an_open_establishment_at_the_same_spot_keeps_it_open(self):
        state, _ = nearby.classify(answer(establishment("F"), establishment("A", siret="22222222222222")), LAT, LON)

        self.assertEqual(state, "open")

    def test_nothing_nearby_is_none(self):
        self.assertEqual(nearby.classify(answer(), LAT, LON)[0], "none")

    def test_a_closed_establishment_far_away_does_not_count(self):
        state, _ = nearby.classify(answer(establishment("F", lat=LAT + 0.001)), LAT, LON)  # about 110 m

        self.assertEqual(state, "none")

    def test_a_crowded_answer_is_unknown(self):
        self.assertEqual(nearby.classify(answer(establishment("F"), total=60), LAT, LON)[0], "?")

    def test_matching_establishments_of_a_company_are_read_too(self):
        data = {"results": [{"siege": establishment("A", lat=0, lon=0),
                             "matching_etablissements": [establishment("F")]}], "total_results": 1}

        self.assertEqual(nearby.classify(data, LAT, LON)[0], "closed")


def closure(name, date):
    return [{"siret": "11111111111111", "closed": date, "name": name}]


class ConfirmedTest(unittest.TestCase):
    def test_a_shared_word_confirms_even_an_old_closure(self):
        self.assertTrue(nearby.confirmed("Le Picadou", closure("SAS CYRCCH (LE PICADOU)", "2009-01-01")))

    def test_accents_and_case_do_not_matter(self):
        self.assertTrue(nearby.confirmed("Café Rémi", closure("CAFE REMI", "2009-01-01")))

    def test_a_recent_closure_confirms_without_a_shared_word(self):
        self.assertTrue(nearby.confirmed("Peppino", closure("LE VIEUX PUTEAUX", "2024-05-01")))

    def test_an_old_closure_with_another_name_is_not_enough(self):
        self.assertFalse(nearby.confirmed("Royal Kebab", closure("OKTAY DUMAN", "2013-03-26")))

    def test_short_words_do_not_count_as_shared(self):
        self.assertFalse(nearby.confirmed("Bar Jo", closure("BAR LU", "2009-01-01")))

    def test_generic_words_do_not_count_as_shared(self):
        self.assertFalse(nearby.confirmed("Chez Marcel", closure("CHEZ LUI", "2009-01-01")))
        self.assertFalse(nearby.confirmed("Pizzeria Roma", closure("PIZZERIA DU PORT", "2009-01-01")))


class DropTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.source = Path(self.dir.name) / "in.gz"
        self.target = Path(self.dir.name) / "out.gz"
        self.cache = Path(self.dir.name) / "cache.jsonl"

    def run_with(self, records, states):
        with gzip.open(self.source, "wb") as f:
            f.write(HEADER + b"".join(records))
        asked = []

        def status(lat, lon):
            asked.append((lat, lon))
            return states.get((lat, lon), ("?", []))

        counts = nearby.drop_closed_nearby(self.source, self.target, status, self.cache)
        with gzip.open(self.target, "rb") as f:
            return f.read(), counts, asked

    def test_drops_only_a_restaurant_without_siret_whose_spot_is_closed(self):
        out, counts, asked = self.run_with(
            [record("Ferme", 1.0, 1.0), record("Ouvert", 2.0, 2.0), record("Inconnu", 3.0, 3.0),
             record("AvecSiret", 1.0, 1.0, siret="11111111111111")],
            {(1.0, 1.0): ("closed", closure("X", "2025-01-01")), (2.0, 2.0): ("open", []), (3.0, 3.0): ("?", [])},
        )

        self.assertNotIn(b"Ferme", out)
        for name in (b"Ouvert", b"Inconnu", b"AvecSiret"):
            self.assertIn(name, out)
        self.assertEqual(counts["dropped"], 1)
        self.assertEqual(asked.count((1.0, 1.0)), 1)  # the record with a SIRET is not asked about

    def test_keeps_a_restaurant_whose_closed_spot_is_old_and_unrelated(self):
        out, counts, _ = self.run_with([record("Royal", 1.0, 1.0)],
                                       {(1.0, 1.0): ("closed", closure("OKTAY DUMAN", "2013-03-26"))})

        self.assertIn(b"Royal", out)
        self.assertEqual(counts["dropped"], 0)

    def test_keeps_the_header_and_the_record_separators(self):
        out, _, _ = self.run_with([record("Ouvert", 2.0, 2.0)], {(2.0, 2.0): ("open", [])})

        self.assertTrue(out.startswith(HEADER + b"\x1e"))

    def test_a_known_answer_is_remembered_but_an_unknown_one_is_asked_again(self):
        states = {(1.0, 1.0): ("none", []), (3.0, 3.0): ("?", [])}
        self.run_with([record("A", 1.0, 1.0), record("B", 3.0, 3.0)], states)
        _, _, second = self.run_with([record("A", 1.0, 1.0), record("B", 3.0, 3.0)], states)

        self.assertEqual(second, [(3.0, 3.0)])

    def test_a_failing_request_does_not_stop_the_others(self):
        with gzip.open(self.source, "wb") as f:
            f.write(HEADER + record("A", 1.0, 1.0) + record("B", 2.0, 2.0))

        def status(lat, lon):
            if lat == 1.0:
                raise OSError("timed out")
            return "closed", []

        answers = nearby.prefetch(self.source, status, self.cache, workers=2, pause=0)

        self.assertEqual(set(answers), {"2.0,2.0"})


if __name__ == "__main__":
    unittest.main()
