#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TARGET="$ROOT/app/src/main/assets/rules"
mkdir -p "$TARGET"

curl -fL --retry 3 \
  -o "$TARGET/geosite-category-ads-all.srs" \
  https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-category-ads-all.srs
curl -fL --retry 3 \
  -o "$TARGET/geosite-cn.srs" \
  https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-cn.srs
curl -fL --retry 3 \
  -o "$TARGET/geoip-cn.srs" \
  https://raw.githubusercontent.com/SagerNet/sing-geoip/rule-set/geoip-cn.srs

shasum -a 256 "$TARGET"/*.srs
