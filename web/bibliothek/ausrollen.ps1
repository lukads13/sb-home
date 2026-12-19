# Kopiert die Bibliothek-Web-App auf den Heimserver. Aufruf am PC aus dem Repo-Ordner:
#   .\web\bibliothek\ausrollen.ps1
# Braucht den SSH-Zugang "heimserver" (wie für die übrigen Pi-Arbeiten).
$ErrorActionPreference = 'Stop'
$ziel = '/srv/apps/pocketbase-public/bibliothek'
$dateien = 'index.html', 'style.css', 'app.js', 'logik.js', 'heimserver.js', 'icon.svg' |
  ForEach-Object { Join-Path $PSScriptRoot $_ }
ssh heimserver "mkdir -p $ziel"
scp @dateien "heimserver:$ziel/"
Write-Host 'Fertig: https://heimserver.tail424033.ts.net:8004/bibliothek/'
