#!/usr/bin/env bash
# Download the bundled fonts (Figtree, Literata, Aref Ruqaa) from npm for offline use.
set -euo pipefail
OUT="app/src/main/assets/fonts"; mkdir -p "$OUT"; TMP=$(mktemp -d)
for p in figtree literata aref-ruqaa; do (cd "$TMP" && npm pack "@fontsource/$p@5" --silent >/dev/null && mkdir -p "$p" && tar xzf fontsource-$p-*.tgz -C "$p"); done
for w in 400 600 700; do cp "$TMP"/figtree/package/files/figtree-latin{,-ext}-$w-normal.woff2 "$OUT/"; done
for w in 500 700; do cp "$TMP"/literata/package/files/literata-latin{,-ext}-$w-normal.woff2 "$OUT/"; done
for w in 400 700; do cp "$TMP"/aref-ruqaa/package/files/aref-ruqaa-arabic-$w-normal.woff2 "$OUT/"; done
cp fonts/eKalemDuz.ttf "$OUT/"
ls "$OUT"
