@echo off
rem Updates SK1.png - SK6.png in the "screenshots" folder.
rem Requires: an Android 8+ PHONE CONNECTED OVER ADB (USB or Wi-Fi, "adb devices" must list it) and Python 3.9+.
rem
rem A separate demo app (com.diemonic.discat.demo) with invented data is built, installed next to the real one, photographed and
rem uninstalled. The installed Discat, its data and the phone's settings are not touched; nothing stays on the phone.
rem
rem Usage: make-screenshots.bat [--serial <device>] [--out <folder>]
rem        --serial is needed only when several devices are connected ("adb devices" shows their names)
setlocal
set PYTHONDONTWRITEBYTECODE=1
python "%~dp0shoot.py" %*
set "CODE=%ERRORLEVEL%"
if not "%CODE%"=="0" echo Failed. Old screenshots are kept.
if "%~1"=="" pause
exit /b %CODE%
