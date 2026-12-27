# 切换到游戏后 AI 暂停

在 SpireBox 控制台点右上角 **后台设置**，检查顶部显示的品牌。点品牌栏可以手动选择，第一项可恢复自动识别。选择会保存在这台手机上，塔一和塔二共用。塔一只开游戏内轻量辅助时可以跳过。

## 界面预览

以下为 2.3.1 安装包内的页面在 Chromium 模拟手机尺寸下的渲染。示例分别使用小米与荣耀的品牌参数。系统设置页面由手机提供，实际名称和路径会随系统版本变化。

<img src="screens/xiaomi.png" width="312" alt="小米竖屏，后台省电策略、自启动与电池优化">
<img src="screens/honor.png" width="600" alt="荣耀横屏，启动管理和最近任务锁定">

## 先检查对应品牌的选项

在本机设置中选择 **SpireBox**，再调整下表中的选项。系统不允许直接跳转时，可以在手机设置中搜索表内关键词。

| 品牌 | 建议检查 | 参考 |
| --- | --- | --- |
| vivo / iQOO | 后台耗电管理，允许后台高耗电 | [vivo 客服](https://kefu.vivo.com.cn/robot/imgmsgData/2616a9cd7cd64a5083a264d16e5767da/index_1.html) |
| 小米 / Redmi / POCO | 应用信息中的省电策略，选择无限制 | [小米](https://www.mi.com/sg/support/faq/details/KA-538010/) |
| OPPO | 电池中的省电设置、应用耗电管理，允许后台活动 | [ColorOS](https://support.oppo.com/en/answer/?aid=2167255) |
| 一加 | 电池中的更多设置或省电设置，检查应用耗电管理 | [OxygenOS 说明书](https://service.oneplus.com/content/dam/support/user-manuals/common/OxygenOS_14.0_User_Manual.pdf#page=179) |
| 真我 | 应用耗电管理，允许后台活动 | [realme](https://www.realme.com/ph/support/kw/doc/2068409) |
| 华为 / 荣耀 | 应用启动管理，关闭 SpireBox 的自动管理，再允许后台活动 | [华为](https://consumer.huawei.com/cn/support/content/zh-cn00410039/) · [荣耀](https://www.honor.com/cn/support/content/zh-cn00428704/) |
| 三星 | 后台使用限制，将应用移出休眠和深度休眠名单 | [三星](https://developer.samsung.com/mobile/app-management.html) |
| 魅族 / 魅蓝 | 在手机管家或电量管理中找后台管理，允许后台运行 | [Flyme 操作示例](https://youdu.cn/android_power/meizu/index.html) |
| 其他 Android 手机 | 应用信息中的电池设置，允许后台运行或不限制 | [Android 设置](https://developer.android.com/reference/android/provider/Settings#ACTION_APPLICATION_DETAILS_SETTINGS) |

## 仍会暂停

1. **锁定任务。** 若最近任务中的 SpireBox 卡片提供锁定功能，可以打开它，避免一键清理时误关服务。
2. **按需允许自启动。** 部分手机可为 SpireBox 单独开启自启动。该设置不会替你开始对局，也不会让应用在强行停止后自动恢复。
3. **检查电池优化。** 点「电池优化名单」并找到 SpireBox，按需选择不优化。返回盒子时会刷新[系统电池优化状态](https://developer.android.com/reference/android/os/PowerManager#isIgnoringBatteryOptimizations(java.lang.String))。已豁免仅表示通过 Android 标准接口查询到了豁免，厂商管理项仍需自己检查。
4. **验证效果。** 启动盒子服务，进入单人战斗，关掉画中画后观察游戏内建议是否随局面更新。仍会中断可保留小窗。放宽限制可能增加耗电，结束游戏后请手动停止服务。

如需反馈，请附上品牌、系统版本、两座塔中的哪一座以及卡在哪一步。不要上传个人配对 JAR、账号或其他私人信息。
