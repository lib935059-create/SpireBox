# SpireBox 2.2.0 排查入口

本目录是版本码 208 的增量源码。具体故障现象和真机日志尚待补充，暂未确定根因。请先核对 [安装与构建说明](README220.md) 和 [测试记录](log220)。记录中的“游戏已断开”来自模拟断线。模拟测试无法验证真机触摸、画面渲染或系统回收行为。

## 按现象定位

- 塔一横条、触摸和标记可从 [游戏侧代码](dual/transport-work/src/communicationmod/loopback/) 的 PocketBar、Pocket 和 HintChannel 入手。先确认重新导出了 V6 通信 MOD。轻量建议仅支持铁甲战士，不会自动操作。
- 完整模型的自动操作可沿 SocketProcess → [本机通信](py/sts1_socket.py) → [控制逻辑](py/pilot.py) 排查。检查模式回显、局面变化及断线后的手动状态。
- 关闭画中画后如有异常，先对比 [Android 服务与窗口](dual/live-apk/src/) 的生命周期、进程退出记录和动作计数。分别记录窗口关闭、连接断开及进程退出的时间。
- 塔二可对照 [控制台](dual/live-apk/assets/app.html) 和 [推理服务](dual/live-apk/assets/sb_engine.py)。

反馈请附塔一或塔二、运行模式、复现步骤、预期与实际表现及脱敏日志。不要提交配对令牌、私人 JAR 或签名材料。

构建需要另备 2.1.3 Pilot 基础 APK 和本地证书。Android 壳沿用基础包，单独编辑 Java 源文件后需另行编译并替换对应代码才会生效。
