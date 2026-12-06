@echo off
setlocal
cd /d "%~dp0"

if not exist "target\todo-backend-0.0.1-SNAPSHOT.jar" (
    echo Build the production JAR first by running build-prod.bat.
    exit /b 1
)

if not defined SPRING_PROFILES_ACTIVE set SPRING_PROFILES_ACTIVE=prod
java -jar "target\todo-backend-0.0.1-SNAPSHOT.jar"
exit /b %errorlevel%
