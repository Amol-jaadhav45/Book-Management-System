@echo off
setlocal
title BookStore E-Commerce - Docker MySQL + Spring Boot
echo ============================================================================
echo   BookStore - Online Book Management & E-Commerce System
echo   1. Docker MySQL 8.4 (Port 3306)
echo   2. Java Spring Boot + Pure JDBC + HTML/CSS Frontend (Port 8080)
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

echo [1/2] Starting Docker MySQL container and waiting until healthy...
docker compose up -d --wait
if %errorlevel% neq 0 (
    echo [WARN] Docker MySQL did not start automatically. Ensure Docker Desktop is running.
)

echo [2/2] Starting BookStore Spring Boot Server on http://localhost:8080 ...
call mvn spring-boot:run

pause
