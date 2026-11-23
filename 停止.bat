@echo off
rem ============================================================
rem  Stop the backend (8088) and frontend (5273) started by the launcher.
rem  Pure ASCII on purpose; UI text comes from scripts\stop.ps1
rem ============================================================
setlocal
title Club Platform Stopper

set "SCRIPT=%~dp0scripts\stop.ps1"
if not exist "%SCRIPT%" (
    echo [ERROR] scripts\stop.ps1 not found:
    echo         %SCRIPT%
    echo.
    pause
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%SCRIPT%" %*
endlocal
