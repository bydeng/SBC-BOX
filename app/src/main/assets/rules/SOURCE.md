# Rule set sources

Pinned to MetaCubeX `meta-rules-dat` commit
`417f5fadc68c7655c32f026d2b11526437eb3799`.

The offline snapshots below were downloaded on 2026-12-13:

- `geosite-category-ads-all.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geosite/category-ads-all.srs`
- `geosite-cn.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geosite/cn.srs`
- `geoip-cn.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geoip/cn.srs`

The app uses these files as offline `initial_path` data. The official core can
refresh each cached rule set from the same immutable commit URL every seven
days. Updating the rule data therefore requires an intentional commit change
and a new application release.

## Built-in custom rules

Downloaded from MetaCubeX `meta-rules-dat` and bundled for first-run custom
routing:

- AI: `geo/geosite/category-ai-!cn.srs`
- YouTube: `geo/geosite/youtube.srs`
- Telegram: `geo/geoip/telegram.srs`
