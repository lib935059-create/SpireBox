# Android 2.3.1

[安装与升级](RELEASE.md) · [多品牌后台设置](BACKGROUND.md) · [上游许可](engine/LICENSE-Apotheosis) · [上游说明](engine/NOTICE-Apotheosis)

本次只更新 Android 控制台、系统设置跳转和版本信息。二进制依赖来自[已签名的 2.3.0 正式版](https://github.com/lib935059-create/SpireBox/releases/tag/android-v2.3.0)。塔一、塔二的模型和运行库、通信 MOD、SelfStsBridge 保持不变。打包脚本复用原始压缩数据，继续使用原有的运行目录和安装标记。

## 设计

- `src/BackgroundGuide.java` 优先按品牌匹配，再按制造商匹配。手动选择以稳定编号保存在本机。未知品牌使用通用 Android 步骤。
- `src/BackgroundSettings.java` 只响应用户点击，专用跳转限于预设的系统组件。启动管理入口只尝试已启用、允许访问的系统应用。找不到或无法打开时回退到应用信息或系统设置。
- `src/MainActivity.java` 在回到前台时读取标准电池优化状态。在推理服务运行期间，控制台释放并重建 WebView 后可恢复刚才的引导。
- `assets/app.html` 包含两个引擎共享的后台设置页面。首次提醒只在空闲时出现。Android 清单仅声明六个可能提供启动管理入口的系统包，未新增权限。

## 验证已签名发布包

在本目录中使用 Linux、Python 3.11+、JDK 17 或 21、Node.js 和 Android SDK Build Tools 35.0.1。用户直接下载 APK 即可。以下命令仅供开发者复核。

```sh
curl -fLsS -o base.apk https://github.com/lib935059-create/SpireBox/releases/download/android-v2.3.0/SpireBox-2.3.0-arm64.apk
python3 assemble_release.py base.apk dist/publish.json
python3 tests/check_payload.py base.apk SpireBox-2.3.1-arm64.apk
"$ANDROID_HOME/build-tools/35.0.1/apksigner" verify --verbose --print-certs SpireBox-2.3.1-arm64.apk
sha256sum SpireBox-2.3.1-arm64.apk
```

- APK SHA-256 为 `da22dcae9ba7dd0b7620142513073d81ebcdb04316672acc17d2e22b71e0bccb`。
- 签名证书 SHA-256 为 `4ab6097a95cc86ae25b0361166041201afe994a3096d73929b4c328ef78dd5ca`。

发布任务只从公开基包和已签名的增量还原 APK，签名私钥不进入仓库。程序会检查基包、增量和最终文件的 SHA-256。

## 编译和测试

安装 Android SDK Platform 35 并设置 `ANDROID_HOME`。准备上一步的 base.apk，在本目录运行以下命令。

```sh
bash shell.sh "$PWD/out"
python3 build.py base.apk out
"$ANDROID_HOME/build-tools/35.0.1/zipalign" -P 16 -f 4 out/unsigned.apk out/aligned.apk
(cd tests && node ui-check.js)
javac -encoding UTF-8 -d out/test src/BackgroundGuide.java tests/GuideCheck.java
java -cp out/test io.spirebox.mobile.GuideCheck
```

自行构建请用自己的签名。不同签名的 APK 无法覆盖官方发布包。使用原始权重测试下载逻辑的方法见 [2.3.0 开发说明](../2.3.0/README.md)。自动化测试不能覆盖各厂商的实体机设置页面。
