@echo off
cd /d "%~dp0"
set "JAVA_HOME=C:\Program Files\Java\jdk-21"
set "PATH=%JAVA_HOME%\bin;%PATH%"
javac -d out -sourcepath src src\server\WebServer.java || (pause & exit /b)
java -cp "out;lib\*" server.WebServer
pause