<div align="center">

# ⚔️ SpireBox

**《杀戮尖塔2》安卓 AI 爬塔工具箱**

![Version](https://img.shields.io/badge/version-v1.1.0--beta-blue)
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

在官方 Termux 中执行（需已安装 curl，若没有请先按 Termux 官方说明安装）：

```bash
curl -fL https://raw.githubusercontent.com/lib935059-create/SpireBox/main/spire-box.sh -o "$HOME/spire-box.sh" && bash "$HOME/spire-box.sh"
```

也可以在 [这里查看或下载脚本](https://github.com/lib935059-create/SpireBox/blob/main/spire-box.sh)，审阅代码后执行。若从浏览器下载到 Download，请先运行 `termux-setup-storage` 并授权，再执行 `bash ~/storage/downloads/spire-box.sh`。

选择 `1` 一键安装，阅读提示并确认。已有可用环境会优先复用；需要时会升级 Termux 软件包，可能影响其他 Python/Node.js 项目，请提前备份。安装中断后可再次选择 1，完整且哈希匹配的模型会被跳过。已有源码不自动覆盖、已有不同版本权重不自动删除。

完成后在 Sts2MobileLauncher 中手动导入 Download 目录的 `SpireAdvisor-v1.7.4-STS2-v0.114.0.zip` 并启用。选择键鼠模式。若无法连接，检查 MOD 配置：`server_host=127.0.0.1`、`server_port=47800`、`auto_manage_server=false`。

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

本仓库首发为 v1.1.0-beta。欢迎通过 [Issues](https://github.com/lib935059-create/SpireBox/issues) 反馈问题；请提供游戏版本、Android 版本、CPU 架构以及已脱敏的日志。不要提交账号凭据、个人聊天数据或完整设备标识。暂未选定本工具箱的开源许可证；第三方项目各自的许可仍然适用。
