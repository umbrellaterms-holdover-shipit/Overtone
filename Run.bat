@echo off
cd /d "%~dp0"
java -jar Overtone.jar
if errorlevel 1 pause
