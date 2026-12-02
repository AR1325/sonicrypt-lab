@echo off
setlocal
cd /d "%~dp0"
call gradlew.bat --no-daemon :app:testDebugUnitTest :app:assembleDebug
if errorlevel 1 exit /b %errorlevel%
set APK=%CD%\app\build\outputs\apk\debug\app-debug.apk
if not exist "%APK%" (
  echo ERROR: Gradle termino, pero no aparecio el APK esperado: %APK%
  exit /b 1
)
echo.
echo APK listo: %APK%
