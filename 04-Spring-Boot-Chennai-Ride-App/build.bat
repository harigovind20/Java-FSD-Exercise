@echo off
rem build.bat  [menu]
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt || exit /b 1
del sources.txt
chcp 65001 > nul
if "%1"=="menu" (
  java -cp out com.ridehailing.app.ChennaiRideApp --menu
) else (
  java -cp out com.ridehailing.check.SelfCheck
  java -cp out com.ridehailing.app.ChennaiRideApp
)
