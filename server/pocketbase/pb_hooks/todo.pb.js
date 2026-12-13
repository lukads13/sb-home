/// <reference path="../pb_data/types.d.ts" />
// To-do von SB Home

// Eine Liste, die offline vor dem ersten Abgleich angelegt wurde, kennt ihren Besitzer noch nicht.
onRecordCreateRequest((e) => {
  if (!e.record.get("besitzer") && e.auth) {
    e.record.set("besitzer", e.auth.id)
  }
  e.next()
}, "todo_listen")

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
