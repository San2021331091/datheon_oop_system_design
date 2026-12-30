@echo off
setlocal
rem Finora launcher. Database is Prisma Postgres (hosted) - no Docker and no
rem local PostgreSQL are started. Connection string lives in finora\.env
rem (DATABASE_URL). This script only checks that the key exists; it never
rem prints the value.
set "APP=%~dp0finora"
set "TOOLS=%~dp0.tools"
set "MVN=%TOOLS%\apache-maven-3.9.11\bin\mvn.cmd"

if not exist "%APP%\pom.xml" goto missing_app
if not exist "%APP%\.env" goto missing_env
findstr /b /c:"DATABASE_URL=" "%APP%\.env" >nul 2>&1
if errorlevel 1 goto missing_url
findstr /c:"USER:PASSWORD@" "%APP%\.env" >nul 2>&1
if not errorlevel 1 goto placeholder_url

pushd "%APP%"
if exist "%MVN%" (
    call "%MVN%" "-Dmaven.repo.local=%TOOLS%\repository" -ntp javafx:run
) else (
    call "%APP%\mvnw.cmd" -ntp javafx:run
)
set "RESULT=%ERRORLEVEL%"
popd
if not "%RESULT%"=="0" goto failed
exit /b 0

:missing_app
echo Finora folder not found: "%APP%"
echo Expected Start-Finora.cmd to sit beside the finora folder.
goto failed

:missing_env
echo.
echo Finora needs a Prisma Postgres connection string.
echo   1. Open console.prisma.io and create a database for Finora.
echo   2. Copy .env.example to .env inside the finora folder.
echo   3. Paste the pooled connection string as DATABASE_URL in finora\.env
echo      DATABASE_URL alone is enough - DIRECT_URL is optional.
echo   4. Run Start-Finora.cmd again.
echo.
echo File not found: "%APP%\.env"
goto failed

:missing_url
echo.
echo "%APP%\.env" exists but has no DATABASE_URL line.
echo Add your Prisma Postgres pooled connection string like this:
echo   DATABASE_URL=postgres://...@pooled.db.prisma.io:5432/postgres?sslmode=require
echo DATABASE_URL alone is enough - DIRECT_URL is optional.
goto failed

:placeholder_url
echo.
echo "%APP%\.env" still contains the example placeholder USER:PASSWORD.
echo Replace it with the real pooled connection string from console.prisma.io
echo (database - Connect tab), then run Start-Finora.cmd again.
goto failed

:failed
echo.
echo Finora could not start or stopped with an error. See finora\README.md.
pause
exit /b 1
