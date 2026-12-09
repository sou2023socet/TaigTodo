@echo off
setlocal
cd /d "%~dp0"

if not exist "target\todo-backend-0.0.1-SNAPSHOT.jar" (
    echo Build the production JAR first by running build-prod.bat.
    exit /b 1
)

if not exist ".env.prod" (
    echo Create .env.prod from .env.example and configure production values.
    exit /b 1
)

set SPRING_PROFILES_ACTIVE=prod
java -jar "target\todo-backend-0.0.1-SNAPSHOT.jar"
exit /b %errorlevel%
