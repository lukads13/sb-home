/// <reference path="../pb_data/types.d.ts" />
// Sammlungen an der Pinnwand von SB Home: eine gespeicherte Suche, nie ihre Treffer. Privat, bis man sie teilt.
// Die Ids erzeugt das Handy selbst (15 Zeichen a-z0-9), damit es offline anlegen kann.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const angemeldet = '@request.auth.id != ""'
  const eigen = `${angemeldet} && besitzer = @request.auth.id`
  const sichtbar = `${angemeldet} && (besitzer = @request.auth.id || geteilt = true)`
  const besitzerBleibt = '(@request.body.besitzer:isset = false || @request.body.besitzer = besitzer)'
  // Teilen beenden darf nur, wem die Sammlung gehört
  const teilen = '(besitzer = @request.auth.id || @request.body.geteilt:isset = false || @request.body.geteilt = true)'
  app.save(new Collection({
    type: "base",
    name: "sammlungen",
    listRule: sichtbar,
    viewRule: sichtbar,
    // besitzer setzt der Hook in pb_hooks/pinnwand.pb.js
    createRule: `${angemeldet} && (@request.body.besitzer = "" || @request.body.besitzer = @request.auth.id)`,
    updateRule: `${sichtbar} && ${besitzerBleibt} && ${teilen}`,
    deleteRule: eigen,
    fields: [
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      { type: "text", name: "name", required: true, max: 100 },
      { type: "text", name: "frage", required: true, max: 200 },
      { type: "bool", name: "geteilt" },
      // Herausgenommene Treffer als „modul/eintrag“
      { type: "json", name: "aus", maxSize: 100000 },
      { type: "text", name: "angelegt", max: 40 },
    ],
  }))
}, (app) => {
  app.delete(app.findCollectionByNameOrId("sammlungen"))
})
