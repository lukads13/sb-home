/// <reference path="../pb_data/types.d.ts" />
// To-do von SB Home: eigenes Feld „Erinnern“ an einer Aufgabe.
// Zeitpunkt als ISO-Text vom Handy (UTC), leer = keine Erinnerung. Die Benachrichtigung plant jedes Handy selbst.
migrate((app) => {
  const aufgaben = app.findCollectionByNameOrId("todo_aufgaben")
  aufgaben.fields.add(new TextField({ name: "erinnerung", max: 40 }))
  app.save(aufgaben)
}, (app) => {
  const aufgaben = app.findCollectionByNameOrId("todo_aufgaben")
  aufgaben.fields.removeByName("erinnerung")
  app.save(aufgaben)
})
