# Android 2.3.0

[安装和升级](RELEASE.md) · [Apotheosis 许可](engine/LICENSE-Apotheosis) · [上游说明](engine/NOTICE-Apotheosis)

`src/` 为 Android 服务和控制台，`assets/` 为 WebView 页面和塔二入口，`hud/` 是塔一通信 MOD 的界面和控制部分，`engine/` 保存塔一适配代码。塔一使用固定版本的 [Apotheosis 导出权重](https://github.com/StS-Apotheosis/Apotheosis/tree/ba82b87f88818657d3c4fc873dbd2e1fde564421/models)。下载只接受指定大小和 SHA-256 的数据，估值模型首次运行时转换为本机缓存。

## 复现已签名的安装包

在本目录执行，使用 Linux、Python 3.11 或更新版本及系统 zlib。传输增量用来复用 2.1.2 的公共运行库，避免把完整 APK、模型和签名私钥放进源码库。用户直接安装 Releases 中的 APK 即可，无需安装旧版。

```sh
curl -fL -o base.apk https://github.com/lib935059-create/SpireBox/releases/download/android-v2.1.2/SpireBox-2.1.2-arm64.apk
python3 assemble_release.py base.apk dist/publish.json
apksigner verify --verbose --print-certs SpireBox-2.3.0-arm64.apk
sha256sum SpireBox-2.3.0-arm64.apk
```

`dist/publish.json` 记录公共基包、重压缩后的运行库、每段差异数据和目标 APK 的 SHA-256。还原会核对所有摘要。发布任务另行核对证书 SHA-256 `4ab6097a95cc86ae25b0361166041201afe994a3096d73929b4c328ef78dd5ca`。

## 构建与测试

基于 Android SDK Platform 35、Build Tools 35.0.1 和 JDK 17 或 21。以下命令编译新的 Android 壳及页面，沿用 2.2.8 版二进制依赖（原生库、编译后的资源及游戏桥接 JAR）。从上述增量复现发布包只需公开的 2.1.2 基包。自行重打包还需原始的 2.2.8 HUD 测试包，构建脚本会校验两个输入的散列。

```sh
bash shell.sh "$PWD/out"
python3 build.py base.apk SpireBox-2.2.8-HUD-arm64.apk out
"$ANDROID_HOME/build-tools/35.0.1/zipalign" -P 16 -f 4 out/unsigned.apk out/aligned.apk
(cd tests && node ui-check.js)
javac -d out/test src/Sts1Models.java tests/ModelCheck.java
java -cp out/test io.spirebox.mobile.ModelCheck pi3c10.npz w_p3c10.npz v_c10.npz
```

三个 NPZ 参数按顺序指向出牌、地图估值和战斗估值的原始文件。可额外传入两份旧缓存路径以测试免下载迁移。独立构建请使用自己的签名。使用不同证书的包无法覆盖官方发布包。

`create_delta.py` 在本地完成签名后运行，输入分别为公开基包、已签名 APK 和空输出目录。发布时不会在云端重新签名。
