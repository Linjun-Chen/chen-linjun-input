@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "NoDefaultCurrentDirectoryInExePath=1"
title Suishen Input
where.exe /q py.exe
if not errorlevel 1 (
  py.exe -3 -I -B -X utf8 -u "%~dp0get_suishen.py" --menu
  goto finish
)
where.exe /q python.exe
if not errorlevel 1 (
  python.exe -I -B -X utf8 -u "%~dp0get_suishen.py" --menu
  goto finish
)
echo Get Python 3.9 or later from https://www.python.org/downloads/
pause
exit /b 1
:finish
set "status=%errorlevel%"
if not "%status%"=="0" echo If needed, install Python 3.9+ and GitHub CLI. Then run gh auth login.
pause
exit /b %status%
