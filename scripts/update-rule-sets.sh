#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TARGET="$ROOT/app/src/main/assets/rules"
RULES_COMMIT="417f5fadc68c7655c32f026d2b11526437eb3799"
SOURCE_ROOT="https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/$RULES_COMMIT"
mkdir -p "$TARGET"

curl -fL --retry 3 \
  -o "$TARGET/geosite-category-ads-all.srs" \
  "$SOURCE_ROOT/geo/geosite/category-ads-all.srs"
curl -fL --retry 3 \
  -o "$TARGET/geosite-cn.srs" \
  "$SOURCE_ROOT/geo/geosite/cn.srs"
curl -fL --retry 3 \
  -o "$TARGET/geoip-cn.srs" \
  "$SOURCE_ROOT/geo/geoip/cn.srs"

shasum -a 256 "$TARGET"/*.srs
