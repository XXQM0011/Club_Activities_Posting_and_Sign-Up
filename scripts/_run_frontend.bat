@echo off
rem Helper: frontend window. Pure ASCII on purpose (encoding-safe).
rem Working directory is set by start.ps1; npm resolves from inherited PATH.
chcp 65001 >nul
title Frontend :5273
echo ============================================
echo   Frontend  http://127.0.0.1:5273
echo   Close this window to stop the frontend.
echo ============================================
echo.
call npm run dev
echo.
echo [Frontend exited with code %ERRORLEVEL%]
pause
