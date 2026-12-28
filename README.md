# ZenKit 浏览器

ZenKit 套件中的原生 Android 轻量浏览器（MVP），包名 `com.zenkit.browser`。

- 全简体中文界面
- 基于系统 WebView：地址栏 / 搜索、前进 / 后退 / 刷新 / 停止、多标签页、下载、书签、历史、无痕模式、设置
- 仅申请 `INTERNET` 权限（ZenKit 中唯一需要联网的应用），无账号、无上传

> 工程骨架阶段：功能实现与完整说明见后续提交。

## 构建

```bash
GRADLE_USER_HOME=F:/gradle ./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
```

## 许可证

Apache License 2.0，见 [LICENSE](LICENSE)。
