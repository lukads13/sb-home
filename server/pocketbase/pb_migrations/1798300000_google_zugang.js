/// <reference path="../pb_data/types.d.ts" />
// Zugang zum Google Kalender je Person. Ohne Regeln: Nur die Hooks am Heimserver lesen und schreiben hier,
// weder Browser noch App kommen heran. Geheimes liegt verschlüsselt (Schlüssel in SBHOME_SCHLUESSEL).
migrate((app) => {
  const users = app.findCollectionByNameOrId("users")
  app.save(new Collection({
    type: "base",
    name: "google_zugang",
    fields: [
      { type: "relation", name: "besitzer", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: true },
      { type: "text", name: "client_id", required: true, max: 300 },
      { type: "text", name: "client_geheimnis", required: true, max: 2000, hidden: true },
      // Leer, sobald Google die Anmeldung beendet hat; dann muss sich die Person neu verbinden
      { type: "text", name: "auffrischen", max: 4000, hidden: true },
    ],
    indexes: ["CREATE UNIQUE INDEX idx_google_zugang_besitzer ON google_zugang (besitzer)"],
  }))
}, (app) => {
  app.delete(app.findCollectionByNameOrId("google_zugang"))
})
