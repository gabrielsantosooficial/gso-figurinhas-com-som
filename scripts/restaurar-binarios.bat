@echo off
rem Restaura os binarios .b64 no Windows (requer PowerShell).
cd /d %~dp0..
powershell -NoProfile -Command "Get-ChildItem -Recurse -Filter *.b64 | ForEach-Object { [IO.File]::WriteAllBytes($_.FullName -replace '\.b64$','', [Convert]::FromBase64String((Get-Content $_.FullName -Raw))) }"
echo Binarios restaurados.
