# Kopiert die Web-App auf den Heimserver. Aufruf am PC aus dem Repo-Ordner:
#   .\web\home\ausrollen.ps1
# Braucht den SSH-Zugang "heimserver" (wie für die übrigen Pi-Arbeiten).
$ErrorActionPreference = 'Stop'
$ziel = '/srv/apps/web-home'
$teile = 'index.html', 'style.css', 'icon.svg', 'manifest.webmanifest', 'sw.js', 'js', 'editor', 'schrift' |
  ForEach-Object { Join-Path $PSScriptRoot $_ }
ssh heimserver "mkdir -p $ziel"
if ($LASTEXITCODE) { throw 'Der Heimserver ist nicht erreichbar.' }
scp -r @teile "heimserver:$ziel/"
if ($LASTEXITCODE) { throw 'Kopieren fehlgeschlagen.' }
Write-Host 'Fertig: https://heimserver.tail424033.ts.net/home/'
