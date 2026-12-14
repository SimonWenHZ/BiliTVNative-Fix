#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

BUILD_ROOT="$HOME/.gradle/bilitv-native-build"
SRC_APK="$BUILD_ROOT/app/outputs/apk/release/app-release.apk"
OUT_DIR="$BUILD_ROOT/release-apks"
mkdir -p "$OUT_DIR"

# 单 ABI 分包：targetAbi 指定一个 ABI，包内只含对应 so
build_abi() {
  local abi="$1"
  echo "===== Building $abi ====="
  ./gradlew :app:assembleRelease --no-daemon --no-configuration-cache --console=plain -PtargetAbi="$abi"
  if [ ! -f "$SRC_APK" ]; then
    echo "ERROR: release APK not generated for $abi"
    exit 1
  fi
  cp -f "$SRC_APK" "$OUT_DIR/BiliTVNative-$abi-release.apk"
  echo "Created: $OUT_DIR/BiliTVNative-$abi-release.apk"
}

# universal 包：不传 targetAbi，abiFilters 同时含 armeabi-v7a 与 arm64-v8a，单包通吃两套架构
build_universal() {
  echo "===== Building universal (armeabi-v7a + arm64-v8a) ====="
  ./gradlew :app:assembleRelease --no-daemon --no-configuration-cache --console=plain
  if [ ! -f "$SRC_APK" ]; then
    echo "ERROR: universal release APK not generated"
    exit 1
  fi
  cp -f "$SRC_APK" "$OUT_DIR/BiliTVNative-universal-release.apk"
  echo "Created: $OUT_DIR/BiliTVNative-universal-release.apk"
}

build_abi armeabi-v7a
build_abi arm64-v8a
build_universal

echo "===== Done ====="
ls -l "$OUT_DIR"
