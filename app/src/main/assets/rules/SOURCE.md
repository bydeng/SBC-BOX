# Rule set sources

Downloaded from SagerNet on 2026-12-13:

- `geosite-category-ads-all.srs`
  `https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-category-ads-all.srs`
- `geosite-cn.srs`
  `https://raw.githubusercontent.com/SagerNet/sing-geosite/rule-set/geosite-cn.srs`
- `geoip-cn.srs`
  `https://raw.githubusercontent.com/SagerNet/sing-geoip/rule-set/geoip-cn.srs`

The app uses these files as offline `initial_path` data. The official core can
refresh each cached rule set from the same URL every seven days.

## Built-in custom rules

Downloaded from MetaCubeX `meta-rules-dat` and bundled for first-run custom
routing:

- AI: `geo/geosite/category-ai-!cn.srs`
- YouTube: `geo/geosite/youtube.srs`
- Telegram: `geo/geoip/telegram.srs`
