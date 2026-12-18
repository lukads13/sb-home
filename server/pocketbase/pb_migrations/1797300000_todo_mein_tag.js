/// <reference path="../pb_data/types.d.ts" />
// To-do von SB Home: „Mein Tag“ ist pro Person, auch bei Aufgaben in geteilten Listen.
// Ein Eintrag sagt: Diese Person hat die Aufgabe an diesem Tag in Mein Tag geholt.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  const aufgaben = app.findCollectionByNameOrId("todo_aufgaben")
  const angemeldet = '@request.auth.id != ""'
  const eigen = `${angemeldet} && besitzer = @request.auth.id`

  const meinTag = new Collection({
    type: "base",
    name: "todo_mein_tag",
    listRule: eigen,
    viewRule: eigen,
    // besitzer setzt der Hook in pb_hooks/todo.pb.js, falls das Handy ihn noch nicht kennt
    createRule: `${angemeldet} && (@request.body.besitzer = "" || @request.body.besitzer = @request.auth.id)`,
    updateRule: `${eigen} && (@request.body.besitzer:isset = false || @request.body.besitzer = besitzer)`,
    deleteRule: eigen,
    fields: [
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, cascadeDelete: false },
      // Wird die Aufgabe gelöscht, verschwindet auch ihr Eintrag in Mein Tag
      { type: "relation", name: "aufgabe", collectionId: aufgaben.id, maxSelect: 1, required: true, cascadeDelete: true },
      // Tag ohne Uhrzeit, z. B. 2026-12-18
      { type: "text", name: "tag", max: 10 },
      // Zeitpunkt als ISO-Text vom Handy (UTC), für die Sortierung „Zu Mein Tag hinzugefügt“
      { type: "text", name: "hinzugefuegt", max: 40 },
    ],
    indexes: ["CREATE INDEX idx_todo_mein_tag_besitzer ON todo_mein_tag (besitzer)"],
  })
  app.save(meinTag)
}, (app) => {
  app.delete(app.findCollectionByNameOrId("todo_mein_tag"))
})
