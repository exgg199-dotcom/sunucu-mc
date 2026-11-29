@echo off
chcp 65001 >nul
title SUNUCU - Minecraft
echo Sunucu hazirlaniyor, ilk acilis birkac dakika surebilir...
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0windows\baslat.ps1"
pause
