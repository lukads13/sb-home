# PocketBase am Heimserver: Dateien für SB Home

Migrationen und Hooks, die eine App-Funktion am Pi braucht. Sie werden nicht automatisch verteilt:
Nach dem OK des Besitzers kopiert eine Wartungssitzung sie in die Ordner `pb_migrations` und `pb_hooks`
der PocketBase am Pi und startet den Container neu. PocketBase führt neue Migrationen beim Start aus.

| Datei | Wofür |
| --- | --- |
| `pb_migrations/1797200000_todo.js` | Sammlungen `todo_listen` und `todo_aufgaben` mit Rechten (eigene und geteilte Listen) |
| `pb_hooks/todo.pb.js` | Besitzer einer offline angelegten Liste setzen, nächtliches Aufräumen erledigter Aufgaben |

Prüfen nach dem Einspielen: mit beiden Profilen anmelden; eine eigene Liste von Lukas darf Juliane nicht sehen,
eine geteilte schon.
