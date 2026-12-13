# Release-Texte

Jeder PR mit einer Änderung, die man am Handy merkt, legt hier eine Datei `neu/<branch>.txt` an
(Schrägstriche im Branch-Namen durch `-` ersetzen, z. B. `neu/feat-todo-listen.txt`).
Ein bis drei kurze Zeilen auf Deutsch, so wie sie im Update-Dialog stehen sollen.

Der Release-Lauf (nur auf „release“ des Besitzers, GitHub: Actions → Release → Run workflow) nimmt
alle Dateien, die seit dem letzten Release hier dazugekommen sind, und setzt daraus die Release-Notiz.
Die Dateien bleiben liegen; welche schon veröffentlicht sind, ergibt sich aus dem Git-Stand des
letzten Release-Tags. So muss der Release-Lauf nichts zurück nach `main` schreiben.
