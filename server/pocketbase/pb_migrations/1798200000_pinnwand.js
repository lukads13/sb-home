/// <reference path="../pb_data/types.d.ts" />
// Pinnwand von SB Home: nur Verweise (Modul und Id des Eintrags), nie Inhalte. Beide im Haushalt teilen sich
// die Verweise; das Handy zeigt davon nur, was die Person auch sonst sehen darf.
// Die Ids erzeugt das Handy selbst (15 Zeichen a-z0-9), damit es offline anlegen kann.
migrate((app) => {
  const angemeldet = '@request.auth.id != ""'
  app.save(new Collection({
    type: "base",
    name: "pinnwand",
    listRule: angemeldet,
    viewRule: angemeldet,
    createRule: angemeldet,
    updateRule: angemeldet,
    deleteRule: angemeldet,
    fields: [
      { type: "text", name: "modul", required: true, max: 40 },
      { type: "text", name: "eintrag", required: true, max: 400 },
      // Zeitpunkt als ISO-Text vom Handy (UTC)
      { type: "text", name: "angelegt", max: 40 },
    ],
    // Derselbe Eintrag hängt nur einmal, auch wenn ihn beide anheften
    indexes: ["CREATE UNIQUE INDEX idx_pinnwand_eintrag ON pinnwand (modul, eintrag)"],
  }))
}, (app) => {
  app.delete(app.findCollectionByNameOrId("pinnwand"))
})
