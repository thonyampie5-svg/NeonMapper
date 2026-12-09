@echo off
where gradle >nul 2>nul
if errorlevel 1 (
  echo ERROR: instala Gradle y JDK 17, o abre el proyecto desde Android Studio.
  pause
  exit /b 1
)
if not exist gradlew.bat gradle wrapper --gradle-version 8.9
call gradlew.bat assembleDebug
if errorlevel 1 exit /b 1
adb install -r app\build\outputs\apk\debug\app-debug.apk
echo WHISKY XY instalado.
pause
