@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\iniciar-teste-local.ps1"
echo.
if errorlevel 1 echo Verifique o erro acima antes de tentar novamente.
pause
