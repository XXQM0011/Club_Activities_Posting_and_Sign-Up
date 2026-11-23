@echo off
rem Helper: backend window. Pure ASCII on purpose (encoding-safe).
rem Working directory is set by start.ps1; java resolves from inherited PATH (JDK 17).
chcp 65001 >nul
title Backend :8088
echo ============================================
echo   Backend  http://127.0.0.1:8088
echo   Close this window to stop the backend.
echo ============================================
echo.
java -jar target\club-platform.jar
echo.
echo [Backend exited with code %ERRORLEVEL%]
pause
