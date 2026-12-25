/// <reference path="../pb_data/types.d.ts" />
// Google Kalender für die Web-App. Der Heimserver meldet sich bei Google an und reicht die Termine weiter,
// der Browser sieht den Zugang nie. Jeder Handler läuft für sich, darum liegt die Arbeit in google_kalender.js.

routerAdd("GET", "/api/kalender/liste", (e) => require(`${__hooks}/google_kalender.js`).liste(e), $apis.requireAuth("users"))
routerAdd("GET", "/api/kalender/termine", (e) => require(`${__hooks}/google_kalender.js`).termine(e), $apis.requireAuth("users"))
routerAdd("POST", "/api/kalender/termin", (e) => require(`${__hooks}/google_kalender.js`).anlegen(e), $apis.requireAuth("users"))
routerAdd("PATCH", "/api/kalender/termin", (e) => require(`${__hooks}/google_kalender.js`).aendern(e), $apis.requireAuth("users"))
routerAdd("DELETE", "/api/kalender/termin", (e) => require(`${__hooks}/google_kalender.js`).loeschen(e), $apis.requireAuth("users"))
routerAdd("POST", "/api/kalender/verbinden", (e) => require(`${__hooks}/google_kalender.js`).verbinden(e), $apis.requireAuth("users"))
routerAdd("DELETE", "/api/kalender/verbindung", (e) => require(`${__hooks}/google_kalender.js`).trennen(e), $apis.requireAuth("users"))
// Hierher schickt Google den Browser zurück, ohne Anmeldung am Heimserver: Es gilt nur, was verbinden() begonnen hat.
routerAdd("GET", "/api/kalender/zurueck", (e) => require(`${__hooks}/google_kalender.js`).zurueck(e))
