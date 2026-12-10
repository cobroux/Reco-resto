"""Test of drop_closed.py: cd infra/osm && python3 -m unittest drop_closed_test"""
import gzip
import json
import tempfile
import unittest
from pathlib import Path

import drop_closed

HEADER = b'{"osm_timestamp":"2026-12-03T23:00:51Z"}\n'


def record(name, siret=None):
    tags = {"@type": "node", "@id": 1, "amenity": "restaurant", "name": name}
    if siret is not None:
        tags["ref:FR:SIRET"] = siret
    feature = {"type": "Feature", "geometry": {"type": "Point", "coordinates": [4.8, 45.7]}, "properties": tags}
    return b"\x1e" + json.dumps(feature, ensure_ascii=False).encode() + b"\n"


class DropClosedTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.source = Path(self.dir.name) / "in.gz"
        self.target = Path(self.dir.name) / "out.gz"
        self.cache = Path(self.dir.name) / "cache.jsonl"

    def run_with(self, records, states):
        with gzip.open(self.source, "wb") as f:
            f.write(HEADER + b"".join(records))
        calls = []

        def status(siret):
            calls.append(siret)
            return states.get(siret, "?")

        counts = drop_closed.drop_closed(self.source, self.target, status, self.cache)
        with gzip.open(self.target, "rb") as f:
            return f.read(), counts, calls

    def test_drops_a_restaurant_whose_establishment_is_closed(self):
        out, counts, _ = self.run_with(
            [record("Ferme", "11111111111111"), record("Ouvert", "22222222222222")],
            {"11111111111111": "F", "22222222222222": "A"},
        )

        self.assertNotIn(b"Ferme", out)
        self.assertIn(b"Ouvert", out)
        self.assertEqual(counts["dropped"], 1)

    def test_keeps_a_restaurant_without_siret_or_with_an_unknown_one(self):
        out, counts, _ = self.run_with(
            [record("SansSiret"), record("Inconnu", "33333333333333"), record("Invalide", "12345")],
            {},
        )

        for name in (b"SansSiret", b"Inconnu", b"Invalide"):
            self.assertIn(name, out)
        self.assertEqual(counts["dropped"], 0)
        self.assertEqual(counts["unknown"], 1)

    def test_keeps_the_header_and_the_record_separators(self):
        out, _, _ = self.run_with([record("Ouvert", "22222222222222")], {"22222222222222": "A"})

        self.assertTrue(out.startswith(HEADER + b"\x1e"))

    def test_a_restaurant_with_several_sirets_is_dropped_only_when_all_are_closed(self):
        out, _, _ = self.run_with(
            [record("Tous", "11111111111111;44444444444444"), record("Un seul", "11111111111111;22222222222222")],
            {"11111111111111": "F", "44444444444444": "F", "22222222222222": "A"},
        )

        self.assertNotIn(b"Tous", out)
        self.assertIn(b"Un seul", out)

    def test_a_siret_is_asked_once_and_remembered_for_the_next_run(self):
        _, _, first = self.run_with(
            [record("A", "11111111111111"), record("B", "11111111111111")], {"11111111111111": "F"}
        )
        _, _, second = self.run_with([record("A", "11111111111111")], {"11111111111111": "F"})

        self.assertEqual(first, ["11111111111111"])
        self.assertEqual(second, [])

    def test_an_unknown_answer_is_asked_again_next_time(self):
        self.run_with([record("A", "33333333333333")], {})
        _, _, second = self.run_with([record("A", "33333333333333")], {})

        self.assertEqual(second, ["33333333333333"])


class PrefetchTest(unittest.TestCase):
    def test_asks_each_siret_once_in_parallel_and_keeps_the_known_answers(self):
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "in.gz"
            cache = Path(directory) / "cache.jsonl"
            with gzip.open(source, "wb") as f:
                f.write(HEADER + record("A", "11111111111111") + record("B", "11111111111111")
                        + record("C", "22222222222222") + record("D", "33333333333333") + record("E"))
            cache.write_text('{"siret": "22222222222222", "state": "A"}\n')
            asked = []

            def status(siret):
                asked.append(siret)
                return {"11111111111111": "F"}.get(siret, "?")

            answers = drop_closed.prefetch(source, status, cache, workers=3, pause=0)

            self.assertEqual(sorted(asked), ["11111111111111", "33333333333333"])
            self.assertEqual(answers, {"11111111111111": "F"})
            self.assertIn('"11111111111111"', cache.read_text())
            self.assertEqual(drop_closed.load_cache(cache), {"22222222222222": "A", "11111111111111": "F"})


    def test_a_failing_request_does_not_stop_the_others(self):
        with tempfile.TemporaryDirectory() as directory:
            source = Path(directory) / "in.gz"
            with gzip.open(source, "wb") as f:
                f.write(HEADER + record("A", "11111111111111") + record("B", "22222222222222"))

            def status(siret):
                if siret == "11111111111111":
                    raise OSError("timed out")
                return "F"

            answers = drop_closed.prefetch(source, status, Path(directory) / "cache.jsonl", workers=2, pause=0)

            self.assertEqual(answers, {"22222222222222": "F"})


if __name__ == "__main__":
    unittest.main()
