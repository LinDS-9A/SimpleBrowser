#!/bin/bash
# 手工构建 APK（不依赖 Gradle / Android Studio）
set -e

SDK=${ANDROID_HOME:-/home/user/android-build/sdk}
BT=$SDK/build-tools/34.0.0
PLATFORM=$SDK/platforms/android-34/android.jar
PROJ=$(cd "$(dirname "$0")" && pwd)
SRC=$PROJ/app/src/main
OUT=$PROJ/build
PKG=com/simple/browser
LIB=$PROJ/libs/androidx-webkit-1.12.0.jar

rm -rf "$OUT"
mkdir -p "$OUT/flat" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "[1/6] 编译资源"
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/flat"

echo "[2/6] 链接资源并生成 R.java"
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$PLATFORM" \
  --manifest "$SRC/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code 54 \
  --version-name 2.43 \
  -R "$OUT/flat"/*.flat \
  --auto-add-overlay

echo "[3/6] 编译 Java"
javac -source 8 -target 8 -encoding UTF-8 -nowarn \
  -classpath "$PLATFORM:$LIB" \
  -d "$OUT/classes" \
  "$OUT/gen/$PKG/R.java" \
  "$SRC"/java/$PKG/*.java

echo "[4/6] 生成 dex"
"$BT/d8" --lib "$PLATFORM" --min-api 26 \
  --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class') \
  "$LIB"

echo "[5/6] 打包并对齐"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
( cd "$OUT" && zip -q -j unsigned.apk dex/classes.dex )
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "[6/6] 签名"
KS="$PROJ/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -noprompt \
    -keystore "$KS" -alias simple -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=Simple Browser, OU=Dev, O=Dev, L=Beijing, ST=Beijing, C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign \
  --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out "$PROJ/SimpleBrowser.apk" "$OUT/aligned.apk"

"$BT/apksigner" verify --print-certs "$PROJ/SimpleBrowser.apk" | head -4
echo "✅ 输出: $PROJ/SimpleBrowser.apk"
ls -lh "$PROJ/SimpleBrowser.apk"
