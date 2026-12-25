# PocketBase am Heimserver: Dateien für SB Home

Migrationen und Hooks, die eine App-Funktion am Pi braucht. Sie werden nicht automatisch verteilt:
Nach dem OK des Besitzers kopiert eine Wartungssitzung sie in die Ordner `pb_migrations` und `pb_hooks`
der PocketBase am Pi und startet den Container neu. PocketBase führt neue Migrationen beim Start aus.

| Datei | Wofür |
| --- | --- |
| `pb_migrations/1797200000_todo.js` | Sammlungen `todo_listen` und `todo_aufgaben` mit Rechten (eigene und geteilte Listen) |
| `pb_migrations/1797300000_todo_mein_tag.js` | Sammlung `todo_mein_tag`: Mein Tag pro Person, auch in geteilten Listen |
| `pb_migrations/1797500000_todo_erinnerung.js` | Feld `erinnerung` an `todo_aufgaben` (Zeitpunkt für „Erinnern“) |
| `pb_migrations/1797600000_users_nur_verwaltung.js` | Konten legt nur die Verwaltung an (keine Selbst-Registrierung) |
| `pb_migrations/1798000000_notizen.js` | Sammlungen `labels` und `notizen` mit Rechten (privat oder geteilt; Teilen beenden und Löschen nur durch den Besitzer) |
| `pb_migrations/1798200000_pinnwand.js` | Sammlung `pinnwand`: gemeinsame Verweise auf angeheftete Einträge, ohne Inhalte |
| `pb_migrations/1798210000_sammlungen.js` | Sammlung `sammlungen`: gespeicherte Suchen an der Pinnwand, privat oder geteilt |
| `pb_hooks/pinnwand.pb.js` | Besitzer einer offline angelegten Sammlung setzen |
| `pb_hooks/notizen.pb.js` | Besitzer setzen, bei gleichzeitiger Änderung die ältere Fassung als „… (andere Fassung)“ aufheben, Papierkorb nach 30 Tagen leeren |
| `pb_hooks/todo.pb.js` | Besitzer einer offline angelegten Liste bzw. eines Mein-Tag-Eintrags setzen, nächtliches Aufräumen erledigter Aufgaben und alter Mein-Tag-Einträge |

Prüfen nach dem Einspielen: mit beiden Profilen anmelden; eine eigene Liste von Lukas darf Juliane nicht sehen,
eine geteilte schon. Einträge in `todo_mein_tag` sieht nur, wer sie angelegt hat.

Die Migrationen `1798000000_notizen.js`, `1798200000_pinnwand.js` und `1798210000_sammlungen.js` müssen am Pi sein,
bevor eine App mit Notizen bzw. Pinnwand auf ein Handy kommt:
Fehlt eine Sammlung, bricht der gemeinsame Abgleich ab, und zwar für alle Module.
