@ECHO OFF
chcp 65001 >nul
title NINJA SCHOOL OFFLINE - SERVER LOCAL (127.0.0.1:14444)
cd /d "%~dp0"

tasklist /FI "IMAGENAME eq mysqld.exe" 2>NUL | find /I /N "mysqld.exe" >NUL
if errorlevel 1 (
    echo [1/3] Dang khoi dong MySQL (XAMPP)...
    start "" /B "C:\xampp\mysql\bin\mysqld.exe" --defaults-file="C:\xampp\mysql\bin\my.ini" --innodb-use-native-aio=0
    timeout /t 3 /nobreak >nul
)

REM Tu dong tao va nap database nsoz neu chua co bang users
"C:\xampp\mysql\bin\mysql.exe" -u root -e "CREATE DATABASE IF NOT EXISTS nsoz CHARACTER SET utf8mb4;" >nul 2>&1
"C:\xampp\mysql\bin\mysql.exe" -u root nsoz -e "SELECT 1 FROM users LIMIT 1;" >nul 2>&1
if errorlevel 1 (
    echo [+] Lan dau khoi chay: Dang nap du lieu SQL\nsoz.sql vao MySQL...
    "C:\xampp\mysql\bin\mysql.exe" -u root --default-character-set=utf8mb4 nsoz < "%~dp0SQL\nsoz.sql"
    echo [OK] Da nap xong database nsoz!
)
"C:\xampp\mysql\bin\mysql.exe" -u root nsoz -e "INSERT IGNORE INTO users (id, username, password, status, activated, kichhoat, coin, luong, online, role, tongnap) VALUES (1, '1', '1', 1, 1, 1, 100000000, 100000000, 0, 1, 10000000), (2, 'admin', '1', 1, 1, 1, 100000000, 100000000, 0, 1, 10000000);" >nul 2>&1

if not exist "config.properties" copy /Y "config.properties.example" "config.properties" >nul
if not exist "logs" mkdir "logs" >nul 2>&1

REM Khoi dong Ninja Control Room (Web Admin Panel tren cong 18080) neu co Node.js
netstat -ano | findstr ":18080" | findstr "LISTENING" >NUL
if errorlevel 1 (
    if exist "D:\node.exe" (
        echo [2/3] Dang khoi dong Web Admin Panel (http://localhost:18080)...
        start "" /B "D:\node.exe" "%~dp0admin-panel\server.mjs" > "%~dp0logs\admin-panel.log" 2>&1
    )
)

IF "%RAM_MAX%"=="" SET RAM_MAX=1024m
SET "JAVA_EXE=C:\Program Files\Java\jdk-17.0.2\bin\java.exe"
if not exist "%JAVA_EXE%" SET "JAVA_EXE=%~dp0..\..\nro\jre21\jdk-21.0.13+9-jre\bin\java.exe"

:START
echo [3/3] Dang khoi dong Server Ninja School Offline (Cong 14444, Web Admin: http://localhost:18080)...
"%JAVA_EXE%" -server -XX:-OmitStackTraceInFastThrow -Dfile.encoding=UTF-8 -Dninja.headless=true -Xms256m -Xmx%RAM_MAX% -XX:+UseG1GC -jar Nso.jar
IF %ERRORLEVEL% EQU 3 (
    echo.
    echo Bao tri xong. Server tu khoi dong lai sau 5 giay...
    timeout /t 5
    GOTO START
)
PAUSE
