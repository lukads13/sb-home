/// <reference path="../pb_data/types.d.ts" />
// Pinnwand von SB Home

// Eine Sammlung, die offline angelegt wurde, kennt ihren Besitzer noch nicht.
onRecordCreateRequest((e) => {
  if (!e.record.get("besitzer") && e.auth) {
    e.record.set("besitzer", e.auth.id)
  }
  e.next()
}, "sammlungen")
