<div align="center">

<img src="docs/assets/spirebox-banner.svg" alt="SpireBox Android Local AI Toolkit" width="820">

# SpireBox · 尖塔盒子

《杀戮尖塔》和《杀戮尖塔 2》的安卓本地 AI 助手

**[直接下载 SpireBox 2.3.1 正式版 APK](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SpireBox-2.3.1-arm64.apk)**

Android 9 及以上 · ARM64 · 90.6 MiB

[版本说明](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.3.1) · [SHA-256 校验](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SHA256SUMS.txt) · [源码与构建](https://github.com/lib935059-create/SpireBox/tree/android-v2.3.1/android/2.3.1) · [反馈问题](https://github.com/lib935059-create/SpireBox/issues)

</div>

在游戏里看出牌建议、跟着高亮选牌和走路线，也可以让 AI 接管战斗。两座塔都在手机上推理，无需 Root、Termux、付费 API 或常驻电脑。

**首次安装**　请自备正版游戏和支持对应 MOD 的启动器。装好 APK 后，在控制台顶部选择游戏和版本。模型按需下载，下载完成后可离线使用。安装包大小不含模型和解压占用。

**从旧版升级**　2.3.0 和 2.2.8 用户直接覆盖安装即可，已有模型和配对会保留。请勿先卸载或清除应用数据。使用 2.1.2 的用户请先看[升级说明](#升级说明)。

[塔一接入](#塔一接入) · [塔二接入](#塔二接入) · [关掉小窗后 AI 暂停](#后台设置) · [常见问题](#常见问题)

## 塔一接入

需要紫水晶等支持桌面 Java MOD 的启动器。安卓商店原生版无法加载这套 MOD。当前完整 AI 适配 **铁甲战士**。

1. **导出两个 MOD**　选择「塔一」，打开「配对与 MOD 管理」，分别导出 `SelfStsBridge.jar` 和「配对通信 MOD」。
2. **在启动器里启用**　完全退出游戏，在启动器中导入并勾选这两个 JAR，停用其他版本的 CommunicationMod。配对通信 MOD 只供本机使用，请勿分享。
3. **按需下载模型**　在「模型」页按下表选择。只用规则提示时，直接进入游戏，展开顶部「轻量模式」并点「开启」即可，无需启动盒子服务。
4. **使用完整 AI**　在控制台点「启动出牌模型 · pi3c10」，再启动游戏，开始或继续铁甲战士对局。同步后即可在游戏内面板操作。

| 想用的功能 | 需要下载 |
| --- | --- |
| 轻量规则提示，无自动操作 | 无需模型 |
| AI 建议、高亮、自动战斗或全程托管 | 出牌模型 48.8 MiB |
| 在面板查看击心率曲线 | 另加地图和战斗估值模型，共 97.5 MiB |

### 游戏内面板

- **只看建议**　切回手动操作，在「高亮」一行勾选想看的「战斗」「选牌」「路线」。高亮已集成在配对通信 MOD 中。
- **只让 AI 打牌**　在高亮下方的自动操作栏只勾选「战斗」，选牌和走路线留给自己。
- **全程托管**　点「全自动」，随时可点「全手动」接管。
- **移动和展开**　拖动任意一行可移动整组面板。点「牌组」或「击心率」展开详情，设置里可切换合体或分体显示。

击心率是模型对当前局面的估计。在进阶 20 终章以外的条件下，数值仅供参考。

[查看配对步骤、三个模型的下载直链和离线导入方法](https://github.com/lib935059-create/SpireBox/blob/android-v2.3.1/android/2.3.1/RELEASE.md)

## 塔二接入

先在盒子里选对游戏版本，再按对应关系安装 MOD 和角色模型。

| 游戏版本 | SpireAdvisor | 模型 |
| --- | --- | --- |
| 0.115.0 | 1.9.0 | SpireNet 2.2 |
| 0.114.0 | 1.7.4 | SpireNet 2.2 |

1. 在「模型」页下载要玩的角色模型，或从手机导入 PT / ZIP 文件。
2. 在「接入指南」导出对应版本的 SpireAdvisor ZIP。完全退出游戏，在启动器的「模组」里停用旧版，再导入 ZIP 并启用。已装匹配版本可跳过。
3. 打开游戏，在 SpireAdvisor 中关闭「自动启停本地服务」，把地址设为 `127.0.0.1:47800`。需要自动操作时开启「自动爬塔」。修改后完全退出游戏。
4. 回到盒子，在控制台点「启动服务」。等到「本机就绪」后再打开游戏，进入单人战斗查看建议。

## 后台设置

**关掉画中画或切回游戏后，AI 建议不再更新？** 在任一座塔的控制台点右上角「后台设置」。2.3.1 会按手机品牌显示操作步骤。识别有误时，点品牌栏手动选择，盒子会记住你的选择。

| 手机品牌 | 需要为 SpireBox 调整的选项 |
| --- | --- |
| vivo / iQOO | 打开「允许后台高耗电」 |
| 小米 / Redmi / POCO | 将省电策略设为「无限制」 |
| OPPO / 一加 / 真我 | 在应用耗电管理里允许后台活动 |
| 华为 / 荣耀 | 关闭应用启动自动管理，允许后台活动 |
| 三星 | 移出休眠和深度休眠应用名单 |
| 魅族 / 魅蓝及其他品牌 | 在电量或应用管理里允许后台运行 |

盒子能查询 Android 的电池优化状态，品牌专属开关仍需手动确认。设置后进入单人战斗，关掉画中画，观察建议是否随局面更新。仍会暂停时可保留小窗。放宽后台限制可能增加耗电，结束游戏后记得停止服务。

[查看各品牌设置路径、界面预览和进一步排查步骤](https://github.com/lib935059-create/SpireBox/blob/android-v2.3.1/android/2.3.1/BACKGROUND.md)

## 常见问题

**塔一只看到文字提示，没有高亮？**

轻量模式只提供规则提示。请先启动出牌模型，进入铁甲战士对局并等待同步。展开游戏内面板，检查「高亮」一行的对应选项是否已勾选。

**塔一模型下载中断？**

下载时让盒子留在前台，暂停后可尝试续传。也可以用浏览器[下载模型](https://github.com/lib935059-create/SpireBox/blob/android-v2.3.1/android/2.3.1/RELEASE.md)，再点「从手机导入 NPZ」。多个文件都叫 `agent.npz` 也能按内容识别。

**塔二显示本机就绪，游戏里没有建议？**

先进入单人战斗测试，主菜单可能没有请求。确认游戏、MOD 和角色模型版本匹配，检查服务地址和「自动启停本地服务」开关。若端口被占用，先停止旧版盒子的服务。

**还没解决？** 请到 [Issues](https://github.com/lib935059-create/SpireBox/issues) 提交手机型号、系统版本、游戏和 MOD 版本、复现步骤，以及控制台「复制诊断」中与问题相关的内容。请先移除个人信息，勿上传配对 JAR、令牌或账号凭据。

## 升级说明

- **2.3.0 / 2.2.8**　覆盖安装后可沿用已有模型和配对。塔一通信 MOD 显示「HUD 2.2.8」属于正常现象。
- **早于 HUD 2.2.8 的塔一通信 MOD**　请从新版盒子重新导出配对通信 MOD，替换旧文件后完全重启游戏。
- **GitHub 2.1.2**　包名和签名与新版不同，两版可并存。切换前先停止旧版服务。模型和配置不会自动迁移。

<details>
<summary>旧版下载、教程和源码归档</summary>

- 2.1.2 塔二独立版 · [发布说明](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2) · [APK](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk) · [安装教程](docs/android-guide.md)
- 2.1.2 构建资料 · [独立版源码 ZIP](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip) · [校验文件](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SHA256SUMS.txt)
- [Termux 历史教程](docs/termux-legacy.md) · [全部发布版本](https://github.com/lib935059-create/SpireBox/releases)

</details>

## 鸣谢

感谢 [Apotheosis](https://github.com/StS-Apotheosis/Apotheosis)、[SpireAdvisor](https://github.com/YuuLuo/spire-advisor)、[SpireNet](https://github.com/YuuLuo/spirenet/releases/tag/v2.2)、ModTheSpire、BaseMod 和 CommunicationMod 的作者与贡献者。

SpireBox 是独立的社区项目，与 Mega Crit 无隶属关系。请遵守上游项目及第三方许可，相关许可可在盒子「接入指南」中导出。
