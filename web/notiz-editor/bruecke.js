// Verbindet den Editor mit SB Home im Browser (web/home): Der Rahmen bringt dieselben Aufrufe mit wie die App.
window.NotizApp = window.frameElement?.notizApp
window.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && !e.defaultPrevented) window.NotizApp?.raus()
})
