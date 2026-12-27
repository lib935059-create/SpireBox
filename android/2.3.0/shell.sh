#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Android SDK is required}"
out="${1:-out}"
bt="$ANDROID_HOME/build-tools/35.0.1"
jar="$ANDROID_HOME/platforms/android-35/android.jar"
mkdir -p "$out/java" "$out/dex" "$out/generated"
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml --rename-manifest-package io.spirebox.dualai.test221 --java "$out/generated" -o "$out/linked.apk" "$out/res.zip"
"$bt/aapt2" dump resources "$out/linked.apk" > "$out/ids.txt"
for id in "0x7f010000 drawable/mark" "0x7f010001 drawable/notify" "0x7f020000 style/FloatTheme" "0x7f020001 style/Theme"; do grep -Fq "$id" "$out/ids.txt";done
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options -proc:none -classpath "$jar" -d "$out/java" "$out/generated/io/spirebox/mobile/R.java" src/*.java
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --release --lib "$jar" --min-api 28 --output "$out/dex" "$out"/java/io/spirebox/mobile/*.class
