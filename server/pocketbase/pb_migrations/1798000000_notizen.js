/// <reference path="../pb_data/types.d.ts" />
// Notizen von SB Home, dazu Labels, die später auch andere Module nutzen können.
// Die Ids erzeugt das Handy selbst (15 Zeichen a-z0-9), damit es offline anlegen kann.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const angemeldet = '@request.auth.id != ""'
  const eigen = `${angemeldet} && besitzer = @request.auth.id`
  const sichtbar = `${angemeldet} && (besitzer = @request.auth.id || geteilt = true)`
  // besitzer setzt der Hook in pb_hooks/notizen.pb.js, falls das Handy ihn noch nicht kennt
  const anlegen = `${angemeldet} && (@request.body.besitzer = "" || @request.body.besitzer = @request.auth.id)`
  const besitzerBleibt = '(@request.body.besitzer:isset = false || @request.body.besitzer = besitzer)'
  // Teilen beenden und in den Papierkorb legen darf nur der Besitzer
  const nurBesitzer =
    '(besitzer = @request.auth.id || ((@request.body.geteilt:isset = false || @request.body.geteilt = true) && (@request.body.geloescht_am:isset = false || @request.body.geloescht_am = geloescht_am)))'

  app.save(new Collection({
    type: "base",
    name: "labels",
    listRule: sichtbar,
    viewRule: sichtbar,
    createRule: anlegen,
    updateRule: `${eigen} && ${besitzerBleibt}`,
    deleteRule: eigen,
    fields: [
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { type: "text", name: "name", required: true, max: 100 },
      { type: "bool", name: "geteilt" },
    ],
  }))

  app.save(new Collection({
    type: "base",
    name: "notizen",
    listRule: sichtbar,
    viewRule: sichtbar,
    createRule: anlegen,
    updateRule: `${sichtbar} && ${besitzerBleibt} && ${nurBesitzer}`,
    deleteRule: eigen,
    fields: [
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { type: "text", name: "titel", max: 300 },
      // Markdown
      { type: "text", name: "text", max: 400000 },
      { type: "bool", name: "geteilt" },
      { type: "bool", name: "angeheftet" },
      // Dauerhaft aufheben, eigener Bereich in der Übersicht
      { type: "bool", name: "nachschlagen" },
      // Zeitpunkte als ISO-Text vom Handy (UTC), leer = nicht gesetzt
      { type: "text", name: "archiviert_am", max: 40 },
      { type: "text", name: "geloescht_am", max: 40 },
      // Ein Merker gilt ab diesem Zeitpunkt als archiviert
      { type: "text", name: "merker_bis", max: 40 },
      { type: "text", name: "erstellt_am", max: 40 },
      { type: "text", name: "geaendert_am", max: 40 },
      // Ids aus der Sammlung labels
      { type: "json", name: "labels", maxSize: 5000 },
      { type: "text", name: "quelle_titel", max: 500 },
      { type: "text", name: "quelle_url", max: 4000 },
      // Zählt der Hook bei jeder Änderung an Titel oder Text hoch
      { type: "number", name: "fassung", onlyInt: true },
      // Zufällige Kennung des Handys, das zuletzt Titel oder Text geändert hat
      { type: "text", name: "geraet", max: 40 },
    ],
    indexes: ["CREATE INDEX idx_notizen_besitzer ON notizen (besitzer)"],
  }))
}, (app) => {
  app.delete(app.findCollectionByNameOrId("notizen"))
  app.delete(app.findCollectionByNameOrId("labels"))
})
