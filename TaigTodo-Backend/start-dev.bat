@echo off
setlocal
cd /d "%~dp0"

where mvn >nul 2>nul
if errorlevel 1 (
    echo Maven was not found. Install Maven 3.9+ and add it to PATH.
    exit /b 1
)

if not exist ".env.dev" (
    echo Copy .env.example to .env.dev and configure database and secret values.
    exit /b 1
)

call mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
exit /b %errorlevel%
