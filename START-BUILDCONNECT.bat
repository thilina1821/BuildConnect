@echo off
setlocal
cd /d "%~dp0"
title BuildConnect - Firebase
where mvn >nul 2>&1
if errorlevel 1 (
  echo Maven was not found. Check the Windows PATH, then try again.
  pause
  exit /b 1
)
if not defined GOOGLE_APPLICATION_CREDENTIALS set "GOOGLE_APPLICATION_CREDENTIALS=C:\BuildConnectSecrets\firebase-key.json"
if not exist "%GOOGLE_APPLICATION_CREDENTIALS%" (
  echo Firebase private key not found at:
  echo %GOOGLE_APPLICATION_CREDENTIALS%
  echo Put the existing key at that location or set GOOGLE_APPLICATION_CREDENTIALS.
  pause
  exit /b 1
)
if not defined FIREBASE_PROJECT_ID set "FIREBASE_PROJECT_ID=buildconnectnew"
if not defined FIREBASE_WEB_API_KEY (
  echo Enter your Firebase Web API key from Project settings - General.
  set /p "FIREBASE_WEB_API_KEY=Web API key: "
)
if not defined FIREBASE_WEB_API_KEY (
  echo No Web API key entered. Login requires this key.
  pause
  exit /b 1
)
echo.
echo Wait for BuildConnectApplication to start, then open http://localhost:8080
echo Press Ctrl+C to stop the application.
call mvn spring-boot:run
pause
