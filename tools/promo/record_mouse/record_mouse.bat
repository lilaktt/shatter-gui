@echo off
cd /d "%~dp0"
py -3 record_mouse.py %*
pause
