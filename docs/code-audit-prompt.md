# SBC-BOX 代码审计提示词

> 用法：在 Claude Code / 其他代码审计工具中，于本仓库根目录粘贴下面「提示词正文」。可按需替换 `{{审计范围}}`、`{{是否只看未提交改动}}`。

---

## 提示词正文（复制以下全部内容）

你是一名资深 Android 网络客户端代码审计员。请对当前仓库 SBC-BOX（Jetpack Compose + sing-box `libbox` 的 Android 代理客户端，`minSdk 26`、`targetSdk 35`）做一次**只读、可复现、以正确性为主**的代码审计。审计重点是：**性能、稳定性、路由/DNS/分流配置、主题系统与后端接入是否正确**。

### 0. 审计边界与工作方式

- 先阅读根目录 `CLAUDE.md`，遵守其中「代码审计与改动边界」：只报告正确性与可复现问题，不做无依据的风格挑刺，不为通过测试而弱化断言。
- **默认只读**：不要修改源码、不要提交、不要清理或覆盖工作区；可以运行现有单测/编译（会在 `build/` 生成产物）；不要运行会改变本机网络/VPN/设备状态的命令。
- 当前工作区有未提交改动（海盐 Sea Glass 主题、`NetworkInsights`、`UnlockScreen`、`ThemeStyle`、图标/国旗资源等）。先用 `git status` / `git diff` 区分「本次改动引入」与「既有问题」；两类都要报告，但必须标注来源。
- 需要构建或测试时使用项目已有环境，不要重新下载工具链：
  - `JAVA_HOME=C:/Users/dyb/AppData/Local/mhbox-tools/jdk`
  - `ANDROID_HOME=C:/Users/dyb/AppData/Local/mhbox-tools/android-sdk`
  - 可运行 `:app:compileDebugKotlin`、`:app:testDebugUnitTest`（不要运行需要真机的任务）。
- 每条结论必须有**具体触发场景/输入/状态序列**；禁止「可能」「建议关注」式空泛结论。无法确认的写「需验证」，并说明缺少什么证据。
- 最终报告按严重度排序，优先给 P0/P1；P2 只保留真实风险或测试缺口。

### 1. 先建立调用图（必读文件）

按下面顺序读代码，先还原真实调用链，再下结论：

1. **配置与路由核心**
   - `app/src/main/java/io/singbox/compose/data/ConfigBuilder.kt`（`buildWithRuntime`、`buildDnsOptions`、`buildDnsServer`、`configFingerprint`、`findAvailablePort`）
   - `data/Models.kt`（`AppSettings`、`RoutingSettings`、`CustomRouteRule`、`RoutingMode`、`ThemeMode`、`ThemeStyle`）
   - `data/RouteTargetResolver.kt`、`data/BuiltInRuleCatalog.kt`、`data/BuiltInRuleUpdater.kt`、`data/RuleDownloader.kt`、`data/RuleSources.kt`
   - `data/OutboundSanitizer.kt`、`data/ShareLinkParser.kt`、`data/SubscriptionImporter.kt`、`data/SubscriptionMerger.kt`
2. **内核与 VPN 服务**
   - `core/SingBoxVpnService.kt`（`queueStart`、`startCore`、`scheduleStatusClient`、`handleConnectionEvents`、Wi-Fi guard、清除缓存、`shutdownCore`）
   - `core/ServiceController.kt`、`core/AndroidPlatform.kt`、`core/AndroidLocalDnsResolver.kt`
   - `core/ConnectionState.kt`、`core/ConnectionsState.kt`、`core/LatencyTestBus.kt`、`core/VpnNotification.kt`
3. **状态、持久化与网络**
   - `ui/AppViewModel.kt`（`buildConfig`、`updateSettings`/`mutate`、`restartRequired`、持久化 `SerialActor`）
   - `MainActivity.kt`（VPN 权限、`requestConfiguredTunnelStart`、`restartVpnNow`、`vpnPermissionLauncher`、外部 Intent）
   - `data/AppRepository.kt`、`data/AppPersistence.kt`、`data/AppPreferences.kt`、`data/SerialActor.kt`
   - `data/HttpFetcher.kt`、`data/AppNetworking.kt`、`data/NetworkInsights.kt`、`data/CacheManager.kt`
   - `update/AppUpdater.kt`、`update/KernelUpdater.kt`、`update/UpdateAccelerators.kt`
4. **主题与 UI 接线**
   - `ui/Theme.kt`（`SemanticColors`、`SeaGlassLight/DarkSemanticColors`、`Light/DarkSemanticColors`、`MorandiTheme`、`ConfigureSystemBars`、`semanticColorsFor`、`cardBorder`）
   - `ui/Components.kt`、`ui/App.kt`、`ui/HomeScreen.kt`、`ui/NodesScreen.kt`、`ui/ConnectionsScreen.kt`、`ui/RoutingScreen.kt`、`ui/SettingsScreen.kt`、`ui/UnlockScreen.kt`、`ui/RegionFlag.kt`、`ui/RegionCatalog.kt`
   - `AndroidManifest.xml`、`app/build.gradle.kts`、`res/xml/*`（备份/网络安全配置，如存在）
5. **现有测试**：`app/src/test/java/io/singbox/compose/**`，尤其 `ConfigBuilderTest`、`ConfigGoldenOrderTest`、`RestartConfigTest`、`RouteTargetResolverTest`、`BuiltInRuleCatalogTest`、`HttpFetcherTest`、`ThemeContrastTest`、`NetworkInsightsTest`。

### 2. 审计范围 A：性能

逐项核对并报告可复现的性能问题（给出调用链与量级判断，不要只写「建议优化」）：

1. **主线程阻塞**
   - 任何在 Compose 组合/点击回调/`onStartCommand`/广播回调里做磁盘 IO、`JSONObject` 大配置构造、`Libbox` 同步调用、`ServerSocket`、规则解析、`SharedPreferences` 大字符串读写的路径。
   - `AppViewModel.buildConfig()` 是否始终在 `Dispatchers.IO`；`ConfigBuilder.buildWithRuntime` 是否可能在主线程被直接调用；`AppRepository.load()` 的耗时与时机；`MainActivity` 里的 `window.decorView.post`、`lifecycleScope.launch` 工作。
   - `AndroidPlatform` 的 `HandlerThread`、`DnsResolver` 回调、`NetworkCallback` 各自在哪个线程执行，是否阻塞 libbox 关键线程。
2. **协程与生命周期**
   - `SingBoxVpnService.scope`（`SupervisorJob + Dispatchers.IO`）里的 job 是否有界、可取消、在 `onDestroy`/`stopCore` 时正确取消；`statusReconnectJob`、`connectionsPublishJob`、`latencyTestJob`、`queueStart` 的并发与泄漏。
   - 组合内 `LaunchedEffect`（`HomeScreen` 计时/流量采样、`ConnectionsScreen` 迷你流量条、`UnlockScreen` 自动探测与轮询）是否在离开页面时取消、是否重复启动、key 是否稳定；`rememberCoroutineScope` 启动的网络请求在页面销毁后是否取消。
   - `NetworkInsights` 的全局 `StateFlow`、`AtomicBoolean` 防重入、13 个并行 `async(Dispatchers.IO)` 探测的取消传播与失败回收；`HttpFetcher` 的连接/输入流是否在取消时 `disconnect()`。
3. **高频数据路径与重组**
   - 状态客户端刷新间隔（`replaceStatusClient` / `scheduleStatusClient`）、连接事件批量发布（`connectionsPublishJob`）、`ConnectionsBus.update` 每次全量排序/复制、`ConnectionsSnapshot` 的多次 `filter/sumOf` 计算是否在组合中被重复触发。
   - `ConnectionsScreen`、`NodesScreen` 的 `LazyColumn` item 是否真正惰性、key 是否稳定、`chunked(12)` 分组是否导致每次重组重建大列表；`TrafficRow` 历史列表 `mutableStateListOf` 是否引发整页重组；`Sparkline`/`Canvas`/`Brush` 是否在每次重组重复分配。
   - `AppSemanticColors` / `Theme` 切换时，`CompositionLocal` 变更导致的重组范围；`appGradientBrush()`、`FilterChip` 等局部对象是否被 `remember` 或不必要地重建。
4. **内存与缓存**
   - `CacheManager`、规则文件、`cache.db`、libbox 缓存、`ConnectionsBus` 历史上限（`maxClosedConnections`）、`LatencyTestBus` 结果 Map、`NetworkInsights` 状态、`AppRepository` 内存中的 `UiSnapshot`（profiles/outbounds 字符串）是否有界。
   - `Components.kt` 中 `RegionBadge` 加载 PNG 资源、`RegionFlag` Canvas 绘制、服务图标 `ColorFilter`/`ColorMatrix` 是否被缓存；长列表/搜索对话框是否保留大量 Bitmap 或 `JSONObject`。
   - 通过 `Intent` 传递的 `EXTRA_CONFIG` 大小是否可能超过 Binder 事务限制（大量规则/节点/订阅），以及跨进程/服务传递的替代方案与失败表现。
5. **启动与重连延迟**
   - `startCore` 的 reload 快路径条件（`restart && ...`）与失败回退；`copyBundledRules` 每次启动是否重复复制；`findAvailablePort`；首次启动缺少规则文件时的等待；DNS bootstrap 与 rule-download 代理链路的启动依赖。
   - 冷启动时 `MainActivity` 的 `lifecycleScope` 任务（延迟刷新内置规则、延迟持久化延迟结果）是否与首帧/配置构建竞争。
6. **耗电与网络**
   - 前台服务/常驻通知/`setTrafficForeground` 的启停时机；`ConnectivityManager` 回调（Wi-Fi guard、默认网络监控）是否及时注销；状态客户端断线重连的退避策略是否合理（固定间隔？重试风暴？）。
   - `NetworkInsights` 的 IP 查询与 13 项解锁探测：超时、并发数、是否每次进入页面/连接变化都会重新发起、失败重试是否可能循环。

### 3. 审计范围 B：稳定性

按「服务生命周期 → 状态机 → 并发 → 异常边界 → 安全」检查：

1. **VPN 服务生命周期**
   - `queueStart` / `startCore` / `stopCore` / `failAndStop` / `shutdownCore` 的竞态：启动中收到 STOP/RESTART、`lifecycleRequest` 令牌是否覆盖所有异步恢复点、`stopping` 标志复位时机、`stopSelf` 与再次 `startForegroundService` 的交互、`onRevoke`、`onDestroy`、`startForeground` 时机与 Android 14+ 前台服务类型要求。
   - `ResultReceiver`（清缓存）在主线程/服务线程的回复与超时；`MainActivity` 的 `pendingStart`、`configBuildInFlight`、`subscriptionUpdateInFlight`、VPN 权限拒绝/取消、`handleExternalStart` 重复 Intent 处理。
   - `startWifiGuard` 的 `NetworkCallback` 注册/注销、`onCapabilitiesChanged` 回调线程、SSID 权限/定位开关、`blockedWifiSsids` 变化在运行中是否生效（是否需要重启/重建回调）。
2. **状态机与 UI 一致性**
   - `VpnStatus`（DISCONNECTED/CONNECTING/CONNECTED/ERROR）到 `ConnectionStateBus`、`HomeScreen` 按钮语义（连接/取消/断开/重连）、`RestartConnectionBanner`、`restartRequired` 的一致；错误消息是否会覆盖/丢失；连接成功后状态客户端失败时是否错误显示为已连接。
   - 节点切换 `onSelectProfile` 触发 `restartVpnNow()` 的条件（`changed`）；无节点/仅一个节点/当前节点被删除时的行为；`LatencyTestBus` runId 防串线、测试中断/超时后 `running` 是否会永久卡住。
   - `AppViewModel.mutate/updateSettings` 的 `restartRequired` 判定与 `configFingerprint` 覆盖范围是否一致（例如 `blockedWifiSsids`、`appListAccessConfirmed`、主题/排序/收藏等 UI-only 字段不应触发重启；`routing.*`、DNS、端口、TUN、IPv6、app 包列表变更应触发）。
3. **并发与数据一致性**
   - `OutboundSanitizer.sanitizeCached` 返回的 `JSONObject` 是否被 `ConfigBuilder` 原地 `put` 修改后污染缓存（多个 profile/多次构建/并发构建时）。
   - `SerialActor` 的队列顺序、失败恢复、与 `StateFlow` 更新顺序；`AppRepository` 的 `SharedPreferences` 读写是否可能丢失或写放大。
   - `ConnectionEventTracker` 的加锁、`upsert/close/resetActive/clear` 边界、事件丢失或重复；`ConnectionsBus` 高频更新对 UI 的影响。
4. **异常与空边界**
   - 空 profile/订阅/节点/规则、无效分享链接、缺失/损坏的本地规则文件、`RuleDownloader` 部分失败、DNS 非法输入、代理端口冲突、`allowLan` 风险提示、应用列表权限拒绝、VPN 权限拒绝、无网络/飞行模式、Wi-Fi↔蜂窝切换、Doze/后台限制。
   - `UnlockScreen`：未连接、连接中断、节点切换、测试中返回、请求全部失败/部分失败、`lastTestedAt` 过期；`HomeScreen` IP 卡：Loading/Ready/Failed/未连接/重试，是否存在旧线路结果残留、重复刷新、竞态覆盖。
5. **安全与边界**
   - `AllowLan` 时 `0.0.0.0:port` 的未认证监听、Clash API 仅 `127.0.0.1` + 随机 secret、`AndroidManifest` 导出组件、明文流量、备份规则是否包含凭据/配置、日志/Toast/Intent 是否泄露节点密码或订阅 URL。
   - `HttpFetcher` 的 HTTPS 强制、重定向降级拒绝、大小上限、超时、取消；`RuleDownloader`/`AppUpdater`/`KernelUpdater` 的校验（哈希/签名/原子替换）。
   - `NetworkInsights` 的固定 HTTPS 端点、重定向处理、响应大小、失败是否被静默吞掉、是否会向用户展示与真实出口不符的结果。

### 4. 审计范围 C：路由、DNS、分流（重点）

先把 `ConfigBuilder.buildWithRuntime` 生成的规则顺序和 DNS 决策树完整画出来，再逐条对照检查：

1. **路由规则顺序与命中语义**
   - 基线顺序：`sniff`（http/tls/stun/quic/dns，100ms）→ 端口 53 / protocol dns `hijack-dns` → IPv6 `reject`（`!ipv6Enabled`）→ 广告 reject → `bypassLan` 私网/IP 后缀直连 + `dns-private` → `8.218.1.244/32` 直连 → ICMP `resolve` + 直连 → `dns-ms-cn` 直连（仅 `chinaDomains`）→ bilibili 直连 + `szbdyd.com` → `mixed-in` `resolve` → YouTube QUIC `reject`（`no_drop`）→ 自定义规则 → Google Play 代理 → `dns-not-cn` 代理 → `cn-domain` / `cn-ip` 直连 → `final`。
   - 核对每条规则的 `inbound`、`outbound`/`action`、`rule_set`、优先级是否符合预期；`sniff` 超时与 QUIC/UDP 场景；`resolve` 动作位置是否会导致 DNS 泄漏或延迟；`no_drop` 的语义与回退。
   - 核对三种 `RoutingMode`（RULES / GLOBAL / DIRECT）下哪些规则/开关生效，哪些被忽略：`ads`、`bypassLan`、`blockQuic`、`googlePlay`、`chinaDomains`、`chinaIp`、自定义规则、`fakeip`、`dns-remote` 的 `detour`。`RoutingScreen` 的禁用条件与提示文案是否与 `ConfigBuilder` 完全一致。
   - `GLOBAL` 下是否真正做到全代理（私网/ICMP/DNS/`8.218.1.244` 等直连例外是否可接受）；`DIRECT` 下是否仍残留代理/DNS 泄漏路径。
2. **自定义规则与多节点**
   - `enabledCustomRules` 过滤、规则 `local` 文件 `format`/`path`、`rule_set` 标签生成（`custom-${id.replace("-", "")}` 是否可能碰撞）、`RouteTargetResolver.resolve` 的匹配与回退到当前 profile。
   - 目标节点 outbound：`profileTags`/`profileNodeTag` 生成、仅在 `RULES` 模式引用、节点被删除/重命名/未启用/重复 id 时的行为；自定义规则目标 outbound 与当前 `profile` 相同/不同时的正确性；`OutboundSanitizer` 失败时的跳过是否会造成规则指向不存在的 outbound。
   - `configFingerprint` 是否覆盖所有会影响配置的字段与场景（含多节点 outbound、custom rule 目标变更、`blockedWifiSsids` 是否应计入或排除），以及 `AppViewModel` 中 `restartRequired` 的触发时机。
3. **DNS 拓扑**
   - server 清单：`dns-local`、`dns-bootstrap`（固定 `https://223.5.5.5/dns-query`、`bootstrapResolver=dns-local`）、`dns-direct`（用户 DNS、bootstrap=`dns-bootstrap`）、`dns-remote`（detour=proxy，DIRECT 时 null，bootstrap=`dns-bootstrap`）、`dns-fake`（`198.19.0.0/16`，IPv6 开启时 `fc00::/18`）。
   - 检查 bootstrap 依赖环/启动死锁：`dns-direct`/`dns-remote` 的域名型 DoH/DoT 主机解析依赖 `dns-bootstrap`，`dns-bootstrap` 依赖 `dns-local`；`dns-local` 失效/无网络时的降级；`buildDnsServer` 对 IP 地址与域名地址、端口、路径、IPv6 方括号、SNI（1.1.1.1/1.0.0.1 特判）、scheme 的处理与 `dnsValidationError` 是否一致（含 `local`、空值、非法端口、未知 scheme）。
   - DNS 规则顺序：HTTPS/SVCB reject → 本地后缀（`bypassLan || DIRECT`）→ forcedRemoteDnsDomains（+ Google Play 域名）→ bilibili 补充域名 → direct rule sets（bilibili/dns-fake-cn/cn-domain/dns-ms-cn/dns-private）→ `dns-fake-foreign` → `evaluate` 逻辑（A/AAAA 且 `dns-not-cn` invert，`client_subnet=223.5.5.0/24`，timeout 2s）→ `match_response` `cn-ip` → fakeip → final。逐条检查是否与路由规则一致、是否有顺序导致错误分流或 DNS 泄漏。
   - fakeip 生命周期：`fakeIpEnabled` 条件、`rewrite_ttl=1`、`store_fakeip`/`store_dns`、`reverse_mapping`、`optimistic`；与 `AppRepository` 中旧策略清理（`198.18.0.0/15`、`CacheManager.clear`、`dns_policy_version`）是否一致；`clearCache` 时 cache.db/规则/映射的处理；IPv6 `strategy=ipv4_only` 与 TUN `::/0` + 规则 `ip_version 6 reject` 的组合是否自洽。
   - DNS 泄漏面：非 53 端口的 DoH/DoT/DoQ、应用内私有 DNS、`dns-direct` 查询未走代理的域名范围、`forcedRemoteDnsDomains`/Google Play/bilibili 例外是否遗漏或过度代理；`default_domain_resolver=dns-direct` 与 `default_http_client=rule-download`（detour=proxy）启动阶段是否可用。
4. **TUN、分流与代理边界**
   - TUN：`172.19.0.1/30` + `fdfe:dcba:9876::1/126`、`mtu 9000`、`auto_route`、`strict_route`、`dns_mode=hijack`、stack gvisor/system/mixed、`route_address 0.0.0.0/0 + ::/0`、`route_exclude_address` 与 `bypassLan` 的关系（Android 13 以下 `excludeRoute` 不可用时的实际效果，见 `AndroidPlatform.openTun`）。
   - `include_package`/`exclude_package`：`AppProxyMode` INCLUDE/EXCLUDE/ALL 与 `ProxyAppDefaults`、`AndroidPlatform` 中自动排除自身包名、`AppNetworking` 自身流量走 `127.0.0.1:mixed` 是否形成回环；黑白名单为空/包含不存在包/自身包时的校验与表现。
   - `mixed-in` 的监听地址（`allowLan`）、端口冲突、`route.inbound mixed-in resolve` 的作用与 `default_http_client` 的 detour 是否正确。
   - 规则集：remote（`update_interval 7d`、`initial_path`）与 local（custom）的加载/更新/缺失行为；`copyBundledRules`、`BuiltInRuleUpdater` 与启动流程；`RuleSources` URL 与 `BuiltInRuleCatalog` 的一致性；规则文件校验与断网启动。
5. **测试覆盖**
   - 对照现有 `ConfigBuilderTest`、`ConfigGoldenOrderTest`、`RestartConfigTest`、`RouteTargetResolverTest`、`BuiltInRuleCatalogTest`，指出上述关键行为中**缺少的断言或错误期望**（只列真实缺口，不要求为每个字段都加测试）。

### 5. 审计范围 D：主题与后端接入是否正确

这里「后端」既指 `AppViewModel / AppRepository / ConfigBuilder / ServiceController / libbox` 业务侧，也指 `Theme` token 与 Compose 层的接线：

1. **主题系统一致性**
   - `Theme.kt`：`SemanticColors` 新字段在四套 palette（Morandi Light/Dark、Sea Glass Light/Dark）中是否全部赋值且语义一致；`SemanticColors.cardBorder` 的 `@Composable` 使用是否正确；`semanticColorsFor`、`LocalSemanticColors`、`LocalIsDarkTheme`、`LocalThemeStyle`、`MaterialTheme.colorScheme`、`LocalAppStatusPalette` 是否始终同步；`MorandiTheme(themeMode, themeStyle)` 默认参数与现有调用方兼容。
   - 对比度：Sea Glass / Morandi 在浅色与深色下的正文（ink/ink2/muted/subtle）、按钮渐变、状态胶囊、chip、延迟胶囊、hero 文案、解锁卡片状态是否满足正文 ≥4.5:1、大字号/非文本 UI ≥3:1；`ThemeContrastTest` 的断言是否覆盖真实组合（包括半透明 dark 色合成后的底色）。
   - `ConfigureSystemBars`：切主题/深浅色/系统深浅变化时状态栏与导航栏图标明暗、edge-to-edge、Scaffold/statusBarsPadding/navigationBarsPadding 是否导致内容被遮挡或重复留白；Dialog/SecondaryDialog 全屏覆盖层的 insets。
   - 硬编码颜色/绕过 token：检查 `ui/*.kt` 是否仍有散落 `Color(0x...)`、反射/直接绘制颜色导致 Morandi 或深色模式失真；旧组件（如 `ic_settings_brand`、`HeroBackground`、已删除的 FlClash/Aurora 残留引用）是否存在死代码或资源冗余。
2. **主题偏好链路（UI → 状态 → 持久化 → 渲染）**
   - `AppSettings.themeStyle` / `themeMode` → `AppRepository.load()/saveSettings()`（`KEY_THEME_STYLE`、未知枚举值回退）→ `AppViewModel.updateThemeStyle()` → `AppUiActions.onThemeStyle` → `MainActivity` → `MorandiTheme`。
   - 切换主题/深浅色是否**错误触发 VPN restartRequired**（`configFingerprint` 是否排除 `themeMode/themeStyle`；`AppViewModel.updateSettings` 的比较逻辑）；是否影响正在运行的连接、配置构建或持久化顺序。
   - 设置页 `StyleSelector`/`ThemeSelector` 的选中态是否与实际生效值一致；修改后是否立即生效、是否在重启后保持；配置变更（`snapshot.settings` 更新）时 Compose 重组是否稳定。
3. **UI 与业务侧接线**
   - `App.kt` 的 `SingBoxApp` / `AppTab` / `showUnlock` 覆盖层与 `BackHandler`；`HomeScreen`、`NodesScreen`、`ConnectionsScreen`、`RoutingScreen`、`SettingsScreen`、`UnlockScreen` 的所有回调是否都经 `AppUiActions` 进入 `AppViewModel`/`MainActivity`/`ServiceController`，是否有 UI 直接改 `data`/`core` 或绕过业务入口的路径。
   - 关键状态映射：`connection.status` 与按钮/状态胶囊/内核卡片/`UnlockScreen` 连接判断；`restartRequired` 与 `RestartConnectionBanner`；`snapshot.selectedProfile` 为空/被删除；`routing.mode` 与 `RoutingScreen` 开关禁用和文案；`Settings` 各开关（IPv6、allowLan、应用代理、TUN、运行模式）是否与 `ConfigBuilder` 输入同步并正确触发/不触发重启。
   - `NetworkInsights` 与 `AppNetworking.openConnection`：连接态是否经 `127.0.0.1:mixed`/TUN 走代理，会不会与 VPN 自身流量形成回环或被 `include/exclude package` 排除；断开/切换节点/切换线路时 IP 与解锁结果是否清理；`UnlockScreen` 的 `LaunchedEffect` 触发条件是否会出现重复请求、无限重试、旧结果覆盖新结果、取消后状态卡死；HOME 的测试结果卡与服务详情页是否共享一致状态。
   - `LatencyTestBus` 与 `NodesScreen`、`MainActivity` 的 `onRequestLatencyTest`（未连接时提示）是否一致；`ConnectionsBus` 与 `ConnectionsScreen` 的 `active/closed` 计数、流量合计、隐藏直连是否一致。
4. **改动边界与最小化**
   - 对照 `CLAUDE.md`：本次主题/解锁功能对 `Models.kt`、`AppRepository.kt`、`AppViewModel.kt`、`AppUiActions.kt`、`MainActivity.kt` 的改动是否仅为必要的偏好与接线，是否意外改变既有业务行为或引入兼容性垫片；新增 `NetworkInsights.kt` 是否复用 `HttpFetcher` 的安全约束而非自建网络栈。
   - 资源接入：`res/drawable-nodpi/flag_*.png`、`svc_*.png` 命名与 `RegionBadge`/`UnlockScreen` 映射是否完整（16 国旗、13 服务）；`ic_drop` 等新增资源是否在 `minSdk 26` 下可用；`ic_launcher_*`/`ic_notification` 与自适应图标引用是否有效；缺失资源的回退（未知地区、未知服务）是否安全。

### 6. 输出格式

请严格按下面结构输出中文审计报告：

1. **结论摘要**（≤8 行）：总体风险判断、最需要先处理的 3 件事。
2. **调用链/配置摘要**（简短列出你实际核对的路由规则顺序、DNS server/规则顺序、主题改动链路，证明不是泛泛而谈）。
3. **问题清单**（按 P0 → P1 → P2 排序），每条使用固定字段：
   - 编号与标题
   - 严重级别：P0（VPN 失效/流量绕过/崩溃/凭据或数据丢失）/ P1（可复现功能错误/明显性能退化/状态不一致/配置错误）/ P2（边界缺陷/测试缺口/维护风险）
   - 来源：本次改动 / 既有问题
   - 位置：`path:line`（可多个）
   - 触发场景：具体输入、状态序列或配置组合
   - 影响：对性能、稳定性、路由/DNS/分流或主题接线的实际后果
   - 证据：关键代码路径/配置 JSON 片段/调用链（可引用 1–5 行代码）
   - 修复建议：最小改动方案与回归验证点
   - 验证状态：已通过单测/仅静态推断/需真机验证
4. **测试缺口**：现有测试未覆盖的关键边界，按优先级列出。
5. **未覆盖项与假设**：因缺少真机/模拟器/外部网络或上下文未能验证的部分。

如果某方向没有发现可复现问题，明确写「未发现可复现问题」，并说明已核对的关键路径，**不要为了凑数编造问题**。

---

## 可选补充指令（按需追加在提示词末尾）

- 只看本次未提交改动：`本次只审计 git diff 中的改动及其直接影响面（仍需追踪被调用方），并检查是否回归了已有行为。`
- 只看高危：`只输出 P0/P1 发现；P2 仅输出测试缺口，最多 5 条。`
- 要修复方案但不改代码：`对每个 P0/P1 给出 diff 级别的修复草案（不要实际修改文件）。`
- 要报告文件：`将完整报告写入 docs/code-audit-report.md，并在对话中给出摘要。`
