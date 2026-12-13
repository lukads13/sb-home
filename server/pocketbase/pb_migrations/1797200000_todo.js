/// <reference path="../pb_data/types.d.ts" />
// To-do von SB Home: Listen (eigene oder mit dem Haushalt geteilt) und Aufgaben.
// Die Ids erzeugt das Handy selbst (15 Zeichen a-z0-9), damit es offline anlegen kann.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const angemeldet = '@request.auth.id != ""'
  const listeSichtbar = `${angemeldet} && (besitzer = @request.auth.id || geteilt = true)`

  const listen = new Collection({
    type: "base",
    name: "todo_listen",
    listRule: listeSichtbar,
    viewRule: listeSichtbar,
    // besitzer setzt der Hook in pb_hooks/todo.pb.js, falls das Handy ihn noch nicht kennt
    createRule: `${angemeldet} && (@request.body.besitzer = "" || @request.body.besitzer = @request.auth.id)`,
    // Geteilte Listen dürfen beide ändern und löschen; den Besitzer ändert niemand
    updateRule: `${listeSichtbar} && (@request.body.besitzer:isset = false || @request.body.besitzer = besitzer)`,
    deleteRule: listeSichtbar,
    fields: [
      { type: "text", name: "name", required: true, max: 200 },
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { type: "bool", name: "geteilt" },
      { type: "number", name: "reihenfolge", onlyInt: true },
    ],
  })
  app.save(listen)

  const aufgabeSichtbar = `${angemeldet} && (liste.besitzer = @request.auth.id || liste.geteilt = true)`
  const aufgaben = new Collection({
    type: "base",
    name: "todo_aufgaben",
    listRule: aufgabeSichtbar,
    viewRule: aufgabeSichtbar,
    createRule: angemeldet,
    updateRule: aufgabeSichtbar,
    deleteRule: aufgabeSichtbar,
    fields: [
      // Wird die Liste gelöscht, verschwinden ihre Aufgaben mit
      { type: "relation", name: "liste", collectionId: listen.id, maxSelect: 1, required: true, cascadeDelete: true },
      { type: "text", name: "titel", max: 500 },
      { type: "text", name: "beschreibung", max: 10000 },
      { type: "bool", name: "erledigt" },
      // Zeitpunkte als ISO-Text vom Handy (UTC), z. B. 2026-12-15T18:00:00Z
      { type: "text", name: "erledigt_am", max: 40 },
      // Tag ohne Uhrzeit, z. B. 2026-12-24
      { type: "text", name: "faellig", max: 10 },
      { type: "bool", name: "wichtig" },
      // Name des Profils: Lukas oder Juliane
      { type: "text", name: "zustaendig", max: 40 },
      { type: "json", name: "wiederholung", maxSize: 2000 },
      { type: "json", name: "schritte", maxSize: 50000 },
      // Bei der erledigten Kopie einer wiederkehrenden Aufgabe: Id des Originals
      { type: "text", name: "kopie_von", max: 15 },
      { type: "text", name: "erstellt_am", max: 40 },
    ],
    indexes: ["CREATE INDEX idx_todo_aufgaben_liste ON todo_aufgaben (liste)"],
  })
  app.save(aufgaben)
}, (app) => {
  app.delete(app.findCollectionByNameOrId("todo_aufgaben"))
  app.delete(app.findCollectionByNameOrId("todo_listen"))
})
