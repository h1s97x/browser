# 浏览器

Android 轻量浏览器，包名 `com.zenkit.browser`，全简体中文界面。书签、历史、快捷入口与设置均保存在本机，无账号、无云同步、无广告。

## 主要功能

- 地址栏 / 搜索：输入网址直接访问，输入文字按所选搜索引擎（百度 / 必应 / 谷歌 / 搜狗）搜索；聚焦输入时从本机书签与历史记录给出联想建议（网址 / 标题匹配，书签优先，最多 6 条，点击直接打开）
- 导航：前进 / 后退 / 刷新 / 停止、加载进度条，返回键先退网页历史再回主页
- 主页：可编辑的常用站点快捷入口，编辑模式下长按拖动可调整顺序，页面菜单可把当前网页一键添加到快捷入口，内置离线说明页
- 多标签页：最多 20 个，可新建、切换、关闭；关闭的网页标签记入「最近关闭」列表（最新在前，最多 10 条，保存在本机，重启应用后仍可恢复），可在标签页弹层中一键恢复（达到上限时保留条目并提示）；页面里 `target=_blank` 或 `window.open` 的链接会在新标签页打开；标签列表、当前选中项与最近关闭列表保存在本机，下次打开自动恢复（非当前标签懒加载）
- 网页交互：网页 `alert` / `confirm` / `prompt` 使用应用内对话框；`<input type="file">` 通过系统文件选择器（SAF）选取，支持类型过滤与多选；网页请求摄像头 / 麦克风 / 定位时弹出应用内对话框由用户选择（仅本次允许，允许后再申请系统运行时权限）；支持页内查找（显示匹配数并可上一个 / 下一个跳转）
- 下载：http / https 链接交给系统下载管理器，下载页展示状态、进度与大小，支持打开与移除；网页生成的 `data:` 与 `blob:` 链接由应用读回内容后保存到本机下载目录并出现在同一列表；下载完成或失败时在应用内提示文件名并自动刷新列表
- 书签与历史：地址栏一键收藏；书签页支持手动新增与编辑（名称与网址，留空名称回退为网址，仅接受 http / https 网址）、搜索、删除，以及标准 HTML 书签文件（Netscape Bookmark File Format）导入导出——通过系统文件选择器读写，无需存储权限，可与其他浏览器互通；导入时自动合并去重并提示新增 / 更新 / 跳过数量（仅保留 http / https / file 链接，文件夹结构扁平化）；历史自动记录 http / https 访问（最多 500 条），支持搜索、删除与清空
- 无痕模式：开启后与普通会话隔离 Cookie、缓存与本地存储（进入时快照普通 Cookie 并清空网页数据，退出时清空无痕数据并尽力恢复普通会话数据），且不写入浏览历史与标签页快照
- 隐私拦截：广告与跟踪拦截总开关（内置静态规则，拦截第三方广告 / 统计 / 跟踪器 / 社交组件请求）；隐私面板查看当前页面拦截数量与按类型分类、本次会话与累计统计（累计持久化、可清零），按站点汇总并可对单个站点放行或恢复拦截
- 阅读模式：页面菜单一键提取正文并干净排版，支持字号增减、行距（紧凑 / 标准 / 宽松）与背景（浅色 / 纸张 / 深色），深色主题适配；排版偏好保存在本机，下次进入阅读模式或重启后沿用；提取失败时提示并保持原网页，返回键退出
- 安全基线：HTTPS 访问策略（关闭 / 优先 / 仅 HTTPS；优先自动升级 http 链接并在连接失败时回退一次，仅 HTTPS 阻止明文链接与下载）；证书错误弹出明确警告，确认后才继续；可选外链跳转确认与下载确认（默认关闭）；HTTPS 页面自动拦截明文子资源并显示拦截计数横幅
- 设置：主页地址、搜索引擎、网页字号（小 / 标准 / 大 / 特大）、主题（跟随系统 / 浅色 / 深色）、无痕开关、广告与跟踪拦截、HTTPS 访问策略、外链跳转确认、下载确认、清除缓存与 Cookie（不删除书签、历史与设置；无痕模式下只清无痕数据）
- 界面：浅色 / 深色主题自适配，圆角卡片、按压回弹与轻量触感、列表错峰入场、流光加载骨架与页面切换过渡
- 网页加载失败时显示中文错误页，可重试或返回主页

## 系统要求

- Android 8.0（API 26）及以上，目标 API 36
- 需要系统 WebView

## 安装与构建

- 需要 JDK 17+ 与 Android SDK。
- 依赖共享库 zenkit-common（JitPack 坐标 `com.github.h1s97x:common:v0.1.0`，仓库 `https://jitpack.io`，首次解析需要联网）；本地有 zenkit-common 源码时可加 `-PzenkitCommonPath=<zenkit-common 路径>` 以源码方式构建。
- 构建安装包：`./gradlew :app:assembleDebug`，产物为 `app/build/outputs/apk/debug/app-debug.apk`。
- 运行单元测试：`./gradlew :app:testDebugUnitTest`。

## CI 与覆盖率

- **持续集成**：CNB 通过 `.cnb.yml` 与 `ci/android.Dockerfile`（JDK 17 + Android SDK 36）运行流水线，并挂载 `gradle:/root/.gradle:copy-on-write` 缓存：
  - 推送 `main`：`build-and-test` 运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；同一推送还会由 `sync-to-github` 同步到 GitHub 同名仓库。
  - Pull Request 到 `main`：`pull-request-check` 运行同样的测试、构建、ktlint 与覆盖率检查；不引用密钥、不同步 GitHub。
- **覆盖率**：使用 Kover Gradle 插件 `0.9.11`（Apache-2.0），仅统计 `:app` debug 变体的本地 JVM 单元测试（22 个测试类 / 252 项测试），不包含 `androidTest` / 真机插桩测试；统计范围包含 Compose UI、依赖 `Context` / `WebView` 的实现与 `BuildConfig` 等。
- **最低门槛**：`app/build.gradle.kts` 的 Kover 验证规则要求 debug 变体行覆盖率（LINE）不低于 **23%**（`minBound(23)`），低于门槛时 `koverVerifyDebug` 失败并阻断流水线。
- **当前基线（2027-01-01）**：行 27.97%（1806 / 6457）、指令 21.67%（14835 / 68473）、分支 30.55%（1073 / 3512）、方法 30.80%（328 / 1065）、类 50.43%（118 / 234）。门槛按当前行覆盖率留出约 5.0 个百分点波动余量。
- **本地执行**：

  ```bash
  # 单测、构建、ktlint 与覆盖率门槛一次跑完
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug

  # 单独生成 HTML / XML 覆盖率报告（会自动运行 debug 单测）
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  本地首次构建如未发布 JitPack 依赖，可在命令后追加 `-PzenkitCommonPath=<zenkit-common 源码目录>`。覆盖率报告位于 `app/build/reports/kover/htmlDebug/index.html` 与 `app/build/reports/kover/reportDebug.xml`，详细基线见 [docs/ENGINEERING.md](docs/ENGINEERING.md)。

## 权限与隐私

- 声明 `INTERNET` 权限，用于加载网页与下载文件。
- 声明 `CAMERA`、`RECORD_AUDIO`、`ACCESS_FINE_LOCATION`、`ACCESS_COARSE_LOCATION` 权限：仅在网页请求摄像头 / 麦克风 / 定位且用户先在应用内弹窗点「允许」后，才会弹出系统权限请求；不在后台使用，不记住网页授权选择。摄像头、麦克风、定位硬件特性均声明为非必需（`required="false"`）。
- 显式允许明文流量（`usesCleartextTraffic`），以便打开 `http://` 网页。
- 不申请存储权限：http / https 下载由系统下载管理器写入公共下载目录；`data:` / `blob:` 下载在 Android 10+ 通过 MediaStore 写入公共下载目录，在 Android 8–9 写入应用专属外部下载目录并通过 FileProvider 授权系统查看器只读打开；书签 HTML 导入导出通过系统文件选择器（SAF）读写用户指定的文件。
- 不申请通讯录、通知等权限；没有账号体系，不上传任何数据。

## 已知限制

- 标签页恢复只保存地址、标题与选中项，不保存网页前进后退栈、滚动位置与表单内容；无痕模式下不写入标签页快照。
- 「最近关闭」列表保存在本机（最多 10 条），重启应用后自动恢复；不记录空白主页标签，无痕模式下不记录关闭的标签，进入或退出无痕时会清空列表并同步清除本机保存的记录。
- 书签 HTML 导入导出为扁平列表：不保留文件夹层级，仅支持 Netscape 格式（Chrome / Edge / Firefox / Safari 导出文件）；导入仅保留 `http://`、`https://`、`file://` 链接，`javascript:`、`place:` 等无效链接与重复 URL 会被跳过；单文件上限 5 MB。
- 无痕隔离基于单进程 WebView 的「会话切换 + 全局清理 + Cookie 快照恢复」：WebView 的 Cookie、缓存与本地存储是应用级全局数据，无法真正分区。进入无痕时会清空普通会话的 Cookie、缓存与网站本地存储（普通站点可能需重新登录，localStorage / IndexedDB 数据不保留）；退出无痕或异常退出后恢复时，仅能写回进入前记录的普通 Cookie（最多来自标签页 / 历史 / 书签 / 快捷入口 / 主页的 100 个站点，且丢失 Path / Expires / HttpOnly / SameSite 等属性）。
- 「清除缓存与 Cookie」在普通模式下清空整个应用的网页数据；无痕模式下只清无痕数据，进入前的普通 Cookie 快照保留到退出无痕时恢复。
- 网页权限每次请求都会弹窗询问，不记忆选择；仅支持摄像头、麦克风、定位，受保护媒体播放（`PROTECTED_MEDIA_ID`）自动允许，MIDI 等不支持资源自动拒绝。
- 广告与跟踪拦截使用内置静态域名规则，不支持远程更新与自定义规则；本次会话计数重启后清零，按站点放行设置与累计统计持久化保存。
- 阅读模式依赖注入脚本提取正文，复杂页面（强脚本渲染、非文章结构）可能提取失败或遗漏内容，失败时保持原网页；字号 / 行距 / 背景偏好保存在本机，换页、重启应用后再次进入阅读模式沿用上次设置。
- HTTPS「优先」的升级与回退：回退记忆仅本次会话有效（重启后重新升级），证书错误不回退；「仅 HTTPS」同时阻止 http 下载；外链跳转确认只覆盖页面内跳转到其他站点，地址栏直接输入不受影响；HTTPS 策略与外链 / 下载确认默认关闭。混合内容拦截始终开启，横幅计数按当前页面统计，导航后清零。
- `data:` / `blob:` 下载需整体读入内存，单文件上限 32 MB；`blob:` 通过注入脚本分片读回（约 30 秒超时），页面脚本禁用时不可用；Android 8–9 保存到应用专属下载目录，卸载应用会一并删除。
- 深色模式只改变应用界面，不会强制网页内容变暗。
- 地址栏联想只基于本机书签与历史记录，不提供联网搜索建议；最多显示 6 条，同一网址只出现一次（书签优先）。
- 书签手动新增 / 编辑与「添加到快捷入口」仅接受 `http://` / `https://` 网址（可省略协议，自动补全为 `http://`）；网址与已有记录重复时合并更新为一条。
- 文件选择通过系统文件选择器完成，无需存储权限。

## 许可证

Apache License 2.0，见 [LICENSE](LICENSE)。
