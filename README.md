<div align="center">

# ⚔️ SpireBox

**《杀戮尖塔2》安卓 AI 爬塔工具箱**

![Version](https://img.shields.io/badge/version-v1.2.1--beta-blue)
![Platform](https://img.shields.io/badge/platform-Android%20ARM64-green)
![Runtime](https://img.shields.io/badge/runtime-Termux-orange)

一键部署 · 自动唤醒 · 空闲释放模型 · 本地推理

</div>

独立 Termux 数字菜单，非 SpireAdvisor 官方安卓版本。免费分享，无需 Root、电脑常驻或付费 API。

## 适用环境
- Android ARM64，官方 Termux（非 proot/容器）。
- 《杀戮尖塔2》v0.114.0、SpireAdvisor v1.7.4、SpireNet v2.2。
- 请自行合法获取游戏文件，并按 Sts2MobileLauncher 官方说明安装游戏。
- 建议至少预留 2 GiB 空间，首次下载全六角色权重约 500 MiB；需能访问 GitHub。
- 新工具箱尚未经过完整安卓全新安装实测；已有按需推理架构曾在作者手机上运行成功。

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

打开 Termux。如果提示没有 `curl` 命令，先执行 `pkg install curl`，然后复制以下命令：

```bash
curl -fL https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh -o "$HOME/spire-box.sh" && bash "$HOME/spire-box.sh"
```

也可以在 [这里查看或下载脚本](https://github.com/lib935059-create/SpireBox/blob/main/spire-box.sh)，审阅代码后执行。若从浏览器下载到 Download，请先运行 `termux-setup-storage` 并授权，再执行 `bash ~/storage/downloads/spire-box.sh`。

### 4. 一键安装 AI 环境

选择 `1` 一键安装，阅读提示并确认。已有可用环境会优先复用；需要时会升级 Termux 软件包，可能影响其他 Python/Node.js 项目，请提前备份。安装中断后可再次选择 1，完整且哈希匹配的模型会被跳过。已有源码不自动覆盖、已有不同版本权重不自动删除。

### 5. 下载并导入 SpireAdvisor MOD

工具箱选项 `1` 会自动下载 MOD；已经下载成功的用户不必重复下载。也可以通过以下链接手动获取：

- **[SpireAdvisor v1.7.4 官方发布页面](https://github.com/YuuLuo/spire-advisor/releases/tag/v1.7.4)**
- **[直接下载适配游戏 v0.114.0 的 MOD ZIP](https://github.com/YuuLuo/spire-advisor/releases/download/v1.7.4/SpireAdvisor-v1.7.4-STS2-v0.114.0.zip)**

注意：请选择上述 MOD ZIP，不要下载 Source code 源码压缩包，也无需手动解压。若工具箱提示文件暂存于内部目录，请执行 `termux-setup-storage` 并授权文件访问，然后选择 `7` 重新下载到 Download，或用浏览器通过上面的链接下载。

**安卓启动器安装步骤：**

1. 完全退出游戏，打开 Sts2MobileLauncher。
2. 点击底部「模组」，打开右上角「允许加载 MOD」总开关。
3. 点击「导入 MOD」，在系统文件选择器中进入 Download 文件夹。
4. 选择 `SpireAdvisor-v1.7.4-STS2-v0.114.0.zip`，完成导入。
5. 在模组列表中搜索 `SpireAdvisor`，确认名称、版本 v1.7.4 和作者 YuuLuo，并打开该 MOD 的开关。部分启动器会将其归入「前置库」分类。如果处于批量选择模式，先退出选择模式再操作开关。
6. 如果安装了其他 AI 自动操作类 MOD（例如 AI Decision Tutor），建议先禁用，以免冲突。

### 6. 启动 AI 并进入游戏

1. 回到 Termux 的 SpireBox 菜单，输入 `2` 启动后台自动待机。
2. 打开游戏，使用**键鼠模式（PC 交互模式）**，避免触屏模式下自动选牌后无法点击 ✓ 确认按钮。
3. 进入游戏后查看右上角的 SpireAdvisor 面板，通过设置按钮开启自动爬塔。

如果仍提示系统不支持或无法连接，请检查后台 AI 服务是否运行；必要时检查 MOD 配置：`server_host=127.0.0.1`、`server_port=47800`、`auto_manage_server=false`。配置文件位置视启动器版本而定，不要直接覆盖整个配置文件。

以上 MOD 链接对应初始兼容组合。将来若通过选项 12 更新到其他组合，请导入该次更新下载的对应 MOD，而不是继续使用这里的旧版本。

## 日常使用
输入 `spire-box` 打开独立菜单，选择 2 启动后台监听，再打开游戏。若有酒馆自动菜单，先选 0 退出该菜单，或按 Ctrl+C 返回终端。默认不修改原有自启动文件；可通过选项 10 自愿启用。

| 数字 | 功能 |
|---|---|
| 1 | 安装依赖、服务器、六角色模型及 MOD ZIP |
| 2 | 启动后台按需推理 |
| 3 | 停止待机及推理服务 |
| 4 | 下载、校验六角色模型 |
| 5 | 查看状态及近期日志 |
| 6 | 查看 AI RSS/PSS 内存占用（系统许可时） |
| 7 | 单独下载 MOD ZIP |
| 8 | 诊断环境 |
| 9 | 使用说明 |
| 10 | 设置打开 Termux 时自动进入菜单或启动 AI 待机 |
| 11 | 检查上游 MOD、模型和工具箱更新 |
| 12 | 按实际游戏版本成套更新 MOD、服务端及模型 |
| 13 | 校验及补齐当前组合模型 |
| 14 | 更新 SpireBox 本身 |
| 15 | 从备份回退工具箱或服务端及模型 |
| 16 | 开启或关闭进入菜单时自动检查更新 |
| 0 | 退出菜单，保留后台服务 |

待机代理监听 127.0.0.1:47800，收到实际 TCP 数据后启动内部推理服务（47801）。空闲 60 秒结束推理子进程；游戏连接恢复时重新加载。并不保证零耗电，Android 仍可能清理后台，重启手机后需再次启动。此工具箱与之前酒馆扩展共享同一 AI 服务，不要同时启动旧版 `spire-ai`。不自动申请唤醒锁。

## 可选自启动（选项 10）
- 1：新建 Termux 终端会话时自动进入菜单。
- 2：新建终端会话时自动开启 AI 待机，不显示 SpireBox 菜单（已有酒馆菜单推荐此项）。
- 3：同时开启以上两项。已有酒馆自启时，两套菜单会依次出现。
- 4：关闭 SpireBox 自启，不停止当前 AI 服务。

默认关闭；开启后仅给 Bash 配置添加独立标记块，原配置自动备份到 `~/.spire-toolbox/autostart-backups/`。重复设置不重复添加，同一终端只执行一次。已有 AI 服务通过原管理器检测，不会重复启动。需要重新创建终端会话才能触发，切回已有终端不会再次执行。不是 Android 手机开机自启，也不能保证系统不清理后台。此功能已完成模拟 Bash 测试，未完成安卓真机验证。

## 排障
- 端口占用：先关闭旧版 AI，若旧版是在终端前台运行，按 Ctrl+C。工具箱不自动杀掉未知进程。
- Python 依赖或 XML 符号错误：先备份重要数据，选择 1，按提示同步软件包。
- AI 不会点选牌确认：切换键鼠模式。
- 模型下载失败：重新选 4；每个模型经官方 SHA-256 验证再进入正式文件名。旧坏文件会备份而不是删除。
- 无法后台运行：在系统设置中检查 Termux 后台权限和电池优化。
- 停止后端口仍被占用：选择 5 查看日志，不要盲目杀进程。
- 不要卸载原有 Termux，否则可能丢失酒馆及其他数据。

## 来源与鸣谢
- SpireAdvisor：https://github.com/YuuLuo/spire-advisor
- SpireNet：https://github.com/YuuLuo/spirenet/releases/tag/v2.2
- Sts2MobileLauncher：https://github.com/ModinMobileSTS/Sts2MobileLauncher
- Termux：https://github.com/termux/termux-app

工具箱为社区辅助脚本，不包含游戏本体、MOD 二进制或模型权重；运行时从上述官方项目下载。请保留原项目署名并遵守各自的许可条款。

## 公测说明

当前为 v1.2.1-beta；初始兼容组合保持不变。欢迎通过 [Issues](https://github.com/lib935059-create/SpireBox/issues) 反馈问题；请提供游戏版本、Android 版本、CPU 架构以及已脱敏的日志。不要提交账号凭据、个人聊天数据或完整设备标识。暂未选定本工具箱的开源许可证；第三方项目各自的许可仍然适用。


## v1.2 版本管理

- 选择 **11** 查询 YuuLuo 两个项目的最新正式 Release，并查看本仓库的兼容清单。网络失败或限流会提示，不影响本地 AI。
- 选择 **16 → 1** 开启进入工具箱时的自动检查，默认关闭；只检查和提示，不进行无人值守的下载或安装。
- 选择 **12** 前完全退出游戏，并选择 3 停止 AI。输入实际游戏版本，只会安装本仓库 [compatibility.json](compatibility.json) 中登记的组合。当前清单仅包含 v0.114.0 / v1.7.4 / v2.2；新上游版本需要维护者核对并更新清单后才能使用。不同版本协议、模型及词表不能仅凭版本号判断兼容性。
- 新组合在独立临时目录下载，六角色权重 SHA-256 校验、MOD ZIP CRC 检查和服务端 --help 启动参数检查通过后才切换。旧目录保留；实际游戏推理仍需真机验证。若新组合无法运行，选择 15 回退并重新导入对应旧 MOD。
- 选择 **14** 从仓库下载工具箱，检查 Shell 和内嵌 Python 语法，确认后替换已安装命令并保留备份。退出菜单后输入 `spire-box` 使用新版。旧 v1.1 用户需要首次执行首页的安装命令获取 v1.2。
- 选择 **15** 可以回退已有的工具箱或成套推理环境备份。游戏内 MOD 仍需手动导入或切回旧版。备份位于 `~/.spire-toolbox/update-backups/`，会占用额外存储空间。

v1.2 更新功能尚未进行 Android 真机验收；首次升级请备份重要数据，不要同时运行其他 SpireBox 管理会话。当前没有自动修改游戏 APK 或自动导入 MOD 的功能。上游新版本未登记前不会自动覆盖现有环境。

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
