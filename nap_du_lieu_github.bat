@echo off
rem Nap SQL\nsoz.sql.enc (tai tu GitHub) de len database may nay. Tat server truoc, can backup.key dung mat khau.
cd /d "%~dp0"
git pull
"C:\Program Files\Java\jdk-17.0.2\bin\java.exe" -cp Nso.jar Exe_Z.server.SqlBackup import
pause
