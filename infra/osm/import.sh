#!/usr/bin/env bash
# Builds restaurants.geojsonseq.gz (in the current directory) from an OSM extract.
# Usage: import.sh [url-or-path-to.osm.pbf]. Needs curl and osmium-tool. Never run on the server.
set -euo pipefail
export LC_ALL=C

input=${1:-https://download.geofabrik.de/europe/france-latest.osm.pbf}
out=restaurants.geojsonseq.gz
work=$(mktemp -d)
trap 'rm -rf "$work" "$out.tmp"' EXIT

if [[ $input == *://* ]]; then
  pbf=$(basename "$input")
  # shortcut: a .part left from an older "-latest" extract would be resumed into a corrupt file
  # (osmium then fails); delete the .part by hand in that case.
  curl -fSL -C - -o "$pbf.part" "$input"
  mv "$pbf.part" "$pbf"
else
  pbf=$input
fi

timestamp=$(osmium fileinfo -g header.option.osmosis_replication_timestamp "$pbf")
[ -n "$timestamp" ] || { echo "No osmosis_replication_timestamp in $pbf" >&2; exit 1; }

osmium tags-filter -o "$work/filtered.osm.pbf" "$pbf" nwr/amenity=restaurant
osmium export -f geojsonseq -a type,id --geometry-types=point,polygon \
  -o "$work/raw.geojsonseq" "$work/filtered.osm.pbf"
# Drops the nodes that are only referenced by a restaurant way or relation.
grep -a '"amenity":"restaurant"' "$work/raw.geojsonseq" > "$work/restaurants.geojsonseq"

{ printf '{"osm_timestamp":"%s"}\n' "$timestamp"; cat "$work/restaurants.geojsonseq"; } | gzip > "$out.tmp"
mv "$out.tmp" "$out"

echo "Restaurants: $(grep -c . "$work/restaurants.geojsonseq")"
echo "Cuisines:"
{ grep -ao '"cuisine":"[^"]*"' "$work/restaurants.geojsonseq" || true; } |
  sed 's/^"cuisine":"//; s/"$//' | tr ';' '\n' |
  sed 's/^ *//; s/ *$//; /^$/d' | sort | uniq -c | sort -k1,1nr -k2
