@echo off
rem -----------------------------------------------------------------------------
rem  jvn.bat — launch the JVN Engine Hub (Swing GUI)
rem
rem  Double-click, or run from any shell:   jvn.bat
rem  Lets you launch the editor, launcher, runtime, build/test the workspace, or
rem  pull-rebase the repository — without typing jvnw commands.
rem -----------------------------------------------------------------------------
setlocal EnableExtensions

for %%I in ("%~dp0.") do set "SCRIPT_DIR=%%~sI\"
set "GRADLEW=%SCRIPT_DIR%gradlew.bat"

if not exist "%GRADLEW%" (
  echo [jvn.bat] error: gradlew.bat not found next to this script. 1>&2
  exit /b 1
)

rem Run the hub via Gradle so classpath + toolchain are handled for us, in a
rem hidden window. Don't use "start gradlew.bat": it runs batch files with
rem cmd /K, which leaves the window open after the hub closes.
rem SCRIPT_DIR is a short path to avoid Unicode path issues with Gradle.
set "JVN_HUB_START=%SCRIPT_DIR%scripts\start-app.ps1"
echo Starting the JVN Engine Hub. The first start after an update takes longer.
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "Start-Process -WindowStyle Hidden -FilePath powershell.exe -ArgumentList ('-NoProfile -ExecutionPolicy Bypass -File ' + [char]34 + $env:JVN_HUB_START + [char]34)"
if errorlevel 1 (
  echo [jvn.bat] error: the hub could not be started. 1>&2
  exit /b 1
)

rem Hubs from before this change restart with "start jvn.bat", which also uses
rem cmd /K. Close that window, but never one in which the user typed a command.
setlocal EnableDelayedExpansion
set "HOST=!CMDCMDLINE!"
if not "!HOST:/K =!"=="!HOST!" if not "!HOST:jvn.bat=!"=="!HOST!" exit 0
exit /b 0
