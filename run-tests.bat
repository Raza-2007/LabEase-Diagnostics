@echo off
REM Compiles the app + tests and runs the plain-Java test runner.
cd /d "%~dp0"
if exist out-test rmdir /s /q out-test
javac -encoding UTF-8 -d out-test src\lab\*.java src\lab\model\*.java src\lab\store\*.java src\lab\service\*.java src\lab\web\*.java src\lab\view\*.java test\lab\*.java || exit /b 1
java -cp out-test lab.Tests
