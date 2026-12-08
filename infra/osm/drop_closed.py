#!/usr/bin/env python3
"""Drops from a restaurants.geojsonseq.gz the restaurants whose establishment is closed in the Sirene register.

Usage: drop_closed.py in.gz out.gz [--cache sirene-cache.jsonl]. Run on a developer machine, never on the server.
Standard library only. Free API, no key: https://recherche-entreprises.api.gouv.fr (7 requests per second, about 6 used, so about
90 minutes for the 33 000 restaurants of France that carry a ref:FR:SIRET tag).

What Sirene said is kept in the cache file (one line per SIRET), so an interrupted run resumes where it stopped. An
unknown answer (network failure, SIRET not found) is not kept and the restaurant stays in the file.

shortcut: a restaurant taken over by a new owner changes SIRET; if OpenStreetMap still holds the old one it is dropped
although it exists. Rare; check a sample of the dropped names before deploying the file.
"""
import argparse
import gzip
import json
import re
import sys
import threading
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

API = "https://recherche-entreprises.api.gouv.fr/search?q="
PAUSE_SECONDS = 0.17
SIRET_TAG = re.compile(rb'"ref:FR:SIRET"\s*:\s*"([^"]*)"')


def sirene_status(siret):
    """'A' when the establishment is active, 'F' when closed, '?' when unknown."""
    for attempt in range(4):
        try:
            request = urllib.request.Request(API + siret, headers={"User-Agent": "RecoResto/0.1 (data check)"})
            with urllib.request.urlopen(request, timeout=30) as response:
                data = json.load(response)
            break
        except urllib.error.HTTPError as e:
            if e.code != 429:
                return "?"
            time.sleep(5 * (attempt + 1))
        except (OSError, json.JSONDecodeError):  # network failure; socket.timeout is not a TimeoutError before Python 3.10
            time.sleep(2 * (attempt + 1))
    else:
        return "?"
    for company in data.get("results", []):
        for establishment in [company.get("siege") or {}] + (company.get("matching_etablissements") or []):
            if establishment.get("siret") == siret:
                state = establishment.get("etat_administratif")
                return state if state in ("A", "F") else "?"
    return "?"


def sirets_of(line):
    """The valid 14-digit SIRET numbers of a record line."""
    found = SIRET_TAG.search(line)
    if not found:
        return []
    numbers = (re.sub(r"[\s.]", "", part) for part in re.split(r"[;,/]", found.group(1).decode("utf-8", "replace")))
    return [number for number in numbers if re.fullmatch(r"\d{14}", number)]


def load_cache(path):
    cache = {}
    if path.exists():
        for line in path.read_text().splitlines():
            try:
                entry = json.loads(line)
                cache[entry["siret"]] = entry["state"]
            except (json.JSONDecodeError, KeyError):
                continue
    return cache


def prefetch(source, status, cache_path, workers=5, pause=PAUSE_SECONDS):
    """Asks Sirene, in parallel but within its rate limit, for each SIRET of the file not in the cache yet.

    Returns the answers got ('A' or 'F'); they are also appended to the cache file as they come.
    """
    seen = set(load_cache(cache_path))
    wanted = []
    with gzip.open(source, "rb") as reader:
        for line in reader:
            if line.startswith(b"\x1e"):
                for siret in sirets_of(line):
                    if siret not in seen:
                        seen.add(siret)
                        wanted.append(siret)
    lock = threading.Lock()
    next_slot = [time.monotonic()]
    answers = {}

    def ask(siret):
        with lock:
            now = time.monotonic()
            slot = max(next_slot[0], now)
            next_slot[0] = slot + pause
        time.sleep(max(0.0, slot - now))
        try:
            state = status(siret)
        except Exception as error:  # one failing request must not stop the 30 000 others
            print(f"{siret}: {type(error).__name__}", file=sys.stderr)
            state = "?"
        with lock:
            if state in ("A", "F"):
                answers[siret] = state
                log.write(json.dumps({"siret": siret, "state": state}) + "\n")
                log.flush()
            if (len(answers)) % 500 == 0:
                print(f"{len(answers)} of {len(wanted)} SIRET answered", file=sys.stderr)

    with open(cache_path, "a") as log, ThreadPoolExecutor(workers) as pool:
        list(pool.map(ask, wanted))
    return answers


def drop_closed(source, target, status, cache_path):
    cache = load_cache(cache_path)
    counts = {"restaurants": 0, "with_siret": 0, "dropped": 0, "unknown": 0}
    temporary = Path(str(target) + ".tmp")
    with gzip.open(source, "rb") as reader, gzip.open(temporary, "wb") as writer, open(cache_path, "a") as log:
        for line in reader:
            if not line.startswith(b"\x1e"):
                writer.write(line)
                continue
            counts["restaurants"] += 1
            states = []
            for siret in sirets_of(line):
                if siret not in cache:
                    state = status(siret)
                    if state in ("A", "F"):
                        cache[siret] = state
                        log.write(json.dumps({"siret": siret, "state": state}) + "\n")
                        log.flush()
                    states.append(state)
                else:
                    states.append(cache[siret])
            if states:
                counts["with_siret"] += 1
                if all(state == "F" for state in states):
                    counts["dropped"] += 1
                    continue
                if "?" in states:
                    counts["unknown"] += 1
            writer.write(line)
            if counts["restaurants"] % 2000 == 0:
                print(f"{counts['restaurants']} restaurants read, {counts['dropped']} dropped", file=sys.stderr)
    temporary.replace(target)
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("--cache", type=Path, default=Path("sirene-cache.jsonl"))
    args = parser.parse_args()
    answers = prefetch(args.source, sirene_status, args.cache)
    print(drop_closed(args.source, args.target, lambda siret: answers.get(siret, "?"), args.cache))


if __name__ == "__main__":
    main()
