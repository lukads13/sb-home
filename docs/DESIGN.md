# Design von SB Home

Zwei Teile: Die **Prinzipien** gelten für jedes Modul und jede Änderung, egal wie die App aussieht.
Das **Konzept Heft** legt fest, wo etwas sitzt und wie es aussieht (Entscheidung von Lukas, 25.12.2026).

- Prinzipien zum Kommentieren: https://claude.ai/artifact/1n55n6CKLLu4a6EU9iLGpd
- Klickbarer Prototyp, Reiter „Heft“: https://claude.ai/artifact/LvHymD7VsgDJaY8fRKqMiv

## Die zwölf Prinzipien

Widersprechen sich zwei, gewinnt das mit der kleineren Nummer: Klarheit vor Einheitlichkeit vor Platz.
Zahlen sind Richtwerte, keine harten Grenzen.

### 1. Klar und sofort nützlich
Jede Seite ist ohne Erklärung verständlich, und man sieht gleich, was sie einem bringt.
- Kurze Sätze, Du-Form, keine Technikwörter wie „Abgleich“ oder „Sync“.
- Schrift ab 14 sp, Tippflächen ab 48 dp, lesbar auch bei großer Systemschrift.
- Ein leerer Bereich sagt, wie man anfängt.
- Alle nutzen dieselbe App mit derselben Bedienung. Es gibt keine eigene Fassung und keinen eigenen Einstieg für einzelne Personen.

*Prüffrage: Kommt jemand, dem vor allem Bedienbarkeit und Nutzen wichtig sind, ohne Nachfragen zurecht und möchte die Seite wieder öffnen?*

### 2. Gleicher Rahmen, freie Bühne
Wer ein Modul kennt, kennt alle. Nur seinen Inhalt gestaltet das Modul selbst.
- Name, Suche, Einstellungen und Ansichten sitzen immer an derselben Stelle.
- Ein Modul hat so wenige Ansichten wie sinnvoll, meist zwei oder drei. Ein eigenes Menü ist erlaubt, solange es dem Bedienkonzept folgt und einfach bleibt. Eine eigene Leiste unten gibt es nur, wenn das Konzept sie vorsieht.
- Gemeinsame Bausteine zuerst: Zeile, Blatt, Schalter, Hinweis. Was nur ein Modul braucht, bleibt in seiner Bühne.

*Prüffrage: Findet man sich zurecht, wenn man bisher nur ein anderes Modul benutzt hat?*

### 3. Inhalt vor Rahmen
Der Platz gehört Terminen, Aufgaben und Notizen, nicht der Bedienung.
- Alles, was dauerhaft zur Bedienung dasteht, bleibt schmal, als Richtwert zusammen unter einem Drittel der Bildschirmhöhe.
- Eine Seite hat eine Hauptaufgabe. Seltenes liegt eine Ebene tiefer.

*Prüffrage: Was könnte man weglassen, ohne dass es jemand vermisst?*

### 4. Schnell hin, sicher zurück
Jedes Modul ist von überall mit höchstens zwei Tipps erreichbar.
- Zurück führt immer dorthin, wo man vorher war, auch nach einem Sprung in ein anderes Modul.
- Wischgesten sind eine Abkürzung, nie der einzige Weg.

*Prüffrage: Kommt man mit einem Daumen hin und wieder zurück?*

### 5. Neu ist überall Neu
Eintragen beginnt überall an derselben Stelle und gleich mit dem Text.
- Pflicht ist nur der Text. Datum, Liste oder Label kann man später ergänzen.
- Die App schlägt vor, wohin etwas gehört, und zeigt vor dem Speichern, was sie verstanden hat.
- Liste, Tag oder Kalender sind vorgeschlagen und gleich dort änderbar. Eine eigene Nachfrage gibt es nicht.
- Wer schon in einem Modul ist, sieht nur dessen Angaben und muss das Modul nicht wählen.

*Prüffrage: Ist ein Eintrag in fünf Sekunden gespeichert?*

### 6. Nichts steht allein
Jeder Eintrag lässt sich mit Einträgen anderer Module verbinden.
- „Hängt zusammen mit“ und „Daraus machen“ funktionieren überall gleich. Sie müssen nicht immer so dastehen: Ein Symbol, ein Vorschlag oder ein Link im Text reicht, wenn klar ist, was passiert.
- Jeder Eintrag hat eine eigene Adresse, damit andere Module, Suche und Benachrichtigungen direkt zu ihm springen.
- Module kennen einander nicht. Sie reden nur über gemeinsame Verträge in core.

*Prüffrage: Funktioniert das Modul auch, wenn ein anderes fehlt?*

### 7. Heute lädt ein: knapp und alles auf einen Blick
Heute zeigt den ganzen Tag auf einen Blick und macht Lust, abzuspringen und zurückzukehren.
- Alles, was dort steht, ist ein Absprung: Ein Tipp öffnet den Eintrag, Zurück führt wieder zu Heute.
- Heute gehört dem Tag. Was nicht an einem Tag hängt, etwa Angefangenes oder eine Notiz zum Wiederfinden, hat einen eigenen festen Ort (im Heft die Pinnwand).
- Je Modul steht nur das Wichtigste da, etwa fünf Einträge. Der Rest ist einen Tipp entfernt.
- Jedes Modul lässt sich auf Heute abschalten.

*Prüffrage: Öffnet man Heute gern, auch wenn nichts zu erledigen ist?*

### 8. Gute Vorgaben statt vieler Einstellungen
Ein Modul funktioniert gut, ohne dass man etwas einstellt.
- Einstellungen gelten für das Modul, in dem man sie öffnet. Auf Heute sind es die globalen, etwa Theme, Module und Konto. Der Zugang sitzt auf jeder Seite an derselben Stelle, das Bedienkonzept legt sie fest.
- Die Zahl eigener Punkte ist frei. Jeder braucht einen klaren Nutzen, und das Modul handelt von selbst sinnvoll.

*Prüffrage: Braucht es den Schalter, oder können wir uns entscheiden?*

### 9. Farbe hilft, erklärt aber nie allein
Jedes Modul hat seine Farbe, erkennbar bleibt es trotzdem immer an Symbol oder Name.
- Farben kommen nur aus dem gewählten Theme, nie fest aus dem Modul.
- Text hat mindestens 4,5:1 Kontrast, in jedem Theme.
- Ein Theme kommt ganz ohne Farbe aus. Es ist wählbar wie jedes andere und zugleich der Test für dieses Prinzip.

*Prüffrage: Versteht man die Seite auch in Schwarz-Weiß?*

### 10. Rückgängig statt Rückfrage
Alltägliches passiert sofort und lässt sich zurücknehmen.
- Nach Abhaken, Verschieben und Archivieren erscheint kurz „Rückgängig“.
- Eine Rückfrage kommt nur, wenn etwas endgültig verschwindet.

*Prüffrage: Kann man einen Fehltipp ungeschehen machen?*

### 11. Ohne Netz, ohne Unruhe
Lesen, Eintragen und Abhaken gehen auch, wenn der Heimserver nicht erreichbar ist.
- Höchstens ein schmaler Hinweis sagt „offline“. Was im Hintergrund läuft, bleibt unsichtbar.
- Benachrichtigungen kommen nur für Dinge, die man selbst eingestellt hat.
- Kein Modul arbeitet auf Kosten des Akkus.

*Prüffrage: Was passiert im Flugmodus?*

### 12. Privat, bis man teilt
Ein neuer Eintrag ist privat, außer er entsteht in einer geteilten Liste oder einem geteilten Kalender.
- Geteiltes ist immer als geteilt erkennbar, und Teilen braucht höchstens zwei Tipps.
- Schon vor dem Speichern ist zu sehen, ob andere den Eintrag sehen werden.
- Module, Reihenfolge und Theme gelten je Person, wo das Konzept sie einstellbar macht. Was eine Person ändert, ändert nichts bei der anderen.

*Prüffrage: Sieht jede Person genau das, was sie sehen soll?*

## Was jedes Modul mitbringt

Ein neues Modul ist erst fertig, wenn alle Punkte erfüllt sind. „Verknüpfbar und umwandelbar“ fehlt noch in allen Modulen (Paket B der Notizen in `IDEEN.md`).

| Baustein | Anforderung | Prinzip |
|---|---|---|
| Auftritt | Name, Symbol und eine Farbe in jedem Theme | 9 |
| Kurzer Stand | ein kurzer Satz wie „3 offen für heute“, dazu die Zahl allein | 3 |
| Ansichten | so wenige wie sinnvoll, die erste ist die nützlichste | 2 |
| Leerer Zustand | ein Satz und ein Weg zum ersten Eintrag | 1 |
| Neu | ein Eintragstyp, der nur Text braucht | 5 |
| Eintrag | direkt aufrufbar, verknüpfbar und umwandelbar | 6 |
| Suche | liefert Treffer für die gemeinsame Suche | 6 |
| Heute | Einträge für heute | 7 |
| Einstellungen | nur die eigenen des Moduls, an der gemeinsamen Stelle, jeder Punkt mit klarem Nutzen | 8 |
| Offline | Lesen und Ändern ohne Heimserver | 11 |

## Regeln für Änderungen

- Ein neuer gemeinsamer Baustein entsteht nur in core und nur, wenn ihn mindestens zwei Module brauchen.
- Gewohntes bleibt an seinem Platz. Wandert doch etwas, steht es im Update-Text.
- Eine Ausnahme von einem Prinzip wird im Pull Request begründet und braucht Lukas’ OK.
- Passt ein Prinzip mehrmals nicht, wird das Prinzip geändert und nicht ständig umgangen.

Checkliste je Änderung:
- Betroffene Prinzipien sind im Pull Request genannt.
- In jedem Theme angesehen, neue Seiten auch mit großer Systemschrift.
- Für beide Personen durchgespielt, auch wenn andere Module fehlen.
- Leerer Zustand, Flugmodus und „Rückgängig“ ausprobiert.
- Sprünge zu anderen Modulen und zurück ausprobiert.

## Das Konzept Heft

Hat Entwurf D abgelöst. Der Umbau ist seit dem 25.12.2026 in `main` (PR 59 bis 65) und kommt mit dem nächsten Release auf die Handys.
Die Web-App (`web/home`) folgt demselben Konzept.

- **Blatt und Laschen:** Der Inhalt liegt auf einem Blatt. Rechts daneben ein schmaler farbiger Streifen (48 dp) mit einer Lasche je Modul, nur Symbole. Heute und Pinnwand stehen oben, darunter die Module. Die aktive Lasche geht ins Blatt über. Mit einem Pfeil klappen die Laschen ein, das Blatt füllt dann die ganze Breite.
- **Feste Plätze:** Suche und Einstellungen oben im Streifen, „Neu“ immer unten rechts.
- **Kopf:** großer Name auf dem Blatt, daneben der kurze Stand des Moduls (antippbar), darunter die Ansichten als Reiter.
- **Heute:** nur der Tag. Termine nach Uhrzeit mit Sonne für jetzt, Aufgaben unter „Wann es passt“, dann „Morgen“.
- **Pinnwand:** was länger gilt als einen Tag. Tage bis zu einem Fest, Aufgaben ohne Datum („Irgendwann“), Angefangenes, angeheftete Notizen, Bilder und Artikel, Suchen als Sammlung. Was ein Datum für heute hat, steht auf Heute. „An die Pinnwand“ gibt es auf jeder Eintragsseite.
- **Lesen:** eigene Seite über die ganze Breite, beim Lesen bleibt nur der Fortschritt.
- **Stimmung:** verspielt, aber ruhig. Sticker beim Abhaken (abschaltbar), keine Schrift, die wie Handschrift aussieht.
