@echo off
setlocal
set "ROOT=%~dp0"
pushd "%ROOT%"

if not exist ".env" (
    copy ".env.example" ".env" >nul
    echo Created .env from .env.example. Replace JWT_SECRET before using this outside local development.
)

start "Gather API" /D "%ROOT%backend" cmd /k "mvnw.cmd -Dspring-boot.run.profiles=local spring-boot:run"
set /a WAIT=0
:wait_for_api
curl --silent --fail http://127.0.0.1:8080/api/health >nul
if not errorlevel 1 goto start_frontend
set /a WAIT+=1
if %WAIT% geq 240 goto api_failed
timeout /t 1 /nobreak >nul
goto wait_for_api

:start_frontend
start "Gather Web" /D "%ROOT%frontend" cmd /k "if not exist node_modules npm install && npm run dev -- --host 127.0.0.1"
timeout /t 5 /nobreak >nul
start "" "http://127.0.0.1:5173"
popd
exit /b 0

:api_failed
echo The API did not become ready. Check the Gather API window for its startup error.
popd
pause
exit /b 1
