#!/usr/bin/env bash
# Test of import.sh on a tiny input built with osmium. Needs osmium-tool.
set -euo pipefail
script="$(cd "$(dirname "$0")" && pwd)/import.sh"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"

fail() { echo "FAIL: $*" >&2; exit 1; }

# 2 restaurant nodes, 1 cafe, 1 restaurant building whose corner nodes must not be exported.
cat > in.opl <<'OPL'
n1 v1 Tamenity=restaurant,name=A,cuisine=pizza;%20%italian x2.3318 y48.8708
n2 v1 Tamenity=restaurant,name=B,cuisine=pizza x2.3320 y48.8710
n3 v1 Tamenity=cafe,name=C,cuisine=coffee_shop x2.3322 y48.8712
n4 v1 Tentrance=yes x2.3330 y48.8720
n5 v1 x2.3332 y48.8720
n6 v1 x2.3332 y48.8722
w10 v1 Tamenity=restaurant,building=yes,name=D Nn4,n5,n6,n4
OPL
osmium cat in.opl -o in.osm.pbf --output-header=osmosis_replication_timestamp=2026-01-02T03:04:05Z

"$script" in.osm.pbf > stdout.txt

out=restaurants.geojsonseq.gz
[ "$(gzip -dc $out | head -1)" = '{"osm_timestamp":"2026-01-02T03:04:05Z"}' ] || fail "header"
body=$(gzip -dc $out | tail -n +2)
[ "$(echo "$body" | wc -l | tr -d ' ')" = 3 ] || fail "expected 3 restaurants: $body"
[ "$(echo "$body" | grep -c '"amenity":"restaurant"')" = 3 ] || fail "non restaurant kept"
grep -qx 'Restaurants: 3' stdout.txt || fail "restaurant count: $(cat stdout.txt)"
counts=$(sed -n '/^Cuisines:/,$p' stdout.txt | tail -n +2 | awk '{print $1, $2}')
[ "$counts" = $'2 pizza\n1 italian' ] || fail "cuisine counts: $counts"

# A failing run (no replication timestamp) leaves the previous output untouched and no temp file.
before=$(cksum $out)
osmium cat in.opl -o nodate.osm.pbf
if "$script" nodate.osm.pbf > /dev/null 2>&1; then fail "missing timestamp accepted"; fi
[ "$(cksum $out)" = "$before" ] || fail "output overwritten by a failed run"
rm $out
if "$script" absent.osm.pbf > /dev/null 2>&1; then fail "absent input accepted"; fi
[ -z "$(ls | grep geojsonseq || true)" ] || fail "partial output left"

# URL input is downloaded, then imported.
"$script" "file://$work/in.osm.pbf" > /dev/null 2>&1 || fail "URL input"
[ -f $out ] || fail "no output from URL input"

echo OK
