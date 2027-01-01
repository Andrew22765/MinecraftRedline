@echo off
setlocal
cd /d "%~dp0\.."

where gradle >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Gradle is not installed or is not in PATH.
  echo Install Gradle 9.2.1 or later, then run this script again.
  pause
  exit /b 1
)

where jpackage >nul 2>nul
if errorlevel 1 (
  echo [ERROR] jpackage was not found. Install a full JDK 21 and add its bin folder to PATH.
  pause
  exit /b 1
)

gradle --version | findstr /C:"JVM: 21" >nul
if errorlevel 1 echo [WARN] The Gradle daemon may be using a Java version other than 21.

echo [1/2] Building Fabric mod and launcher...
gradle --no-daemon clean build
if errorlevel 1 goto failed

echo [2/2] Packaging Windows EXE...
gradle --no-daemon :launcher:packageWindowsExe
if errorlevel 1 goto failed

echo.
echo [OK] Installer created in launcher\build\jpackage\
explorer "%CD%\launcher\build\jpackage"
exit /b 0

:failed
echo.
echo [ERROR] Build failed. See the first Gradle error above.
pause
exit /b 1
