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
rem  The mode is written to backend\config\application.yml, which
rem  Spring Boot loads on top of the jar-internal default. Only a
rem  backend restart is needed, no Maven rebuild. -NoBuild is still
rem  accepted for backward compatibility and simply ignored.
rem ============================================================
setlocal enabledelayedexpansion
title Club Platform - QR Check-in Channel Switcher

set "SCRIPT=%~dp0scripts\switch-qr-scan.ps1"
if not exist "%SCRIPT%" (
    echo [ERROR] scripts\switch-qr-scan.ps1 not found:
    echo         %SCRIPT%
    echo.
    pause
    exit /b 1
)

rem ---------------- parse arguments ----------------
set "MODE="
:parse
if "%~1"=="" goto parsed
if /i "%~1"=="-NoBuild" (
    echo    [INFO] -NoBuild ignored: config lives outside the jar, no rebuild needed.
    shift
    goto parse
)
if defined MODE (
    echo    [INFO] Ignoring extra argument: %~1
) else (
    set "MODE=%~1"
)
shift
goto parse
:parsed

if defined MODE goto dispatch

rem ---------------- interactive menu ----------------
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
set "CHOICE="
set /p "CHOICE=Choose [1-4, 0 to exit]: "

if "!CHOICE!"=="0" exit /b 0
if "!CHOICE!"=="1" set "MODE=image"
if "!CHOICE!"=="2" set "MODE=camera"
if "!CHOICE!"=="3" set "MODE=both"
if "!CHOICE!"=="4" set "MODE=status"

if not defined MODE (
    echo.
    echo [ERROR] Invalid choice: "!CHOICE!"
    echo         Valid choices: 1 / 2 / 3 / 4 / 0
    pause
    exit /b 1
)

:dispatch
if /i "%MODE%"=="status" (
    echo.
    echo [INFO] Running: switch-qr-scan.ps1 -Status
    echo.
    powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Status
    set "RC=!ERRORLEVEL!"
    goto done
)

if /i not "%MODE%"=="image" if /i not "%MODE%"=="camera" if /i not "%MODE%"=="both" (
    echo [ERROR] Invalid mode: %MODE%
    echo         Valid values: image / camera / both / status
    pause
    exit /b 1
)

echo.
echo [INFO] Running: switch-qr-scan.ps1 -Mode %MODE% -Restart
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" -Mode %MODE% -Restart
set "RC=!ERRORLEVEL!"

:done
echo.
if not "!RC!"=="0" (
    echo [ERROR] Switcher exited with code !RC!
)
pause
endlocal