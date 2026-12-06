@echo off
setlocal
cd /d "%~dp0"

where npm >nul 2>nul
if errorlevel 1 (
    echo npm was not found. Install Node.js 20+ and npm.
    exit /b 1
)

if not exist "node_modules" (
    call npm ci
    if errorlevel 1 exit /b %errorlevel%
)

call npm run build -- --configuration production
exit /b %errorlevel%
