@echo off
setlocal
cd /d "%~dp0"

where mvn >nul 2>nul
if errorlevel 1 (
    echo Maven was not found. Install Maven 3.9+ and add it to PATH.
    exit /b 1
)

call mvn -B clean verify
if errorlevel 1 exit /b %errorlevel%

echo Production JAR created: target\todo-backend-0.0.1-SNAPSHOT.jar
