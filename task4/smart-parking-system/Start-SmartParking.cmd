@echo off
rem Smart Parking Lot Management System launcher
rem Rename this file to Start-SmartParking.cmd (remove the .txt) and double-click it.
setlocal
cd /d "%~dp0"

rem Reuse the Task 1 Finora Prisma Postgres database when its .env exists.
rem Parking tables live in their own smart_parking schema, so nothing collides
rem with Finora. Without that file the app falls back to embedded H2.
if exist "..\..\task1\finora\.env" set "PARKING_ENV_FILE=%~dp0..\..\task1\finora\.env"

title Smart Parking Lot Management System
echo Starting Smart Parking... (first run downloads dependencies, please wait)

if exist "mvnw.cmd" (
    call mvnw.cmd -pl parking-desktop -am javafx:run
) else (
    call mvn -pl parking-desktop -am javafx:run
)

if errorlevel 1 (
    echo.
    echo Smart Parking stopped with an error. Check that JDK 21 is installed
    echo ^(java -version^) and, when using the Finora database, that you are online.
    pause
)
endlocal
