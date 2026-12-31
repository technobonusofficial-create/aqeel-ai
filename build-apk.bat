@echo off
cd /d "%~dp0"
where gradle >nul 2>nul
if errorlevel 1 (
  echo Install Gradle 8.9 or use Android Studio / GitHub Actions.
  exit /b 1
)
gradle --no-daemon testDebugUnitTest assembleDebug
