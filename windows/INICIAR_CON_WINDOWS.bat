@echo off
rem Ejecutelo UNA vez, despues de elegir la impresora con IMPRIMIR_COMANDAS.bat.
rem Hace que el ayudante se abra solo (minimizado) al iniciar Windows.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0ImprimirComandas.ps1" -InstalarInicio
pause
