@echo off
title 📚 BookStore - Starting Application
echo ================================================================
echo  📚 BookStore - Book Management System
echo  Starting application...
echo ================================================================
echo.
echo  Using Java: 
java -version 2>&1
echo.
echo  Downloading dependencies and starting server...
echo  This may take 2-3 minutes on first run.
echo.
echo  Once started, open your browser at:
echo  http://localhost:8080
echo.
echo ================================================================

cd /d "%~dp0"
mvn spring-boot:run -q

pause
