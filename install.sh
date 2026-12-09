#!/usr/bin/env bash
set -e
if ! command -v gradle >/dev/null 2>&1; then
  echo "ERROR: instala Gradle y JDK 17, o abre el proyecto desde Android Studio."
  exit 1
fi
if [ ! -f gradlew ]; then
  gradle wrapper --gradle-version 8.9
fi
chmod +x gradlew
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
echo "WHISKY XY instalado."
