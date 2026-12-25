# CLAUDE.md

面向 Android（Jetpack Compose）与 Windows 桌面端开发的基础规范。

## 界面设计（克制、原生质感、去 AI 味）

- 优先使用原生设计体系：Android 遵循 Material 3，Windows 遵循 Fluent Design；组件、字号、圆角、动效优先复用既有实现与主题 token，不另起一套视觉语言。
- 配色使用现有主题语义色（如 `MorandiTheme`、`AppSemanticColors`、`LocalAppStatusPalette`、`MaterialTheme.colorScheme`），禁止在页面里硬编码零散颜色值。
- 禁止：廉价彩虹渐变、紫色霓虹/发光特效、重阴影、大面积模糊与玻璃拟态堆叠、无功能的装饰性图形。
- 卡片与层级必须清晰：通过明确的描边或背景明度差区分层次，不靠重投影。正文文字对比度不低于 4.5:1，大字号及非文本 UI 元素不低于 3:1。
- 间距严格对齐 4/8 网格与项目既有间距、圆角 token（如 `AppSpacing`、`AppRadii`），不随手写偏心距。
- 动效短促、有目的（约 150–250ms），克制使用缓动与位移；尊重系统减少动态效果设置。
- 新增页面前先搜索并复用现有组件；不过度抽象，不为一次性需求提前造轮子。
- UI 改动需通过编译和现有对比度测试，并尽量在真机/模拟器或桌面窗口截图中核对实际效果。

## 代码审计与改动边界

- 修改 UI 时严禁擅自改动底层核心业务逻辑、网络请求、订阅/配置构建、VPN/服务控制与状态管理（ViewModel、Repository、数据模型）；确需改动时先说明原因并征得确认。
- 每次功能完成后主动自查：
  - 协程：使用正确的生命周期作用域（`lifecycleScope`、`rememberCoroutineScope`、`viewModelScope`），任务可取消；避免 `GlobalScope`、`LaunchedEffect` 重复启动和无人回收的收集器。
  - 内存：及时注销监听器与回调、取消 Flow 收集；长生命周期对象不持有 Activity/Context，避免 Bitmap、Drawable 与缓存无界增长。
  - 主线程：网络、磁盘 IO、JSON 解析、配置构建等耗时操作放到 `Dispatchers.IO` / `Dispatchers.Default`，不阻塞主线程。
  - 空边界：空列表、`null`、首次加载、网络失败、权限拒绝、断连重连等状态必须有明确处理，不崩溃、不静默失败。
- 代码审计优先关注正确性与可复现问题，报告需给出具体触发场景；不做无依据的风格挑刺，不为通过测试而弱化断言。
- 改动后运行相关编译与单元测试；不提交无法解释的兼容性垫片、注释掉的旧代码或无关重构。
