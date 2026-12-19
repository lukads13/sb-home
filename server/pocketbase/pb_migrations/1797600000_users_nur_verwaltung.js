/// <reference path="../pb_data/types.d.ts" />
// Konten legt nur die Verwaltung an. Vorher durfte sich jeder, der die API erreicht, selbst
// registrieren (leere createRule). Wichtig, seit die Bibliothek auch als Web-Seite am Pi liegt.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users");
  users.createRule = null;
  app.save(users);
}, (app) => {
  const users = app.findCollectionByNameOrId("users");
  users.createRule = "";
  app.save(users);
});
