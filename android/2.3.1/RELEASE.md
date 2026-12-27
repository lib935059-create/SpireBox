## Android 正式版 · ARM64

**[下载 SpireBox-2.3.1-arm64.apk](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SpireBox-2.3.1-arm64.apk)**（90.6 MiB）　·　[SHA-256 校验文件](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.1/SHA256SUMS.txt)

适用于 Android 9 及以上的 ARM64 设备。2.3.0 用户直接覆盖安装即可，保留已有模型和配对 MOD。安装包仅增加 4 KiB，未增加 Android 权限。

### 新增多品牌后台设置

- 在塔一或塔二的控制台点右上角「后台设置」。盒子会根据品牌显示对应步骤，识别有误时可手动选择并记住偏好。
- 覆盖 vivo / iQOO、小米 / Redmi / POCO、OPPO、一加、真我、华为、荣耀、三星、魅族 / 魅蓝，其他手机显示通用 Android 指南。
- 提供耗电或启动管理、后台锁定和系统电池优化指引。直达入口不可用时，按页面中的提示在应用信息或系统设置中查找。
- 从系统设置返回后，刷新 Android 电池优化状态。厂商专有开关请手动确认。只用塔一轻量辅助时可以跳过。

此前看到通用说明、现在能匹配到新品牌的用户，升级后会在空闲时看到一次引导。放宽后台限制可能增加耗电。设备内存不足等原因仍可能中断推理，可保留游戏小窗。

**[查看横竖屏预览与各品牌步骤](https://github.com/lib935059-create/SpireBox/blob/android-v2.3.1/android/2.3.1/BACKGROUND.md)** · 已完成签名、包内容及自动化模拟测试。各品牌的设置跳转尚未在实体机上逐一验证。

### 首次安装

1. 选择「塔一」，进入「塔一模型」。只用轻量规则提示可跳过模型下载。铁甲战士 AI 推荐和托管需要出牌模型（48.8 MiB）。想看击心率曲线，再下载两份估值模型（合计 97.5 MiB）。一次下载全部约 146.3 MiB。
2. 在「配对与 MOD 管理」导出 SelfStsBridge.jar 和配对通信 MOD，导入支持桌面 Java MOD 的紫水晶启动器并启用，完全退出游戏后再重开。请勿分享个人配对 JAR。原生商店版不适用。
3. 使用完整 AI 时，先启动盒子服务，再进入游戏。切换到游戏后 AI 暂停时，请查看控制台的「后台设置」。

下载时请让盒子留在前台。支持暂停后尝试续传，文件通过 SHA-256 校验后即可离线使用。GitHub 直连不稳定时，可用浏览器下载原版 [出牌](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/pi3c10/agent.npz)、[地图估值](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/w_p3c10/agent.npz)、[战斗估值](https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/v_c10/agent.npz)，再点「从手机导入 NPZ」。文件同名也能按内容识别。

塔二沿用按角色下载或导入模型的方式，支持 0.115.0 / SpireAdvisor 1.9.0 和 0.114.0 / 1.7.4。两座塔均在手机本机推理。安装包体积不含可选模型和首次解压占用。

### 从旧版升级

- **2.3.0 和 2.2.8** 可直接覆盖安装。请保留应用数据，已经解压的模型与原有配对可以沿用。通信 MOD 显示 HUD 2.2.8 属于正常现象。更早的 HUD 请重新导出并替换。
- **GitHub 2.1.2** 与此版包名、签名不同，两款可并存，模型和配置不会自动迁移。切换前请停止旧服务。
- 击心率为模型估计，非 A20 终章条件下仅供参考。

[查看源码与验证说明](https://github.com/lib935059-create/SpireBox/tree/android-v2.3.1/android/2.3.1)　·　[反馈问题](https://github.com/lib935059-create/SpireBox/issues)
