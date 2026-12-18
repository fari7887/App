#!/bin/bash
# Aiko (Kuki Agent) build — pure Java, no Gradle/AndroidX (same toolchain as Focus Pet).
set -e
cd "$(dirname "$0")"
if [ -z "$JAVA_HOME" ] && [ -d "$HOME/workspace/tools/jdk-17.0.21.1+2" ]; then JAVA_HOME="$HOME/workspace/tools/jdk-17.0.21.1+2"; fi
export JAVA_HOME; export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_HOME:-$HOME/workspace/tools/android/sdk}"
BT="$SDK/build-tools/34.0.0"; AJAR="$SDK/platforms/android-34/android.jar"
OUT="${OUT:-$HOME/workspace/your_files/kuki-agent.apk}"
mkdir -p "$(dirname "$OUT")"
rm -rf build && mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link build/res.zip -o build/base.apk -I "$AJAR" --manifest AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34
javac -encoding UTF-8 -source 8 -target 8 -classpath "$AJAR" -d build/classes src/com/kuki/agent/*.java
"$BT/d8" --lib "$AJAR" --min-api 26 --output build/dex build/classes/com/kuki/agent/*.class
cd build && zip -q base.apk -j dex/classes.dex && cd ..
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Aiko,O=Kuki,C=PK" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out "$OUT" build/aligned.apk
"$BT/apksigner" verify --verbose "$OUT" | head -4
"$BT/aapt2" dump badging "$OUT" | head -12
"$BT/aapt2" dump permissions "$OUT"
ls -la "$OUT"
