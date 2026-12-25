# Rule set sources

MetaCubeX rule sets follow the `sing` branch. The offline snapshots below are
only used as `initial_path` data; at runtime they refresh automatically every
seven days.

- `geosite-category-ads-all.srs`: `geo/geosite/category-ads-all.srs`
- `geosite-cn.srs`: `geo/geosite/cn.srs`
- `geosite-bilibili.srs`: `geo/geosite/bilibili.srs`
- `geoip-cn.srs`: `geo/geoip/cn.srs`

The official core refreshes each remote rule set from
`https://github.com/MetaCubeX/meta-rules-dat/raw/refs/heads/sing/...` every
seven days.

## Built-in custom rules

Downloaded from MetaCubeX `meta-rules-dat` and bundled for first-run custom
routing. The rule set list follows the reference sing-box profile; when a rule
overlaps an older app default, the reference definition is authoritative:

- AI: `geo/geosite/category-ai-!cn.srs`
- YouTube: `geo/geosite/youtube.srs`
- Google: `geo/geosite/google.srs`
- GitHub: `geo/geosite/github.srs`
- OneDrive: `geo/geosite/onedrive.srs`
- Microsoft: `geo/geosite/microsoft.srs`
- Telegram 域名: `geo/geosite/telegram.srs`
- Telegram IP: `geo/geoip/telegram.srs`
- 哔哩哔哩: `geo/geosite/bilibili.srs`（默认直连）

Direct-only reference rules stay in the built-in routing policy rather than
appearing as node-selectable custom rules: private domains, Microsoft CN,
`geolocation-!cn`, and China IP.

## Bundled runtime rule sets

The routing and DNS policy loads these rule sets from their live upstream
branches. Each file is bundled as an offline `initial_path`, so VPN startup
never depends on downloading a rule set through the proxy first:

- `geo/geosite/private.srs`
- `geo/geosite/bilibili.srs`
- `geo/geosite/youtube.srs`
- `geo/geosite/microsoft@cn.srs`
- `geo/geosite/geolocation-!cn.srs`
- `rules/fakeipfilter-cn.json`
- `rules/fakeipfilter-!cn.json`

The first five files come from MetaCubeX `sing`. The two FakeIP filter lists
come from `https://github.com/qichiyuhub/rule` `main`.
