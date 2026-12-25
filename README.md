<div align="center">

# ⚔️ SpireBox

**《杀戮尖塔2》安卓 AI 爬塔工具箱 · 独立 APK**

![Android](https://img.shields.io/badge/Android-9%2B-green)
![Version](https://img.shields.io/badge/version-v2.1.2-blue)
![Platform](https://img.shields.io/badge/platform-ARM64-green)
![Release](https://img.shields.io/badge/release-beta-orange)

本地推理 · 按需启动 · 空闲释放模型

**[⬇ 下载 SpireBox-2.1.2-arm64.apk（92.1 MB）](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk)**

[版本发布页](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2) · [安卓源码](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip) · [反馈问题](https://github.com/lib935059-create/SpireBox/issues)

</div>

## 项目简介

SpireBox 是面向 Android ARM64 手机的社区 AI 辅助工具箱，为游戏内 SpireAdvisor MOD 提供本地推理服务。独立 APK 无需 Termux、Root、常驻电脑或付费 API。**当前版本为独立测试版**，各机型及游戏场景的兼容性仍需真机验证。

## 适用环境

- Android 9 及以上、ARM64 设备。
- 已合法获取《杀戮尖塔2》并能在安卓移植启动器中正常运行。
- 需要安装与实际游戏版本匹配的 SpireAdvisor MOD，并下载或导入所需的角色模型。

| 游戏版本 | SpireAdvisor | 模型 |
| --- | --- | --- |
| v0.114.0 | v1.7.4 | SpireNet v2.2 |
| v0.115.0 | v1.9.0 | SpireNet v2.2 |

以上为 v2.1.2 接入指南中的版本组合，不表示所有设备、启动器或其他游戏版本均已验证。

## 安装与使用

1. 下载并安装 APK。已有同签名旧版本的用户先停止服务，再覆盖安装；避免因卸载而丢失模型。
2. 打开「接入指南」，选择实际游戏版本。在游戏启动器中导入并启用对应版本的 SpireAdvisor MOD；已安装匹配版本的用户无需重复导入。
3. 在「模型」下载或导入想玩的角色模型。
4. 点击「启动服务」，等待「本机就绪」。
5. 在游戏内 MOD 设置关闭「自动启停本地服务」，将地址设为 `127.0.0.1:47800`。彻底退出游戏后重新打开。

**不要同时启动其他占用 47800 端口的推理服务。** 本应用不包含游戏本体或模型权重。

## 后台运行与排障

- 部分 vivo 设备切回全屏游戏后可能回收后台服务。可先点击「开启游戏小窗」，进入游戏并观察推理回包数是否增加。
- 如果推理断开，检查服务是否仍为「本机就绪」、MOD 版本是否匹配，以及手机后台管理设置。先通过控制台「复制诊断」保留信息，再重启服务。
- 游戏更新后，不要只根据版本号直接判断 MOD 和模型兼容；在明确适配前保留可用版本。

## 源码与文件校验

所有安卓版文件均位于 [android-v2.1.2 发布页的 Assets](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2)：

| 文件 | 用途 |
| --- | --- |
| [SpireBox-2.1.2-arm64.apk](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk) | 安卓安装包 |
| [SpireBox-2.1.2-Source.zip](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip) | 安卓独立版源码 |
| [SHA256SUMS.txt](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SHA256SUMS.txt) | APK 与源码包的校验值 |

请下载上表明确标注的安卓版源码 ZIP。GitHub 自动生成的 Source code ZIP/TAR 对应仓库原有历史代码，**不是**安卓独立版源码包。

## 来源与鸣谢

- [SpireAdvisor](https://github.com/YuuLuo/spire-advisor)
- [SpireNet](https://github.com/YuuLuo/spirenet/releases/tag/v2.2)

本项目为社区辅助工具，不包含游戏本体或模型权重。请合法获取游戏，并遵守上游项目和第三方许可。第三方许可可在应用「接入指南」中导出。

欢迎在 [Issues](https://github.com/lib935059-create/SpireBox/issues) 反馈问题，并提供 Android 版本、游戏及 MOD 版本和已脱敏的诊断信息；请勿提交账号凭据或个人数据。

---

<sub>[历史版本说明归档](docs/termux-legacy.md)</sub>
