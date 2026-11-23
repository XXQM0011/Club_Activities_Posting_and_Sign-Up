@echo off
rem ============================================================
rem  One-click launcher for the Club Platform project.
rem  This file is intentionally pure ASCII; all Chinese UI text
rem  is printed by scripts\start.ps1 (UTF-8 with BOM).
rem  Extra arguments are passed through, e.g.:
rem      <this file> -Build
rem      <this file> -NoBrowser
rem ============================================================
setlocal
title Club Platform Launcher

set "SCRIPT=%~dp0scripts\start.ps1"
if not exist "%SCRIPT%" (
    echo [ERROR] scripts\start.ps1 not found:
    echo         %SCRIPT%
    echo.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" %*
set "RC=%ERRORLEVEL%"

if not "%RC%"=="0" (
    echo.
    echo [ERROR] Launcher exited with code %RC%
    pause
)
endlocal
