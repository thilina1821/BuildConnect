@echo off
setlocal
cd /d "%~dp0"
title BuildConnect - Temporary demo mode
echo DEMO ONLY: accounts and profiles are stored in memory and lost on restart.
echo Wait for the application to start, then open http://localhost:8080
call mvn spring-boot:run "-Dspring-boot.run.profiles=demo"
pause
