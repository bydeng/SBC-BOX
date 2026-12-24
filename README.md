# SBC-BOX

独立 Android VPN 客户端，使用 Jetpack Compose、Material 3 和 Sagernet 官方 `libbox` 内核。

## 当前功能

- 莫兰迪浅色、深色和跟随系统三种主题
- 首页连接与实时流量、节点管理、分流规则、统一设置页
- 连接监视页：实时显示访问域名、对应节点和上下行流量，并按已连接/已断开分组
- 节点星标收藏；收藏节点以紧凑列表显示在首页，可点击直接切换当前节点
- 首页快捷入口显示当前节点、订阅名称和官方内核版本
- 导入单条分享链接、Base64 订阅和 HTTPS 订阅
- 节点页订阅分组；支持单个分组更新，首页可一次更新全部订阅并汇总结果
- 应用代理：默认白名单，自动推荐已安装浏览器、Google 服务组件和常见国外应用，也可切换全部应用或黑名单
- 应用分流首次进入时的应用列表读取授权引导
- 完整已安装应用选择，修改代理规则后可自动重建 VPN
- 全部节点真实链路测速，实时显示完成数量、进度、成功/失败和剩余数量
- 紧凑节点列表，单屏可显示更多节点
- Wi-Fi 过滤：连接指定 SSID 时自动停止 VPN
- 自定义路由规则：内置参考配置的 AI、YouTube、Google、GitHub、OneDrive、Microsoft、Apple、Telegram、Steam 分类，可指定节点并一键更新
- 智能 DNS：默认阿里 DoH 直连、Google DoH 代理、FakeDNS 与响应 IP 评估，仍可自定义地址
- 运行模式：VPN、仅代理；TUN 支持 gVisor、System、Mixed
- IPv6 开关：默认仅使用 IPv4 并在 TUN 内拦截 IPv6 旁路，可按需开启 IPv4/IPv6 双栈
- 前台 1 秒流量刷新，后台自动降频；系统原生双按钮通知
- 首次启动自动请求添加系统快捷设置磁贴
- 中文、国内服务和国外域名分流规则，规则源固定到已审核提交，首次启动使用随包离线快照
- 导航、设置、分流、节点操作和国旗均使用项目自绘的圆角矢量图标
- 前台通知、实时网速和快捷设置磁贴
- 从 GitHub 最新 Release 检查、下载并安装应用更新，安装前校验包名、版本与签名

## 内核

- sing-box `1.14.11`
- 官方提交 `dd41fd809165ededc39f55d8017713cc7a223b30`
- AAR SHA-256：`fe5c3926d7a973828089826bac96430af79daf4cfcaa6cf2662e27f5f7509e7d`
- 构建时使用官方要求的 `badlinkname,tfogo_checklinkname0` 链接标记

重新构建官方内核：

```bash
SING_BOX_DIR=/path/to/sing-box scripts/build-official-libbox.sh
```

更新随包规则集：

```bash
scripts/update-rule-sets.sh
```

更新官方内核：

GitHub Actions 每天检查 `SagerNet/sing-box` 的最新稳定版本。只有检测到更新的稳定内核时，才会拉取官方源码、构建 arm64 `libbox` 并更新内核版本、提交与 SHA-256 元数据；不会自动触发 APP APK 构建。

## 构建

环境要求：JDK 17、Android SDK 35、Android arm64-v8a。

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

发布 APK 位于：

```text
app/build/outputs/apk/release/app-release.apk
```

GitHub Actions 使用长期发布证书签名。仓库需要配置以下 Actions Secrets：

- `SBC_SIGNING_KEYSTORE_BASE64`
- `SBC_SIGNING_PASSWORD`

所有正式 APK 必须使用同一证书签名，才能连续覆盖升级。

GitHub Release 的“更新内容”会自动读取当前提交的标题和正文。提交代码时应写清楚本次修改，Release 页面会同步展示。

## 已验证

- Android 15 Pixel 6 arm64 模拟器冷启动
- 节点链接导入与列表持久化
- 节点收藏持久化、首页收藏卡片与点击切换
- 系统 VPN 授权
- 官方内核动态加载、规则集初始化和 `tun0` 建立
- 正常断开，进程不退出，服务与 TUN 清理完成
- 深色模式及状态栏可读性
- 当前 Wi-Fi 读取和命中规则后自动断开
- Android Lint 通过；R8 压缩发布 APK 可正常连接

## 目录

```text
app/src/main/java/io/singbox/compose/core      VPN 服务与官方内核平台桥
app/src/main/java/io/singbox/compose/data      节点、配置和持久化
app/src/main/java/io/singbox/compose/ui        Compose 页面与主题
app/src/main/assets/rules                     离线默认规则集
app/libs/libbox.aar                            官方 arm64 内核
```

官方内核采用 GPLv3，许可证见 `THIRD_PARTY_NOTICES/sing-box-LICENSE.txt`。
