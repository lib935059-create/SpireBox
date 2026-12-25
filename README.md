<div align="center">

# ⚔️ SpireBox

**《杀戮尖塔2》安卓 AI 爬塔工具箱**

![Android](https://img.shields.io/badge/Android-v2.1.2-blue)
![Termux](https://img.shields.io/badge/Termux-v1.3.7--beta-orange)
![Platform](https://img.shields.io/badge/platform-Android%20ARM64-green)
![Runtime](https://img.shields.io/badge/runtime-APK%20%7C%20Termux-orange)

一键部署 · 自动唤醒 · 空闲释放模型 · 本地推理

</div>

## 选择安装方式

SpireBox 有两种安装方式，共用本项目的发布入口。仓库首页的 `Shell` 语言标签来自 Termux 版代码，不代表安卓 APK 不存在。

| 版本 | 适用设备 | 安装入口 | 源码 |
|---|---|---|---|
| 安卓独立版 v2.1.2（测试版，推荐优先尝试） | Android 9+ / ARM64，无需 Termux | [APK 直接下载](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk) | [独立版源码 ZIP](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip) |
| Termux 工具箱 v1.3.7-beta | Android ARM64 / Termux | [安装脚本](https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh) | [main 分支](https://github.com/lib935059-create/SpireBox/tree/main) |

**两种方式选一种使用。** 不要同时启动两套推理服务。

## 项目文件在哪里？

- [Releases → android-v2.1.2](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2)：安卓 APK、独立版源码 ZIP、SHA-256 校验文件均在该发布的 Assets 中。安卓独立版源码应下载 `SpireBox-2.1.2-Source.zip`，不是 GitHub 自动生成的 Source code (zip/tar.gz)；自动生成的压缩包对应 Termux 仓库代码。
- [Code → main](https://github.com/lib935059-create/SpireBox/tree/main)：Termux 工具箱源码、兼容清单和使用文档。
- [SpireBox-Docs](https://github.com/lib935059-create/SpireBox-Docs)：独立说明仓库，只提供使用教程，不是 APK 源码仓库。

## 安卓独立版下载（v2.1.2 · 首选）

**[⬇ 下载 SpireBox-2.1.2-arm64.apk（92.1 MB）](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk)** ｜ [版本发布页 / Assets](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.1.2)

适用于 Android 9+、ARM64 手机，无需 Termux、Root 或付费 API。当前为独立测试版。

1. 安装 APK，打开「接入指南」并选择对应游戏版本（v0.115.0 对应 SpireAdvisor v1.9.0；v0.114.0 对应 v1.7.4）。
2. 下载或导入角色模型，启动服务，等待「本机就绪」。
3. 游戏 MOD 设置关闭「自动启停本地服务」，连接 `127.0.0.1:47800`，彻底退出游戏再重开。部分机型需要先开启游戏小窗。

**[安卓独立版源码 ZIP](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-Source.zip)** ｜ [SHA-256 校验文件](https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SHA256SUMS.txt) ｜ [纯说明版 SpireBox-Docs](https://github.com/lib935059-create/SpireBox-Docs)

## 旧版 Termux 工具箱（v1.3.7-beta）

[下载旧版 spire-box.sh](https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh) ｜ [查看源码](https://github.com/lib935059-create/SpireBox/blob/main/spire-box.sh)。下面的详细教程为 Termux 版说明；独立 APK 与 Termux 推理服务不可同时启动。

独立 Termux 数字菜单，非 SpireAdvisor 官方安卓版本。免费分享，无需 Root、电脑常驻或付费 API。

## 适用环境
- Android ARM64，官方 Termux（非 proot/容器）。
- 《杀戮尖塔2》v0.114.0、SpireAdvisor v1.7.4、SpireNet v2.2。
- 请自行合法获取游戏文件，并按 Sts2MobileLauncher 官方说明安装游戏。
- 建议至少预留 2 GiB 空间，首次下载全六角色权重约 500 MiB；需能访问 GitHub。
- v1.3 新功能待 Android 真机回归；已有按需推理架构曾在作者手机上运行成功。

## 快速开始

### 1. 下载安卓移植启动器

- **[Sts2MobileLauncher 安卓移植启动器下载（GitHub Releases）](https://github.com/ModinMobileSTS/Sts2MobileLauncher/releases)**
- 根据启动器发布说明选择适用版本并下载安装 APK，导入自己合法拥有的游戏文件。
- 本工具箱当前初始兼容游戏版本为 `v0.114.0`，请确认游戏能够正常运行并支持加载 MOD。已有启动器的用户无需重复安装。

### 2. 下载并安装 Termux

- **[Termux 官方 GitHub 下载（Releases）](https://github.com/termux/termux-app/releases/latest)**
- 在发布页面的 Assets 中选择适合手机架构的 APK（ARM64 对应 `arm64-v8a`，如有 universal 通用版也可选择）。
- 已安装 Termux 的用户可直接复用，无需卸载重装，避免丢失酒馆等已有数据。

### 3. 下载并启动 SpireBox

打开 Termux。首次安装建议先备份已有项目数据，更新基础软件包（请阅读升级清单并确认）：

```bash
apt update && apt full-upgrade
apt install curl
curl --version
```

如果进度停在某个百分比，检查终端是否提示配置文件 `Y/I/N/O/D/Z`。这是等待确认，并非卡死：全新环境未修改配置时可输入 Y 回车；已有自定义配置请先查看差异，必要时保留旧配置。若 curl 报 OpenSSL 符号缺失，参见 [公测问题 #1](https://github.com/lib935059-create/SpireBox/issues/1)。确认 curl 正常后执行：

```bash
curl -fL https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh -o "$HOME/spire-box.sh" && bash "$HOME/spire-box.sh"
```

也可以在 [这里查看或下载脚本](https://github.com/lib935059-create/SpireBox/blob/main/spire-box.sh)，审阅代码后执行。若从浏览器下载到 Download，请先运行 `termux-setup-storage` 并授权，再执行 `bash ~/storage/downloads/spire-box.sh`。

### 4. 安装运行环境和模型

1. 选择 `1` 安装基础运行环境（Python、PyTorch、服务端及依赖），不下载模型和 MOD。已有可用环境优先复用；软件包升级可能影响酒馆等项目，请提前备份。
2. 选择一种模型安装方式：
   - `2` 在线下载全部六角色。
   - `3` 在线自选角色，输入编号，例如 `1 3`（空格或逗号分隔），A 全选，0 返回。
   - `4` 网盘离线模型包导入（网速慢时选），可直接打开手机文件选择器，见下方下载专区。
3. 选择 `9` 查看角色安装状态，`10` 校验完整性。仅使用已安装对应模型的角色，第三方 MOD 角色不在支持范围内。

在线下载支持临时文件续传、网络失败重试及 SHA-256 校验；已验证模型会跳过。续传取决于服务器支持，校验失败需重新下载该文件。已安装的其他模型不会被删除。

### 5. 下载并导入 SpireAdvisor MOD

工具箱选项 `11` 单独下载 MOD；已经下载成功且版本匹配的用户不必重复下载。也可以通过以下链接手动获取：

- **[SpireAdvisor v1.7.4 官方发布页面](https://github.com/YuuLuo/spire-advisor/releases/tag/v1.7.4)**
- **[直接下载适配游戏 v0.114.0 的 MOD ZIP](https://github.com/YuuLuo/spire-advisor/releases/download/v1.7.4/SpireAdvisor-v1.7.4-STS2-v0.114.0.zip)**

注意：请选择上述 MOD ZIP，不要下载 Source code 源码压缩包，也无需手动解压。若工具箱提示文件暂存于内部目录，请执行 `termux-setup-storage` 并授权文件访问，然后选择 `11` 重新下载到 Download，或用浏览器通过上面的链接下载。

**安卓启动器安装步骤：**

1. 完全退出游戏，打开 Sts2MobileLauncher。
2. 点击底部「模组」，打开右上角「允许加载 MOD」总开关。
3. 点击「导入 MOD」，在系统文件选择器中进入 Download 文件夹。
4. 选择 `SpireAdvisor-v1.7.4-STS2-v0.114.0.zip`，完成导入。
5. 在模组列表中搜索 `SpireAdvisor`，确认名称、版本 v1.7.4 和作者 YuuLuo，并打开该 MOD 的开关。部分启动器会将其归入「前置库」分类。如果处于批量选择模式，先退出选择模式再操作开关。
6. 如果安装了其他 AI 自动操作类 MOD（例如 AI Decision Tutor），建议先禁用，以免冲突。

### 6. 启动 AI 并进入游戏

1. 回到 Termux 的 SpireBox 菜单，输入 `5` 启动后台自动待机。
2. 打开游戏，使用**键鼠模式（PC 交互模式）**，避免触屏模式下自动选牌后无法点击 ✓ 确认按钮。
3. 进入游戏后查看右上角的 SpireAdvisor 面板，通过设置按钮开启自动爬塔。

如果仍提示系统不支持或无法连接，请检查后台 AI 服务是否运行；必要时检查 MOD 配置：`server_host=127.0.0.1`、`server_port=47800`、`auto_manage_server=false`。配置文件位置视启动器版本而定，不要直接覆盖整个配置文件。

以上 MOD 链接对应初始兼容组合。将来若通过选项 16 更新到其他组合，请导入该次更新下载的对应 MOD，而不是继续使用这里的旧版本。

## 离线模型下载专区

GitHub 下载慢时，可通过浏览器或网盘下载当前兼容组合的原始模型，然后本地导入。

| 资源 | 下载入口 |
|---|---|
| SpireNet v2.2 官方六角色原始权重 | [官方 Releases](https://github.com/YuuLuo/spirenet/releases/tag/v2.2) |
| 杀戮尖塔角色离线模型（社区夸克网盘分享） | [夸克网盘下载](https://pan.quark.cn/s/79f7b13a3bdf) |

夸克分享口令：`/~90b83cqB24~:/`。可复制口令至夸克 APP 打开，或点击上方链接。实际文件列表以网盘页面为准；模型版本和完整性以工具箱 SHA-256 校验为准。

上游作者：YuuLuo。SpireNet v2.2 仓库附有 [MIT License](https://github.com/YuuLuo/spirenet/blob/v2.2/LICENSE)；转存时请保留原始版权和许可声明，并遵守模型权重如有的单独许可。

### 六个独立角色模型对照表

网盘内的「6个角色分开模型」文件夹可按下表选择对应的角色，不必下载全部模型。

| 角色（工具箱名称） | 原始文件名 | 网盘显示大小（约） |
|---|---|---:|
| 铁甲战士（IRONCLAD） | `IRONCLAD-s49r4-h18-v97070-ema.pt` | 78 M |
| 静默猎手（SILENT） | `SILENT-s59r4-h18-v244774-ema.pt` | 77.9 M |
| 储君（REGENT） | `REGENT-s58r4-h15-v64618-ema.pt` | 77.7 M |
| 亡灵契约师（NECROBINDER） | `NECROBINDER-s50r4-h12-v107696-ema.pt` | 77.9 M |
| 故障机器人（DEFECT） | `DEFECT-s48d12-h15-v104813-ema.pt` | 106.4 M |
| 愚者（FOOL） | `FOOL-s44fr4-h15-v255133-ema.pt` | 78 M |

只玩一个角色时，下载对应的一个 `.pt` 文件即可。夸克可能将 `.pt` 显示为 ZIP 图标，但请不要解压、改名或修改文件扩展名；下载到手机本地后，在 SpireBox 选择 4 导入，无需移动到 Download。以上大小为网盘截图显示值，实际完整性以 SHA-256 校验为准。

### 离线导入方法

先选择 1 完成基础环境安装，选择 6 停止 AI，再进入主菜单 **4 → 网盘离线模型包导入**，可任选以下方式：

1. **打开手机文件选择器（推荐）**：选择子菜单 1，工具箱自动尝试打开手机浏览器中的本机导入页面。可点击「选择手机文件」选择一个或多个 PT / ZIP，也可点击「选择整个文件夹」调用安卓系统目录选择器，确认「使用此文件夹」后自动筛选目录及子目录中的 PT / ZIP。确认页面显示候选文件数量，再点击「开始导入所选文件」。部分安卓内置浏览器不支持目录选择；若无法选中，请将本机导入地址复制到最新版 Chrome（Android 132 或更新版本）中打开，或使用文件多选、子菜单 2 自动搜索。完成后点击「完成 / 返回工具箱」，切回 Termux。若浏览器没有自动打开，可复制终端打印的本机地址；页面仅在本次会话中可用。无需额外安装 Termux:API 或手动输入文件路径。
2. **自动搜索常见下载目录**：选择子菜单 2。首次使用请执行 `termux-setup-storage` 并授权。搜索 Download、夸克、百度网盘等可访问的公共下载目录及其子目录；按编号选择，可多选或输入 A 全选。受 Android 存储权限和搜索范围限制，未必能访问所有应用目录。
3. **手动输入本地路径**：选择子菜单 3，可指定本地文件或目录。自动搜索不到时也可使用 P 指定路径，或 U 打开文件选择器。

网盘必须先下载文件到手机，单纯保存到网盘不等于下载。浏览器导入仅连接本机 127.0.0.1 的临时端口（随机会话地址），不上传互联网；文件分批传输，不需要将整个模型读入内存，需预留临时文件空间。导入完成后自动删除临时文件；点击完成或在 Termux 按 Ctrl+C 可关闭页面，空闲约 10 分钟也会关闭。支持单个或多个 PT / ZIP（单次选择的每个文件上限 2 GiB），不支持 RAR、7z。仅安装与当前兼容清单 SHA-256 匹配的模型，不执行压缩包内代码；不会修改已合格的权重，也不会删除网盘源文件。基础环境安装仍需网络。

## 日常使用
输入 `spire-box` 打开独立菜单。选择 5 启动后台，再打开游戏；6 停止。已有酒馆自启菜单先返回终端。默认不修改原有自启，可通过 14 自愿启用。

| 数字 | 功能 |
|---|---|
| 1 | 一键安装基础运行环境 |
| 2 | 在线安装全部六角色 |
| 3 | 在线安装自选角色 |
| 4 | 网盘离线模型包导入（网速慢时选） |
| 5 | 一键启动后台按需推理 |
| 6 | 一键停止 |
| 7 | 运行状态与日志 |
| 8 | 查看 AI 内存占用 |
| 9 | 角色安装状态 |
| 10 | 模型完整性校验（不下载） |
| 11 | 单独下载 MOD |
| 12 | 环境诊断 |
| 13 | 安装使用教程 |
| 14 | 自启动设置 |
| 15 | 检查上游更新 |
| 16 | 成套兼容更新 |
| 17 | 更新 SpireBox |
| 18 | 历史版本回退 |
| 19 | 自动检查更新设置 |
| 20 | 卸载与清理管理 |
| 0 | 退出菜单，保留后台服务 |

待机代理监听 127.0.0.1:47800，收到实际 TCP 数据后启动内部推理服务（47801），等待内部服务启动的超时上限为 45 秒。升级后退出并重新打开工具箱，再选择 5 启动；第 7 项日志的待机行应显示「启动超时 45 秒」。旧版工具箱生成的待机脚本会自动同步，原脚本保留于 `~/.spire-toolbox/relay.previous.py`；不覆盖无法识别的个人脚本。空闲 60 秒结束推理子进程；游戏连接恢复时重新加载。并不保证零耗电，Android 仍可能清理后台，重启手机后需再次启动。此工具箱与之前酒馆扩展共享同一 AI 服务，不要同时启动旧版 `spire-ai`。不自动申请唤醒锁。

## 卸载与清理管理（选项 20）

先选择 6 停止 AI 并退出游戏，再打开 20：

- 1：删除指定角色权重（可多选）。
- 2：删除当前兼容组合的全部六角色权重。
- 3：清理未完成的模型下载 `.pt.part`（之后需重新下载）。
- 4：清理已识别的旧模型备份，包括 `~/spire-old-日期-时间/spire-advisor/models/`、`~/spire-models-backup*` 中符合命名规则的备份、成套更新备份中的模型及当前坏文件备份。保留目录、源码和其他文件；清理后相应回退可能需要重新下载模型。
- 5：卸载当前 SpireBox 和已识别的 SpireAdvisor 服务端及模型；关闭自身 Bash 自启。保留历史备份、Download 离线包、游戏 MOD、酒馆文件及共享 Python/PyTorch 依赖。依赖同一 AI 服务的旧工具箱扩展将无法启动该服务；双工具箱切换器菜单仍保留。
- 0：返回。

删除前显示文件及大小，先输入 y，再输入大写 DELETE（卸载时输入 UNINSTALL）。AI 正在运行时拒绝删除；模型清理不跟随符号链接；服务端 Git 来源无法识别时拒绝递归卸载。文件大小合计仅供参考。新功能待 Android 真机回归。

## 可选自启动（选项 14）
- 1：新建 Termux 终端会话时自动进入菜单。
- 2：新建终端会话时自动开启 AI 待机，不显示 SpireBox 菜单（已有酒馆菜单推荐此项）。
- 3：同时开启以上两项。已有酒馆自启时，两套菜单会依次出现。
- 4：关闭 SpireBox 自启，不停止当前 AI 服务。

默认关闭；开启后仅给 Bash 配置添加独立标记块，原配置自动备份到 `~/.spire-toolbox/autostart-backups/`。重复设置不重复添加，同一终端只执行一次。已有 AI 服务通过原管理器检测，不会重复启动。需要重新创建终端会话才能触发，切回已有终端不会再次执行。不是 Android 手机开机自启，也不能保证系统不清理后台。此功能已完成模拟 Bash 测试，未完成安卓真机验证。

## 排障
- 端口占用：先关闭旧版 AI，若旧版是在终端前台运行，按 Ctrl+C。工具箱不自动杀掉未知进程。
- Python 依赖或 XML 符号错误：先备份重要数据，选择 1，按提示同步软件包。
- AI 不会点选牌确认：切换键鼠模式。
- 模型下载失败：重新选 2 或 3，尝试续传；每个模型经官方 SHA-256 验证再进入正式文件名。旧坏文件会备份而不是删除。
- 无法后台运行：在系统设置中检查 Termux 后台权限和电池优化。
- 停止后端口仍被占用：选择 7 查看日志，不要盲目杀进程。
- 不要卸载原有 Termux，否则可能丢失酒馆及其他数据。


### AI 一直思考、切回游戏后停止运行怎么办？

**网友真机实测：将 Termux 挂在游戏上方，以悬浮小窗运行后，AI 恢复正常。** 部分 Android 系统会限制后台应用运行；如果 AI 在 Termux 前台正常、切回游戏后却停止，可以按以下方法排查：

1. 在手机系统设置中允许 Termux 后台运行，将电池管理设为「无限制」或「不优化」（具体名称因手机品牌而异），并在最近任务中锁定 Termux。
2. 打开 SpireBox，选择 **5** 启动 AI；游戏内 SpireAdvisor 的「自动启停本地服务」应关闭，由 SpireBox 管理推理服务。
3. 如果仍然出现一直思考或停止运行，将 Termux 切换为系统悬浮小窗，保留在游戏画面上方，不要关闭小窗。如果手机不支持小窗，可尝试分屏。
4. 若仍不正常，选择 **7** 查看运行状态与日志。确认 47800 是否监听；空闲待机时 47801 未监听属于正常现象。如果显示推理进程收到 SIGTERM 或待机服务已停止，请检查是否手动停止了服务或受到系统后台限制。

可选：在 Termux 命令行执行 `termux-wake-lock` 防止 CPU 休眠，不使用时执行 `termux-wake-unlock`。唤醒锁不能保证进程不被系统清理，且可能增加耗电。

悬浮小窗方案已有网友实测成功，但不能保证适用于所有设备，也不能仅凭 SIGTERM 判断是系统杀后台。模型已通过第 10 项校验时，无需因这一现象重新下载模型或重装环境。


## 来源与鸣谢
- SpireAdvisor：https://github.com/YuuLuo/spire-advisor
- SpireNet：https://github.com/YuuLuo/spirenet/releases/tag/v2.2
- Sts2MobileLauncher：https://github.com/ModinMobileSTS/Sts2MobileLauncher
- Termux：https://github.com/termux/termux-app

工具箱为社区辅助脚本，不包含游戏本体、MOD 二进制或模型权重；运行时从上述官方项目下载。请保留原项目署名并遵守各自的许可条款。

## 公测说明

当前为 v1.3.7-beta；初始兼容组合保持不变。欢迎通过 [Issues](https://github.com/lib935059-create/SpireBox/issues) 反馈问题；请提供游戏版本、Android 版本、CPU 架构以及已脱敏的日志。不要提交账号凭据、个人聊天数据或完整设备标识。暂未选定本工具箱的开源许可证；第三方项目各自的许可仍然适用。


## 版本管理（v1.3）

- 选择 **15** 查询 YuuLuo 两个项目的最新正式 Release，并查看本仓库的兼容清单。网络失败或限流会提示，不影响本地 AI。
- 选择 **19 → 1** 开启进入工具箱时的自动检查，默认关闭；只检查和提示，不进行无人值守的下载或安装。
- 选择 **16** 前完全退出游戏，并选择 6 停止 AI。输入实际游戏版本，只会安装本仓库 [compatibility.json](compatibility.json) 中登记的组合。当前清单保留 v0.114.0 / v1.7.4 / v2.2，并新增 v0.115.0 / v1.9.0 / v2.2 兼容组合（已完成作者手机的升级与运行验收）。新上游版本需要维护者核对并更新清单后才能使用。不同版本协议、模型及词表不能仅凭版本号判断兼容性。
- 新组合在独立临时目录下载，已安装/选定角色的权重 SHA-256 校验、MOD ZIP CRC 检查和服务端 --help 启动参数检查通过后才切换。旧目录保留；实际游戏推理仍需真机验证。若新组合无法运行，选择 18 回退并重新导入对应旧 MOD。
- 选择 **17** 从仓库下载工具箱，检查 Shell 和内嵌 Python 语法，确认后替换已安装命令并保留备份。退出菜单后输入 `spire-box` 使用新版。v1.2 用户从旧菜单选择 14 更新，退出再输入 spire-box；v1.1 用户执行首页安装命令。已有环境及模型不需要重新部署。
- 选择 **18** 可以回退已有的工具箱或成套推理环境备份。游戏内 MOD 仍需手动导入或切回旧版。备份位于 `~/.spire-toolbox/update-backups/`，会占用额外存储空间。

新版成套更新已完成单台 Android 设备验收；其他设备及未覆盖的新功能仍需回归；首次升级请备份重要数据，不要同时运行其他 SpireBox 管理会话。当前没有自动修改游戏 APK 或自动导入 MOD 的功能。上游新版本未登记前不会自动覆盖现有环境。

## 酒馆玩家也不用担心！🎣

如果你已经在 Termux 中使用「钓鱼佬的工具箱」管理 SillyTavern（酒馆），不用卸载 Termux，也不用删除酒馆、聊天记录、角色卡或重新安装环境。

我们额外提供了一个可选的 **双工具箱切换器**，让两个工具箱保持独立，打开新的 Termux 会话时先显示一个总菜单：

```text
══════════════════════════════════
      ✦  个人工具箱 · v1.0
══════════════════════════════════
1. 🎣 钓鱼佬的工具箱（酒馆）
2. ⚔  SpireBox（AI 爬塔）
3. 启动 AI 后台自动待机
0. 返回 Termux 命令行
══════════════════════════════════
```

### 安装双工具箱切换器（可选）

适用于已经安装 `~/angler_toolbox.sh` 和 `spire-box` 的 Termux Bash 用户。普通 SpireBox 用户无需安装此扩展。

先退出当前工具箱，回到 Termux 命令行，执行：

```bash
curl -fL https://raw.githubusercontent.com/lib935059-create/SpireBox/main/extras/install_toolbox_switch.py -o "$HOME/install_toolbox_switch.py" && python "$HOME/install_toolbox_switch.py"
```

也可先 [查看切换器源码](extras/install_toolbox_switch.py)，审阅后再安装。

安装器会备份涉及的启动配置，移除两个工具箱原有的独立 Bash 自启标记，设置总菜单自启，避免打开终端时连续弹出多个菜单。不修改两个工具箱的主程序，不停止已有服务，也不会删除酒馆或 AI 模型数据。

安装后输入 `toolbox-switch` 即可立即体验；下次新建 Termux Bash 会话时自动显示总菜单（不是手机开机自启）。输入 1 管理酒馆，输入 2 管理 SpireBox，输入 3 直接启动 AI 待机。退出子菜单可返回总菜单。

如需关闭总菜单自启：

```bash
python "$HOME/install_toolbox_switch.py" --disable
```

关闭后仍可手动输入 `toolbox-switch`，两个工具箱原有的独立自启保持关闭；需要时可在各自工具箱重新设置。配置备份位于 `~/.personal-toolbox/backups/`。建议不要同时开启总菜单自启和子工具箱自己的菜单自启。

本扩展是可选的社区辅助工具，不属于钓鱼佬工具箱官方功能。其他酒馆管理脚本的路径和启动方式可能不同，暂不保证兼容。

### v0.115.0 适配（v1.3.7-beta）

上游 [SpireAdvisor v1.9.0](https://github.com/YuuLuo/spire-advisor/releases/tag/v1.9.0) 保持 SpireNet v2.2 权重组合。初始安装仍使用旧组合；升级时先退出游戏并停止 AI，先选 17 更新工具箱，再选 16 输入实际游戏版本。已通过 SHA-256 的现有权重会复制到新目录，不重复下载。新版 MOD 下载增加 SHA-256 校验，旧组合维持 ZIP CRC 检查。服务端必须保留 Relay 使用的全部启动参数。游戏内关闭自动启停本地服务，地址保持 127.0.0.1:47800；新版自动托管探测的短超时不适合按需冷启动。旧 MOD 先禁用，再手动导入新版。

2026-12-13 验收记录：维护者确认候选版 Shell / 内嵌 Python 语法检查通过，官方发布包哈希与清单一致，手机成套升级成功，更新后的安卓移植版可运行 AI，空闲释放及再次唤醒无异常。上述为单台设备的用户实测反馈；商店等细分场景、选项 18 回退和其他设备尚未独立复验。此次开放 beta 在线更新，保留旧组合，不宣称全设备兼容。
