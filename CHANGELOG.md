# 更新日志

本项目遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 风格，版本号遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [未发布]

### 变更

- 启动图标接入 ZenKit v2 图标包 `browser` 正式资产（晴空蓝 #2F7BD6，地球外环 + 经线椭圆 + 赤道线）：432×432 自适应前景 / 背景 PNG（`mipmap-xxxhdpi`）、五档密度 `ic_launcher.png` / `ic_launcher_round.png` 兜底与 `mipmap-anydpi-v26` 自适应配置，移除原有占位矢量 drawable；图标包未提供 monochrome 单色层，未接入 API 33+ 主题图标。

### 修复

- 允许加载 `http://` 明文网页（清单显式声明 `usesCleartextTraffic`）。
- 为 WebView 接入下载监听，页面中的下载链接可正常入队系统 `DownloadManager`。
- 书签 / 历史 / 下载 / 设置子页面补齐主题渐变底色与状态栏、手势条避让，修复深色模式下露出系统浅色窗口底、标题被状态栏遮挡的问题。
- 「打开」已下载文件改用系统下载提供者的 `content://` URI 并授予临时读权限，修复 Android 7+ 上因 `file://` 暴露导致的「无法打开该文件」。
- 网页加载未知错误优先显示 WebView 返回的错误描述。

## [0.1.0] - 2026-12-29

首个 MVP 版本。

### 新增

- 基于系统 WebView 的简体中文轻量浏览器：地址栏支持网址直达与搜索引擎（百度 / 必应 / 谷歌 / 搜狗）搜索，提供前进 / 后退 / 刷新 / 停止与加载进度条。
- 主页常用站点快捷入口：默认 8 个站点，可编辑、新增、删除、恢复默认；内置本地离线说明页（`assets/about.html`），用于无外网时验证加载、JavaScript、链接跳转与前进后退。
- 多标签页：底部弹层展示标签列表，支持新建、切换、关闭，上限 20 个。
- 下载：通过系统 `DownloadManager` 下载 `http` / `https` 链接，下载页展示状态、进度、大小，支持刷新、打开、移除。
- 书签与历史：DataStore 本地持久化；书签支持收藏 / 取消、搜索、删除；历史按 URL 去重、按日期分组，支持搜索、单条删除与清空。
- 无痕模式：横幅提示且不写入浏览历史。
- 设置页：主页地址、搜索引擎、网页字号（小 / 标准 / 大 / 特大，含预览）、主题（跟随系统 / 浅色 / 深色）、无痕开关、版本信息。
- 浅色 / 深色主题、系统栏图标对比度同步与页面切换、按压缩放、分段控件等动效。
- 网页加载失败中文错误页（重试 / 返回主页）。
- 仅申请 `INTERNET` 权限，无账号、无上传、无统计。

### 工程

- 初始化 ZenKit 浏览器工程骨架（Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2 / Compose / DataStore，composite build 引用 `zenkit-common`）。
- 自绘占位自适应图标（ZenKit 图标包无 browser 资产）。
- 61 个 JVM 单元测试；debug APK 可构建。
