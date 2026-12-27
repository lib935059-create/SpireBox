## Android 正式版 · ARM64

**[下载 SpireBox-2.3.0-arm64.apk](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.0/SpireBox-2.3.0-arm64.apk)**（90.6 MiB）　·　[SHA-256 校验文件](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.0/SHA256SUMS.txt)

适用于 Android 9 及以上的 64 位 ARM 设备。安装包比 2.2.8 缩小 62.9%。塔一保留合体面板、拖动、战斗与选牌高亮、路线推荐及一键托管。

### 首次安装

1. 选择「塔一」，进入「塔一模型」。只用轻量规则提示可跳过模型下载。铁甲战士 AI 推荐和托管需要出牌模型（48.8 MiB）。想看击心率曲线，再下载两份估值模型（合计 97.5 MiB）。一次下载全部约 146.3 MiB。
2. 在「配对与 MOD 管理」导出 SelfStsBridge.jar 和配对通信 MOD，导入支持桌面 Java MOD 的紫水晶启动器并启用，完全退出游戏后再重开。请勿分享个人配对 JAR。原生商店版不适用。
3. 使用完整 AI 时，先启动盒子服务，再进入游戏。vivo / iQOO 用户如遇后台暂停，请在系统后台耗电管理中允许 SpireBox 后台高耗电。

下载时请让盒子留在前台。支持暂停后尝试续传，文件通过 SHA-256 校验后即可离线使用。GitHub 直连不稳定时，可用浏览器下载原版 [出牌](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/pi3c10/agent.npz)、[地图估值](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/w_p3c10/agent.npz)、[战斗估值](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/v_c10/agent.npz)，再点「从手机导入 NPZ」。文件同名也能按内容识别。

塔二沿用按角色下载或导入模型的方式，支持 0.115.0 / SpireAdvisor 1.9.0 和 0.114.0 / 1.7.4。两座塔均在手机本机推理。安装包体积不含可选模型和首次解压占用。

### 从旧版升级

- **2.2.8** 可直接覆盖安装。请保留应用数据，已经解压的模型与原有配对可以沿用。通信 MOD 显示 HUD 2.2.8 属于正常现象。更早的 HUD 请重新导出并替换。
- **GitHub 2.1.2** 与此版包名、签名不同，两款可并存，模型和配置不会自动迁移。切换前请停止旧服务。
- 击心率为模型估计，非 A20 终章条件下仅供参考。打包、签名、模型转换及样本回归已验证，安卓真机表现仍需反馈。

[查看源码与验证说明](https://github.com/lib935059-create/SpireBox/tree/android-v2.3.0/android/2.3.0)　·　[反馈问题](https://github.com/lib935059-create/SpireBox/issues)
