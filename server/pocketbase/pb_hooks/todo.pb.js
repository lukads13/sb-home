/// <reference path="../pb_data/types.d.ts" />
// To-do von SB Home

// Eine Liste, die offline vor dem ersten Abgleich angelegt wurde, kennt ihren Besitzer noch nicht.
onRecordCreateRequest((e) => {
  if (!e.record.get("besitzer") && e.auth) {
    e.record.set("besitzer", e.auth.id)
  }
  e.next()
}, "todo_listen")

// Dasselbe für Einträge in „Mein Tag“.
onRecordCreateRequest((e) => {
  if (!e.record.get("besitzer") && e.auth) {
    e.record.set("besitzer", e.auth.id)
  }
  e.next()
}, "todo_mein_tag")

// Jede Nacht um 3:30 aufräumen: erledigte Kopien wiederkehrender Aufgaben nach 30 Tagen,
// andere erledigte Aufgaben nach 180 Tagen (entschieden von Lukas am 13.12.2026).
cronAdd("todo_aufraeumen", "30 3 * * *", () => {
  const vor = (tage) => new Date(Date.now() - tage * 86400000).toISOString()
  const alt = $app.findRecordsByFilter(
    "todo_aufgaben",
    "erledigt = true && erledigt_am != '' && ((kopie_von != '' && erledigt_am < {:t30}) || (kopie_von = '' && erledigt_am < {:t180}))",
    "",
    0,
    0,
    { t30: vor(30), t180: vor(180) },
  )
  for (const r of alt) {
    $app.delete(r)
  }
})

// Einträge in „Mein Tag“ braucht nach einer Woche niemand mehr (die App zeigt nur heute und gestern).
cronAdd("todo_mein_tag_aufraeumen", "35 3 * * *", () => {
  const grenze = new Date(Date.now() - 7 * 86400000).toISOString().slice(0, 10)
  const alt = $app.findRecordsByFilter("todo_mein_tag", "tag < {:g}", "", 0, 0, { g: grenze })
  for (const r of alt) {
    $app.delete(r)
  }
})
