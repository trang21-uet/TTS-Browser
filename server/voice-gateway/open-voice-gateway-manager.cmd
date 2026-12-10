@echo off
rem Double-click to open the voice gateway manager window without a console; it also starts VieNeu, the gateway and cloudflared.
rem uvw is uv's windowless twin; it syncs dependencies, then pythonw opens the window.
cd /d "%~dp0"
where uvw >nul 2>&1
if errorlevel 1 (
    echo Khong tim thay uvw. Cai uv: https://docs.astral.sh/uv/
    pause
    exit /b 1
)
start "" uvw run --project "%~dp0." pythonw -m voice_gateway.gui --autostart
