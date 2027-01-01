@echo off
setlocal
echo ============================================
echo   Compilando StreamSyncHost.exe (Windows)
echo ============================================

set "CSC=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if not exist "%CSC%" set "CSC=%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe"

if not exist "%CSC%" (
    echo [ERROR] No se encontro el compilador integrado de .NET Framework 4.x.
    pause
    exit /b 1
)

"%CSC%" /nologo /target:winexe /out:"%~dp0StreamSyncHost.exe" ^
    /reference:System.Windows.Forms.dll ^
    /reference:System.Drawing.dll ^
    /reference:System.Web.Extensions.dll ^
    "%~dp0StreamSyncHost.cs"

if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] La compilacion fallo.
    pause
    exit /b 1
)

echo.
echo [OK] StreamSyncHost.exe generado correctamente en:
echo      %~dp0StreamSyncHost.exe
echo.
pause
