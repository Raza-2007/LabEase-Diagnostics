@echo off
REM Compiles the Java sources into "out" and starts the web server on http://localhost:8080
cd /d "%~dp0"
if exist out rmdir /s /q out
echo Compiling...
javac -encoding UTF-8 -d out src\lab\*.java src\lab\model\*.java src\lab\store\*.java src\lab\service\*.java src\lab\web\*.java src\lab\view\*.java || (pause & exit /b 1)
java -cp out lab.Main
pause
