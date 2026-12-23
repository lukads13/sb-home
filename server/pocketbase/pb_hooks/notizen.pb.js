/// <reference path="../pb_data/types.d.ts" />
// Notizen von SB Home

// Was offline vor dem ersten Abgleich entstand, kennt seinen Besitzer noch nicht.
onRecordCreateRequest((e) => {
  if (!e.record.get("besitzer") && e.auth) {
    e.record.set("besitzer", e.auth.id)
  }
  if (e.record.collection().name === "notizen") {
    e.record.set("fassung", 1)
  }
  e.next()
}, "notizen", "labels")

// Haben zwei Handys dieselbe Notiz geändert, geht kein Text still verloren: Das Handy schickt mit,
// von welcher Fassung es ausging (basis). Hat inzwischen ein anderes Gerät geschrieben, bleibt dessen
// Fassung als zweite Notiz „… (andere Fassung)“ liegen, und die neue wird gespeichert.
onRecordUpdateRequest((e) => {
  const alt = e.record.original()
  const neu = e.record
  const geaendert = alt.getString("text") !== neu.getString("text") || alt.getString("titel") !== neu.getString("titel")
  neu.set("fassung", alt.getInt("fassung") + (geaendert ? 1 : 0))
  if (!geaendert) {
    neu.set("geraet", alt.getString("geraet"))
    e.next()
    return
  }
  const body = e.requestInfo().body
  const basis = body["basis"]
  const fremd = alt.getString("geraet") !== neu.getString("geraet")
  const konflikt = basis !== undefined && Number(basis) !== alt.getInt("fassung") && fremd
  const altHatInhalt = (alt.getString("text") + alt.getString("titel")).trim() !== ""
  if (!konflikt || !altHatInhalt) {
    e.next()
    return
  }
  // Kopie und Änderung gelingen zusammen oder gar nicht
  const app = e.app
  app.runInTransaction((tx) => {
    const kopie = new Record(tx.findCollectionByNameOrId("notizen"))
    for (const f of ["besitzer", "text", "geteilt", "nachschlagen", "labels", "erstellt_am", "geaendert_am", "quelle_titel", "quelle_url", "geraet"]) {
      kopie.set(f, alt.get(f))
    }
    const name = alt.getString("titel").trim() || "Notiz"
    kopie.set("titel", name.slice(0, 280) + " (andere Fassung)")
    kopie.set("fassung", 1)
    tx.save(kopie)
    e.app = tx
    e.next()
  })
  e.app = app
}, "notizen")

// Jede Nacht um 3:40: Papierkorb nach 30 Tagen leeren.
cronAdd("notizen_papierkorb", "40 3 * * *", () => {
  const grenze = new Date(Date.now() - 30 * 86400000).toISOString()
  const alt = $app.findRecordsByFilter("notizen", "geloescht_am != '' && geloescht_am < {:g}", "", 0, 0, { g: grenze })
  for (const r of alt) {
    $app.delete(r)
  }
})
