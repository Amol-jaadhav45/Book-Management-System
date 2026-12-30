@echo off
setlocal
title BookStore DBMS - Docker MySQL + Java JDBC + Python ODBC
echo ============================================================================
echo   BookStore DBMS - Polyglot Backend Stack Launcher
echo   1. Docker MySQL 8.4 (Port 3306)
echo   2. Python Flask + ODBC REST API (Port 5000)
echo   3. Java Spring Boot + JDBC REST API + HTML/CSS Frontend (Port 8080)
echo ============================================================================
echo.

cd /d "%~dp0"

if not defined JAVA_HOME (
    if exist "C:\Program Files\Java\jdk-26" set "JAVA_HOME=C:\Program Files\Java\jdk-26"
)

where mvn >nul 2>&1
if %errorlevel% neq 0 (
    if exist "C:\maven\apache-maven-3.9.5\bin\mvn.cmd" set "PATH=C:\maven\apache-maven-3.9.5\bin;%PATH%"
)

set "PYTHON_EXE=python"
if exist "%LOCALAPPDATA%\Python\pythoncore-3.14-64\python.exe" (
    set "PYTHON_EXE=%LOCALAPPDATA%\Python\pythoncore-3.14-64\python.exe"
)

echo [1/3] Starting Docker MySQL container and waiting until healthy...
docker compose up -d --wait
if %errorlevel% neq 0 (
    echo [WARN] Docker MySQL did not start automatically. Ensure Docker Desktop is running.
)

echo [2/3] Launching Python ODBC API on http://localhost:5000 ...
start "BookStore Python ODBC API" cmd /k ""%PYTHON_EXE%" python_api\run.py"

echo [3/3] Starting Java Spring Boot JDBC Server on http://localhost:8080 ...
call mvn spring-boot:run

pause
