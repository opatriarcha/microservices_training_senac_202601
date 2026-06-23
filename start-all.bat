@echo off
setlocal EnableDelayedExpansion

set "ROOT=%~dp0"
set "ROOT=%ROOT:~0,-1%"
set "LOGS=%ROOT%\.logs"
set "PIDS=%ROOT%\.pids"

if not exist "%LOGS%" mkdir "%LOGS%"
if not exist "%PIDS%" mkdir "%PIDS%"

:: ── helpers ────────────────────────────────────────────────────────────────
:log
echo [START] %~1
goto :eof

:warn
echo [WAIT]  %~1
goto :eof

:err
echo [ERROR] %~1
goto :eof

:: ── build ──────────────────────────────────────────────────────────────────
echo [START] Building all modules...
cd /d "%ROOT%"
call mvn clean package -DskipTests -q
if errorlevel 1 (
    echo [ERROR] Maven build failed.
    exit /b 1
)
echo [START] Build complete.

:: ── start_service ──────────────────────────────────────────────────────────
:: Usage: call :start_service <name> <jar> <port>
goto :after_functions

:start_service
    set "_name=%~1"
    set "_jar=%~2"
    set "_port=%~3"
    echo [START] Starting %_name% on port %_port%...
    start /b "" javaw -jar "%_jar%" > "%LOGS%\%_name%.log" 2>&1
    :: Capture PID of the last background process via WMIC
    for /f "tokens=2" %%P in ('wmic process where "commandline like '%%javaw%%' and commandline like '%%%_jar%%%'" get processid /value 2^>nul ^| findstr "="') do (
        set "_pid=%%P"
    )
    :: Fallback: use PowerShell if WMIC gave nothing
    if not defined _pid (
        for /f %%P in ('powershell -NoProfile -Command "(Get-Process javaw | Where-Object { $_.CommandLine -like '*%_jar%*' } | Select-Object -Last 1).Id"') do set "_pid=%%P"
    )
    echo !_pid!> "%PIDS%\%_name%.pid"
    echo [START] %_name% started (PID !_pid!) — logs: %LOGS%\%_name%.log
    goto :eof

:: ── wait_for_health ────────────────────────────────────────────────────────
:wait_for_health
    set "_name=%~1"
    set "_url=%~2"
    set /a "_retries=%~3"
    if %_retries%==0 set /a "_retries=30"
    echo [WAIT]  Waiting for %_name% at %_url% ...
    set /a "_i=0"
    :health_loop
        if %_i% geq %_retries% (
            echo [ERROR] %_name% did not start after %_retries% attempts.
            exit /b 1
        )
        curl -sf "%_url%" >nul 2>&1
        if not errorlevel 1 (
            echo [START] %_name% is UP
            goto :eof
        )
        timeout /t 2 /nobreak >nul
        set /a "_i+=1"
    goto :health_loop

:after_functions

:: ── config-server ──────────────────────────────────────────────────────────
call :start_service config-server ^
    "%ROOT%\config-server\target\config-server-1.0.0-SNAPSHOT.jar" 8888
call :wait_for_health config-server "http://localhost:8888/actuator/health" 30

:: ── eureka-server ──────────────────────────────────────────────────────────
call :start_service eureka-server ^
    "%ROOT%\eureka-server\target\eureka-server-1.0.0-SNAPSHOT.jar" 8761
call :wait_for_health eureka-server "http://localhost:8761/actuator/health" 30

:: ── student-service ────────────────────────────────────────────────────────
call :start_service student-service ^
    "%ROOT%\student-service\target\student-service-1.0.0-SNAPSHOT.jar" 8081
call :wait_for_health student-service "http://localhost:8081/actuator/health" 30

:: ── course-service ─────────────────────────────────────────────────────────
call :start_service course-service ^
    "%ROOT%\course-service\target\course-service-1.0.0-SNAPSHOT.jar" 8082
call :wait_for_health course-service "http://localhost:8082/actuator/health" 30

:: ── api-gateway ────────────────────────────────────────────────────────────
call :start_service api-gateway ^
    "%ROOT%\api-gateway\target\api-gateway-1.0.0-SNAPSHOT.jar" 8080
call :wait_for_health api-gateway "http://localhost:8080/actuator/health" 30

echo.
echo [START] All services are running!
echo.
echo   Eureka Dashboard : http://localhost:8761
echo   Config Server    : http://localhost:8888
echo   API Gateway      : http://localhost:8080
echo   Student Service  : http://localhost:8081/students
echo   Course Service   : http://localhost:8082/courses
echo.
echo   Run stop-all.bat to stop everything.
echo.
endlocal
