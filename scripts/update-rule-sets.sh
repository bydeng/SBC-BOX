#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TARGET="$ROOT/app/src/main/assets/rules"
BUILTIN="$TARGET/builtin"
RULES_COMMIT="417f5fadc68c7655c32f026d2b11526437eb3799"
SOURCE_ROOT="https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/$RULES_COMMIT"
QICHIYUHUB_COMMIT="0ab739e77758cfafb8a146e7afcd99cb7e146dd7"
QICHIYUHUB_ROOT="https://raw.githubusercontent.com/qichiyuhub/rule/$QICHIYUHUB_COMMIT"
mkdir -p "$TARGET" "$BUILTIN"

download_url() {
  local output="$1"
  local url="$2"
  curl -fL --retry 3 -o "$output" "$url"
}

download() {
  download_url "$1" "$SOURCE_ROOT/$2"
}

download "$TARGET/geosite-category-ads-all.srs" "geo/geosite/category-ads-all.srs"
download "$TARGET/geosite-cn.srs" "geo/geosite/cn.srs"
download "$TARGET/geoip-cn.srs" "geo/geoip/cn.srs"
download "$TARGET/geosite-private.srs" "geo/geosite/private.srs"
download "$TARGET/geosite-microsoft@cn.srs" "geo/geosite/microsoft@cn.srs"
download "$TARGET/geosite-apple@cn.srs" "geo/geosite/apple@cn.srs"
download "$TARGET/geosite-steam@cn.srs" "geo/geosite/steam@cn.srs"
download "$TARGET/geosite-geolocation-!cn.srs" "geo/geosite/geolocation-!cn.srs"
download_url "$TARGET/fakeipfilter-cn.json" "$QICHIYUHUB_ROOT/rules/fakeipfilter-cn.json"
download_url "$TARGET/fakeipfilter-!cn.json" "$QICHIYUHUB_ROOT/rules/fakeipfilter-!cn.json"

download "$BUILTIN/category-ai-not-cn.srs" "geo/geosite/category-ai-!cn.srs"
download "$BUILTIN/youtube.srs" "geo/geosite/youtube.srs"
download "$BUILTIN/google.srs" "geo/geosite/google.srs"
download "$BUILTIN/github.srs" "geo/geosite/github.srs"
download "$BUILTIN/onedrive.srs" "geo/geosite/onedrive.srs"
download "$BUILTIN/microsoft.srs" "geo/geosite/microsoft.srs"
download "$BUILTIN/apple.srs" "geo/geosite/apple.srs"
download "$BUILTIN/telegram-domain.srs" "geo/geosite/telegram.srs"
download "$BUILTIN/steam.srs" "geo/geosite/steam.srs"
download "$BUILTIN/telegram.srs" "geo/geoip/telegram.srs"

shasum -a 256 "$TARGET"/*.srs "$TARGET"/*.json "$BUILTIN"/*.srs
