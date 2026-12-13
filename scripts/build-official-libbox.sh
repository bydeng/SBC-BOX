#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SING_BOX_DIR="${SING_BOX_DIR:-${1:-}}"
OUTPUT="${OUTPUT:-$ROOT/app/libs/libbox.aar}"
GOMOBILE="${GOMOBILE:-$(command -v gomobile || true)}"
GOBIND="${GOBIND:-$(command -v gobind || true)}"

if [[ -z "$SING_BOX_DIR" ]]; then
  echo "Usage: SING_BOX_DIR=/path/to/sing-box $0" >&2
  exit 1
fi
if [[ -z "$GOMOBILE" || -z "$GOBIND" ]]; then
  echo "gmobile/gobind not found. Install github.com/sagernet/gomobile@v0.1.13 first." >&2
  exit 1
fi
if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
  echo "ANDROID_NDK_HOME is required." >&2
  exit 1
fi

cd "$SING_BOX_DIR"
VERSION="${SING_BOX_VERSION:-$(git describe --tags --exact-match 2>/dev/null || echo unknown)}"

export GOBIND
export GOTOOLCHAIN="${GOTOOLCHAIN:-local}"

"$GOMOBILE" bind \
  -v \
  -o "$OUTPUT" \
  -target android/arm64 \
  -androidapi 26 \
  -javapkg io.nekohasekai \
  -libname box \
  -trimpath \
  -buildvcs=false \
  -ldflags "-s -w -checklinkname=0 -extldflags=-Wl,-z,max-page-size=16384 -X github.com/sagernet/sing-box/constant.Version=$VERSION" \
  -tags 'with_gvisor,with_quic,with_wireguard,with_utls,with_clash_api,badlinkname,tfogo_checklinkname0' \
  ./experimental/libbox

echo "Built $OUTPUT"
shasum -a 256 "$OUTPUT"
