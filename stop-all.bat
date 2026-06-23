@echo off
setlocal EnableDelayedExpansion

set "ROOT=%~dp0"
set "ROOT=%ROOT:~0,-1%"
set "PIDS=%ROOT%\.pids"

if not exist "%PIDS%" (
    echo [INFO]  No .pids directory found. Nothing to stop.
    goto :done
)

for %%F in ("%PIDS%\*.pid") do (
    set "_pidfile=%%F"
    set "_name=%%~nF"
    set /p "_pid="<"%%F"

    :: Check if process is still alive
    tasklist /FI "PID eq !_pid!" 2>nul | findstr /I "!_pid!" >nul
    if not errorlevel 1 (
        echo [STOP]  Stopping !_name! (PID !_pid!)...
        taskkill /PID !_pid! /F >nul 2>&1
        if errorlevel 1 (
            echo [ERROR] Failed to stop !_name! (PID !_pid!).
        )
    ) else (
        echo [INFO]  !_name! (PID !_pid!) was already stopped.
    )

    del /f /q "%%F"
)

:done
echo [DONE]  All services stopped.
endlocal
