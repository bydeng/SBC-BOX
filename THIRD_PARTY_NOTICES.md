# Third-party notices

## sing-box / libbox

This application embeds an Android build of `github.com/sagernet/sing-box/experimental/libbox`
at commit `45705f2fd5aaece9b64ee55802b5ec04e658c6a0`.

Copyright (C) 2022 nekohasekai.

The official license text is included at
`THIRD_PARTY_NOTICES/sing-box-LICENSE.txt`. The core is distributed under the
GNU General Public License version 3 or later.

## Rule sets

The bundled and pinned binary rule sets are generated from
`https://github.com/MetaCubeX/meta-rules-dat` at commit
`417f5fadc68c7655c32f026d2b11526437eb3799`.
The pinned FakeIP filter lists are from
`https://github.com/qichiyuhub/rule` at commit
`0ab739e77758cfafb8a146e7afcd99cb7e146dd7`.

They are used for the default routing profile:

- advertisement and tracker blocking
- China domain direct routing
- China IP direct routing
