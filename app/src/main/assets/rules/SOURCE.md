# Rule set sources

Pinned to MetaCubeX `meta-rules-dat` commit
`417f5fadc68c7655c32f026d2b11526437eb3799`.

The offline snapshots below were originally downloaded on 2026-12-13;
`geosite-bilibili.srs` was added on 2026-12-16 from the same pinned commit:

- `geosite-category-ads-all.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geosite/category-ads-all.srs`
- `geosite-cn.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geosite/cn.srs`
- `geosite-bilibili.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geosite/bilibili.srs`
- `geoip-cn.srs`
  `https://raw.githubusercontent.com/MetaCubeX/meta-rules-dat/417f5fadc68c7655c32f026d2b11526437eb3799/geo/geoip/cn.srs`

The app uses these files as offline `initial_path` data. The official core can
refresh each cached rule set from the same immutable commit URL every seven
days. Updating the rule data therefore requires an intentional commit change
and a new application release.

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
- Apple: `geo/geosite/apple.srs`
- Telegram 域名: `geo/geosite/telegram.srs`
- Steam: `geo/geosite/steam.srs`
- Telegram IP: `geo/geoip/telegram.srs`

Direct-only reference rules stay in the built-in routing policy rather than
appearing as node-selectable custom rules: Bilibili, private domains,
Microsoft CN, Apple CN, Steam CN, `geolocation-!cn`, and China IP.

## Bundled runtime rule sets

The routing and DNS policy loads these rule sets from immutable commits. Each
file is bundled as an offline `initial_path`, so VPN startup never depends on
downloading a rule set through the proxy first:

- `geo/geosite/private.srs`
- `geo/geosite/bilibili.srs`
- `geo/geosite/youtube.srs`
- `geo/geosite/microsoft@cn.srs`
- `geo/geosite/apple@cn.srs`
- `geo/geosite/steam@cn.srs`
- `geo/geosite/geolocation-!cn.srs`
- `rules/fakeipfilter-cn.json`
- `rules/fakeipfilter-!cn.json`

The first seven files come from MetaCubeX at the commit above. The two
FakeIP filter lists come from
`https://github.com/qichiyuhub/rule` at commit
`0ab739e77758cfafb8a146e7afcd99cb7e146dd7`.
