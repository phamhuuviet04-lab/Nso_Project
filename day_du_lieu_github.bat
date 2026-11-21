@echo off
rem Day database NSO (ma hoa bang backup.key) len GitHub ngay. Server tu lam viec nay sau moi lan bao tri/tat server.
cd /d "%~dp0"
"C:\Program Files\Java\jdk-17.0.2\bin\java.exe" -cp Nso.jar Exe_Z.server.SqlBackup export push
pause
