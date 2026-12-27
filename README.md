<div align="center">

<img src="docs/assets/spirebox-banner.svg" alt="SpireBox Android Local AI Toolkit" width="820">

# SpireBox · 尖塔盒子

《杀戮尖塔》和《杀戮尖塔 2》的 Android 本地 AI 辅助工具

**[下载 2.3.1 正式版 APK · 90.6 MiB](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SpireBox-2.3.1-arm64.apk)**　·　[版本说明](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.3.1)　·　[校验文件](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SHA256SUMS.txt)

</div>

Android 9+，仅 ARM64。本项目是社区辅助工具，需自备正版游戏和支持相应 MOD 的启动器。安装后按需下载模型，推理在手机本地完成。无需 Termux、Root 或常驻电脑。

## 关掉小窗后 AI 暂停

在控制台点右上角「后台设置」，根据手机品牌查看允许后台运行、自启动与锁定任务的步骤。点品牌栏可更改识别结果。2.3.0 用户可直接覆盖安装，无需重新下载模型、导出 MOD 或重建配对。

[各品牌设置与界面预览](android/2.3.1/BACKGROUND.md)

## 塔一

在紫水晶等支持桌面 Java MOD 的启动器中使用。当前全程托管适配铁甲战士。在盒子「配对与 MOD 管理」导出两个 JAR，启用后完全重启游戏。请将个人配对文件留在自己的设备上。2.2.8 用户可直接覆盖安装并保留模型和配对。GitHub 2.1.2 使用另一包名和签名，升级前先停止旧服务。

| 需要的功能 | 首次下载 | 使用方式 |
| --- | ---: | --- |
| 轻量规则提示 | 0 | 在游戏内开启轻量模式 |
| AI 推荐、高亮、自动战斗及托管 | 48.8 MiB | 在盒子下载出牌模型，启动服务再进入游戏 |
| 击心率曲线 | 另加 97.5 MiB | 在模型页下载地图和战斗估值模型 |

拖动面板任一行可移动整组，点「全自动」或「全手动」切换控制权。点击心率或牌组展开详情，设置中可恢复分体模式。遇到中断时可保留游戏小窗。

[首次配对、模型直链和离线导入](android/2.3.1/RELEASE.md) · [源码与构建](android/2.3.1/README.md) · [反馈问题](https://github.com/lib935059-create/SpireBox/issues)

## 塔二

在盒子中选择游戏版本，按角色下载或导入模型，导出对应 MOD 并在启动器启用。启动服务后，配置 SpireAdvisor 连接 `127.0.0.1:47800`，关闭重复的自动启停服务。

| 游戏版本 | SpireAdvisor | 模型 |
| --- | --- | --- |
| 0.115.0 | 1.9.0 | SpireNet 2.2 |
| 0.114.0 | 1.7.4 | SpireNet 2.2 |

[塔二旧版教程](docs/android-guide.md) · [历史命令行工具](docs/termux-legacy.md)

## 鸣谢

感谢 [Apotheosis](https://github.com/StS-Apotheosis/Apotheosis)、[SpireAdvisor](https://github.com/YuuLuo/spire-advisor)、[SpireNet](https://github.com/YuuLuo/spirenet)、ModTheSpire、BaseMod 和 CommunicationMod 的作者。第三方许可可在盒子内导出。项目与 Mega Crit 无隶属关系。
