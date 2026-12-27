<div align="center">

<img src="docs/assets/spirebox-banner.svg" alt="SpireBox Android Local AI Toolkit" width="820">

# SpireBox · 尖塔盒子

**让推理留在手机，让爬塔随时开始。**

《杀戮尖塔》与《杀戮尖塔2》安卓独立 AI 爬塔工具箱

[![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84)](docs/android-guide.md) [![ARM64](https://img.shields.io/badge/Platform-ARM64-556C84)](docs/android-guide.md) [![最新版](https://img.shields.io/badge/APK-Latest-2F8F77)](https://github.com/lib935059-create/SpireBox/releases/latest)

<a href="https://github.com/lib935059-create/SpireBox/releases/latest"><img src="https://img.shields.io/badge/Download_APK-Latest-2F8F77?style=for-the-badge" alt="下载最新版 APK"></a>

[下载安装](https://github.com/lib935059-create/SpireBox/releases/latest)　·　[使用教程](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.3.0)　·　[源码下载](https://github.com/lib935059-create/SpireBox/tree/release/spirebox-2.3.0)　·　[问题反馈](https://github.com/lib935059-create/SpireBox/issues)

</div>

## 安卓正式版下载（v2.3.0 · 双塔按需下载版）

**[最新版发布页](https://github.com/lib935059-create/SpireBox/releases/latest)** ｜ [下载 2.3.0 APK（90.6 MiB）](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.0/SpireBox-2.3.0-arm64.apk) ｜ [源码与验证说明](https://github.com/lib935059-create/SpireBox/tree/release/spirebox-2.3.0)

- Android 9+ / ARM64；无需 Termux、Root 或付费 API。两座塔均使用本机推理。
- 塔一支持铁甲战士完整 AI：出牌模型按需下载 48.8 MiB，击心率估值模型另需 97.5 MiB。可本地导入；已下载模型可离线使用。安装包大小不含模型与解压空间。
- 塔一请使用支持 Java MOD 的启动器，原生商店版不适用；具体配对及安装步骤见 [2.3.0 发布说明](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.3.0)。塔二仍使用匹配的 SpireAdvisor 与角色模型。
- **升级注意：** 私测 2.2.8 可覆盖安装；公开 2.1.2 的包名及签名不同，可并存，但模型和配置不会自动迁移。切换前停止旧服务。2.3.0 真机表现仍待反馈。

## 功能简介

- **安卓独立运行**：直接安装 APK，不需要 Termux、Root 或常驻电脑。
- **本地 AI 推理**：通过手机本地服务为 SpireAdvisor 提供决策，无需付费 API。
- **按需管理模型**：选择需要的角色模型，支持下载和离线导入；空闲时释放推理资源。
- **游戏接入指南**：在应用内查看版本组合、服务状态及诊断信息。

> SpireBox 是社区辅助工具，不是游戏官方产品。实际兼容性以真机测试为准。

## 旧版塔二 APK 下载安装（v2.1.2）

以下步骤保留作旧版参考，不是 2.3.0 塔一接入说明。

| 项目 | 要求 |
| --- | --- |
| 系统 | Android 9 及以上 |
| 架构 | ARM64 |
| 游戏 | 合法获取且已经能够在安卓启动器运行的《杀戮尖塔2》 |
| MOD | 与游戏版本匹配的 [SpireAdvisor](https://github.com/YuuLuo/spire-advisor) |

**[下载 SpireBox-2.1.2-arm64.apk](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk)** ｜ [查看 Releases](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2)

1. 安装并打开 SpireBox，在「接入指南」选择实际游戏版本。
2. 下载或导入角色模型，启动推理服务，等待「本机就绪」。
3. 启用匹配版本的 SpireAdvisor MOD，关闭其自动启停本地服务，并设置 `127.0.0.1:47800`。
4. 完全退出游戏再重新打开。

完整操作步骤、模型版本及排障方法见 [安卓使用教程](docs/android-guide.md)。

## 版本兼容

| 《杀戮尖塔2》 | SpireAdvisor | 模型 |
| --- | --- | --- |
| v0.114.0 | v1.7.4 | SpireNet v2.2 |
| v0.115.0 | v1.9.0 | SpireNet v2.2 |

以上是 v2.1.2 的接入组合，不代表全部机型及启动器均已验证。其他版本及新启动器适配情况需另行测试。

## 常见问题

- **游戏切到全屏后 AI 断开？** 部分 vivo 手机可先开启游戏小窗，检查推理回包数及系统后台设置。
- **启动服务失败？** 检查是否有其他服务占用 `47800`，及模型和 MOD 的版本是否匹配。
- **遇到 Bug？** 在控制台复制诊断信息，通过 [Issues](https://github.com/lib935059-create/SpireBox/issues) 反馈，并注明设备、游戏和 MOD 版本。不要发送账号凭据或个人数据。

更详细的处理方法请参考 [使用教程与排障](docs/android-guide.md#后台运行与排障)。

## 旧版源码与校验（v2.1.2）

| 资源 | 下载 |
| --- | --- |
| 安卓独立版源码 | [SpireBox-2.1.2-Source.zip](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip) |
| SHA-256 校验 | [SHA256SUMS.txt](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SHA256SUMS.txt) |

请下载专门发布的独立版源码 ZIP，而不是 GitHub 自动生成的 Source code 压缩包。本项目不包含游戏本体或模型权重。

## 相关项目与鸣谢

感谢 [SpireAdvisor](https://github.com/YuuLuo/spire-advisor)、[SpireNet](https://github.com/YuuLuo/spirenet/releases/tag/v2.2) 的维护者与贡献者。请使用正版游戏，遵守上游项目及第三方许可；第三方许可可从应用内「接入指南」导出。

---

<div align="center">

喜欢本项目，欢迎点亮 Star。

<sub>[历史版本说明归档](docs/termux-legacy.md)</sub>

</div>
