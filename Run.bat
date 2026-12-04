@echo off
cd /d "%~dp0"
if not exist out mkdir out
javac --release 17 -d out src\Overtone.java
if errorlevel 1 goto fail
java -cp out Overtone
if errorlevel 1 goto fail
exit /b 0
:fail
pause
exit /b 1
