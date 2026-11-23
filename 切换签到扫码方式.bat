@echo off
rem ============================================================
rem  Switch the QR-code check-in scanning channel.
rem  This file is intentionally pure ASCII; all Chinese UI text
rem  is printed by scripts\switch-qr-scan.ps1 (UTF-8 with BOM).
rem
rem  Usage:
rem      <this file>                 (interactive menu, then restart)
rem      <this file> image           (upload image, default)
rem      <this file> camera          (camera scan)
rem      <this file> both            (both entries)
rem      <this file> status          (show current setting)
rem
rem  A mode change is followed by a backend rebuild + restart
rem  automatically, because a config change alone has no effect
rem  until the JVM reloads application.yml. Add -NoBuild to skip
rem  the Maven rebuild when only the config file changed:
rem      <this file> camera -NoBuild
rem ============================================================
setlocal
title Club Platform - QR Check-in Channel Switcher

set "SCRIPT=%~dp0scripts\switch-qr-scan.ps1"
if not exist "%SCRIPT%" (
    echo [ERROR] scripts\switch-qr-scan.ps1 not found:
    echo         %SCRIPT%
    echo.
    pause
    exit /b 1
)

set "MODE=%~1"

if "%MODE%"=="" (
    echo.
    echo ============================================
    echo   QR Check-in Scanning Channel
    echo ============================================
    echo.
    echo   1. image   - upload / pick a QR image,
    echo                decoded by the backend
    echo                ^(recommended for WeChat mini program^)
    echo   2. camera  - call the camera to scan live
    echo   3. both    - offer both entries
    echo   4. status  - show current setting
    echo   0. exit
    echo.
    set /p "CHOICE=Choose [1-4, 0 to exit]: "

    if "%CHOICE%"=="1" set "MODE=image"
    if "%CHOICE%"=="2" set "MODE=camera"
    if "%CHOICE%"=="3" set "MODE=both"
    if "%CHOICE%"=="4" set "MODE=status"
    if "%CHOICE%"=="0" exit /b 0
    if "%CHOICE%"=="" (
        echo [ERROR] Invalid choice.
        pause
        exit /b 1
    )
)

if /i "%MODE%"=="status" (
    echo.
    echo [INFO] Running: switch-qr-scan.ps1 -Status
    echo.
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Status
    set "RC=%ERRORLEVEL%"
    goto done
)

if /i not "%MODE%"=="image" if /i not "%MODE%"=="camera" if /i not "%MODE%"=="both" (
    echo [ERROR] Invalid mode: %MODE%
    echo         Valid values: image / camera / both / status
    pause
    exit /b 1
)

rem Rebuild + restart by default; -NoBuild skips only the rebuild.
set "EXTRA=-Restart"
echo %* | findstr /I /C:"-NoBuild" >nul && set "EXTRA=-Restart -NoBuild"

echo.
echo [INFO] Running: switch-qr-scan.ps1 -Mode %MODE% %EXTRA%
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Mode %MODE% %EXTRA%
set "RC=%ERRORLEVEL%"

:done
echo.
if not "%RC%"=="0" (
    echo [ERROR] Switcher exited with code %RC%
)
pause
endlocal
