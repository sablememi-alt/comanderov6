@echo off
rem Abre el ayudante de impresion de Comandero MR (deje la ventana abierta o minimizada)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0ImprimirComandas.ps1"
pause
