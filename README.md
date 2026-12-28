# ZenKit 浏览器

ZenKit 套件中的原生 Android 轻量浏览器（MVP），包名 `com.zenkit.browser`，全简体中文界面。

> 当前状态：**v0.1.0（MVP）可构建运行**，61 个 JVM 单元测试全部通过，已在 API 36 模拟器上完成功能实测（记录见 [TODO.md](TODO.md)）。

## 功能

- **地址栏 / 搜索**：输入网址直接访问；输入普通文字按所选搜索引擎（百度 / 必应 / 谷歌 / 搜狗）搜索；支持一键清空。
- **导航**：前进 / 后退 / 刷新 / 停止、加载进度条、系统返回键先退网页历史再回主页。
- **主页**：常用站点快捷入口（默认 8 个），可编辑、新增、删除、恢复默认；底部固定「离线说明页」入口（内置 `file:///android_asset/about.html`，无外网也可验证加载、JavaScript、链接跳转与前进后退）。
- **多标签页**：底部弹层列出全部标签（最多 20 个），可新建、切换、关闭。
- **下载**：`http` / `https` 链接交给系统 `DownloadManager` 下载，下载页展示状态、进度、大小，支持刷新、打开、移除。
- **书签**：地址栏一键收藏 / 取消收藏，书签页支持搜索与删除，本地持久化。
- **历史**：自动记录访问过的网页（同一 URL 去重并刷新时间，仅记录 `http` / `https`，最多保留 500 条），按「今天 / 昨天 / 月日 / 年月日」分组，支持搜索、单条删除与清空。
- **无痕模式**：开启后顶部显示横幅，不再写入浏览历史（不隐藏已有历史）。
- **设置**：主页地址（留空使用内置主页）、搜索引擎、网页字号（小 / 标准 / 大 / 特大，作用于 WebView `textZoom`，附预览）、主题（跟随系统 / 浅色 / 深色）、无痕模式开关、版本信息。
- **主题与动效**：浅色 / 深色两套调色板；页面切换淡入淡出 + 轻微位移；按压反馈、分段控件选中动画、无痕横幅展开 / 收起动画、标签页底部弹层；系统状态栏与导航栏图标随主题切换深浅。
- **错误兜底**：网页加载失败时显示中文错误页，可重试或返回主页。
- **完全本地**：书签、历史、快捷入口、设置保存在本机 DataStore，无账号、无云同步、无统计、无广告。
- **应用图标**：已接入 ZenKit v2 图标包 `browser`（晴空蓝 #2F7BD6，地球外环 + 经线椭圆 + 赤道线）：432×432 自适应前景 / 背景 PNG（`mipmap-xxxhdpi`）+ 五档密度传统 `ic_launcher.png` / `ic_launcher_round.png` 兜底 + `mipmap-anydpi-v26` 自适应配置，Manifest 使用 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`；图标包未提供 monochrome 单色层，未接入 API 33+ 主题图标。

## 权限说明

本应用是 ZenKit 套件中**唯一**需要 `INTERNET` 权限的应用，原因：浏览器必须联网加载网页和下载文件。

- `AndroidManifest.xml` 中只声明了 `android.permission.INTERNET` 一项。
- 清单里显式声明 `android:usesCleartextTraffic="true"`：Android 9+ 默认禁止明文流量，浏览器需要能打开 `http://` 网页。
- 不申请存储权限：下载完全交给系统 `DownloadManager`，由系统写入公共下载目录并展示通知。
- 不申请相机、位置、通讯录、通知等任何其他权限；没有账号体系，不上传任何数据。
- 说明：合并后的 APK 清单里还会看到 `com.zenkit.browser.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，这是 AndroidX Core 自动合入的应用内签名级保护权限（用于约束动态广播接收器），不是用户可授权的运行时权限，也不会弹窗。

## 开源实现借鉴

动手前调研了现成的开源轻量 Android 浏览器（FossifyOrg 目前没有浏览器仓库）：

- [Lightning-Browser](https://github.com/anthonycr/Lightning-Browser)（MPL-2.0）：借鉴地址栏「网址还是搜索词」的判断思路、文件下载时携带 Cookie / User-Agent 并推断文件名的做法、无痕模式跳过历史写入的划分方式。
- [Fulguris](https://github.com/Slion/Fulguris)（"Other" 自定义许可）：借鉴每个标签各自持有 WebView 与标签模型的状态划分、历史按 URL 去重并更新时间。

仅借鉴结构与交互思路，未复制任何源代码；本仓库代码全部为独立编写，采用 Apache-2.0 许可。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- 网页容器：系统 WebView（开启 JavaScript、DOM Storage；字号通过 `textZoom` 调节）
- 持久化：DataStore Preferences 1.3.0
- ViewModel：lifecycle 2.10.0 + `collectAsStateWithLifecycle`
- 共享设计系统：`com.zenkit:common` 0.1.0（通过 `-PzenkitCommonPath` 以 composite build 引用，本仓库不修改；复用 `ZenKitShapes`，其余调色板与图标为应用自有）
- 单元测试：`kotlin("test-junit")` + `kotlinx-coroutines-test`
- 第三方依赖仅 Compose / AndroidX / DataStore / `zenkit-common`，无 GMS、无广告或统计 SDK

## 模块结构

```
app/src/main/kotlin/com/zenkit/browser/
├── BrowserApplication.kt      # 应用入口，持有 AppContainer
├── AppContainer.kt            # 手动依赖容器（存储 / WebView 控制器 / 下载器）
├── MainActivity.kt            # 唯一 Activity，edge-to-edge，挂载 Compose
├── domain/                    # 纯 Kotlin 领域模型与规则（可单测）
│   ├── AddressResolver.kt     # 网址 / 搜索词解析
│   ├── Settings.kt            # 主题、搜索引擎、字号、BrowserSettings
│   ├── Shortcuts.kt           # 默认快捷入口与增删改规则
│   ├── Bookmarks.kt           # 书签模型与操作
│   ├── History.kt             # 历史模型、去重、搜索与时间分组
│   ├── Downloads.kt           # 下载状态映射与进度
│   └── BrowserStateCodec.kt   # DataStore JSON 编解码
├── data/                      # BrowserStore 接口 + DataStore 实现；Downloader 接口 + 系统 DownloadManager 实现
├── web/                       # BrowserWebController 接口 + 系统 WebView 实现（按标签管理 WebView）
├── session/                   # BrowserViewModel、BrowserTab、BrowserUiState
└── ui/
    ├── BrowserApp.kt          # 路由、主题包裹、返回键、Snackbar
    ├── theme/                 # 浅 / 深色板、圆角、字阶
    ├── components/            # 手绘 Canvas 图标与通用组件
    └── screen/                # 主界面、主页、书签、历史、下载、设置
app/src/main/assets/about.html # 内置离线说明页
app/src/main/res/
├── mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/  # 五档密度传统 ic_launcher.png / ic_launcher_round.png 兜底
├── mipmap-xxxhdpi/              # 432×432 自适应前景 / 背景 PNG（ic_launcher_foreground.png / ic_launcher_background.png）
└── mipmap-anydpi-v26/           # Adaptive Icon 配置（ic_launcher.xml / ic_launcher_round.xml）
app/src/test/...               # 61 个 JVM 单元测试
```

## 构建与测试

依赖离线缓存位于 `F:/gradle`（`GRADLE_USER_HOME`）：

```bash
cd F:/code/h1s97x/browser
GRADLE_USER_HOME=F:/gradle ./gradlew :app:testDebugUnitTest :app:assembleDebug \
  -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --offline --console=plain
```

- APK 输出：`app/build/outputs/apk/debug/app-debug.apk`
- 单元测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`

## 图标说明

启动图标接入 ZenKit v2 图标包 `browser` 正式资产（晴空蓝 #2F7BD6，地球外环 + 经线椭圆 + 赤道线），资产来源 `F:/code/h1s97x/zenkit-app-icons-v2/png/browser{,-foreground,-background}.png`：

- 自适应层：`res/mipmap-xxxhdpi/ic_launcher_foreground.png` 与 `ic_launcher_background.png`（432×432，逐字节复制自图标包）。
- 传统兜底：五档密度 `ic_launcher.png` / `ic_launcher_round.png`（mdpi 48、hdpi 72、xhdpi 96、xxhdpi 144、xxxhdpi 192，由 1024 主图标 LANCZOS 缩放）。
- 自适应配置：`res/mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用 `@mipmap/ic_launcher_background` / `@mipmap/ic_launcher_foreground`；Manifest 指向 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`。
- 图标包未提供 monochrome 单色层，未接入 API 33+ 主题图标；界面内图标仍为 Canvas 自绘（`ui/components/BrowserIcons.kt`）。

## 已知限制（MVP）

- 标签页不跨进程持久化，进程被回收后回到单个主页标签。
- 无痕模式只控制不写历史，不隔离 Cookie、缓存与 localStorage。
- 深色模式只改变应用界面，不会强制网页内容变暗（由网页自身主题决定）。
- `blob:` / `data:` 链接下载不支持（系统 `DownloadManager` 无法直接处理）。
- 未处理文件选择上传、JavaScript 弹窗（alert / confirm / prompt）、`target=_blank` 新窗口与网页权限请求（默认拒绝）。
- 下载由系统 `DownloadManager` 执行：在 Android 16 上它要求当前网络通过系统联通性校验（VALIDATED），未通过校验的网络（例如部分模拟器蜂窝网络）下载会停留在「等待中」。
- 下载页「打开」通过 `content://` URI 交给系统应用选择器，实际能否预览取决于设备上安装的查看器；「移除」调用 `DownloadManager.remove`，会同时删除系统下载记录与已下载的文件本体。

## 验证情况

- 单元测试：61 个 JVM 单元测试全部通过（`./gradlew :app:testDebugUnitTest`）。
- 模拟器（API 36，1080×2400）：已实测地址栏 / 搜索、前进后退刷新停止、主页与快捷入口增删改、多标签页、书签、历史（记录 / 搜索 / 单条删除 / 无痕不写入）、下载（入队、进度、打开、移除）、设置（主页、搜索引擎、字号、主题、无痕）、错误页与深 / 浅色界面；本次用本地 HTTP 服务（`http://10.0.2.2:8765`）与公网页面共同验证。逐项记录与未验项见 [TODO.md](TODO.md)。

## 许可证

Apache License 2.0，见 [LICENSE](LICENSE)。
