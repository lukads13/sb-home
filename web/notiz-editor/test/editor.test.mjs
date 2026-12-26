// Prüft die gebaute Datei in Chromium. Braucht Playwright; ohne wird übersprungen.
import assert from "node:assert/strict"
import { createRequire } from "node:module"
import { dirname, join } from "node:path"
import test, { after, before, beforeEach } from "node:test"
import { fileURLToPath } from "node:url"

const datei = join(dirname(fileURLToPath(import.meta.url)), "../../../android/feature/notizen/src/main/assets/notiz-editor.html")
let playwright = null
try { playwright = createRequire(import.meta.url)("playwright") } catch { /* nicht installiert */ }
const skip = !playwright && "Playwright fehlt"
let browser, seite, fehler

before(async () => { if (playwright) browser = await playwright.chromium.launch() })
after(async () => { await browser?.close() })
beforeEach(async () => {
  if (!playwright) return
  fehler = []
  seite = await (await browser.newContext({ ...playwright.devices["Pixel 7"], permissions: ["clipboard-read", "clipboard-write"] })).newPage()
  seite.on("pageerror", (e) => fehler.push(e.message))
  await seite.addInitScript(() => {
    window.stand = null
    window.links = []
    window.NotizApp = { geaendert: (titel, text) => { window.stand = { titel, text } }, linkOeffnen: (u) => window.links.push(u), bereit: () => { window.istBereit = true } }
  })
  await seite.goto("file://" + datei)
  assert.equal(await seite.evaluate(() => window.istBereit), true)
})

const laden = (titel, text, neu = false) => seite.evaluate(([a, b, c]) => window.notiz.laden(a, b, c), [titel, text, neu])
const stand = () => seite.evaluate(() => window.stand)
const knopf = (name) => seite.getByRole("button", { name, exact: true })

test("Tippen meldet Titel und Text, Laden meldet nichts", { skip }, async () => {
  await laden("Alt", "Hallo **Welt**")
  assert.equal(await stand(), null)
  await seite.locator(".ProseMirror").click()
  await seite.keyboard.press("Control+End")
  await seite.keyboard.type(" neu")
  assert.match((await stand()).text, /^Hallo \*\*Welt/)
  await seite.locator("#titel").fill("Neu")
  assert.equal((await stand()).titel, "Neu")
  assert.deepEqual(fehler, [])
})

test("vor dem Laden meldet der Editor nichts, auch nicht beim Schließen", { skip }, async () => {
  await seite.evaluate(() => window.notiz.jetzt())
  assert.equal(await stand(), null)
})

test("alle Formate überstehen Speichern und Laden", { skip }, async () => {
  await laden("", "", true)
  for (const [name, wort] of [["Fett", "fett"], ["Kursiv", "kursiv"], ["Unterstrichen", "unter"], ["Durchgestrichen", "durch"]]) {
    await knopf(name).tap()
    await seite.keyboard.type(wort)
    await knopf(name).tap()
    await seite.keyboard.type(" ")
  }
  await seite.keyboard.press("Enter")
  await seite.keyboard.type("- Punkt")
  await seite.keyboard.press("Enter")
  await seite.keyboard.press("Enter")
  await seite.keyboard.type("1. Nummer")
  await seite.keyboard.press("Enter")
  await seite.keyboard.press("Enter")
  await knopf("Haken").tap()
  await seite.keyboard.type("Milch")
  const html = await seite.locator(".ProseMirror").innerHTML()
  for (const t of ["<strong>fett</strong>", "<em>kursiv</em>", "<u>unter</u>", "<s>durch</s>", "<ul", "<ol", 'data-type="taskList"']) assert.ok(html.includes(t), t)
  const md = (await stand()).text
  await laden("", md)
  await seite.evaluate(() => window.notiz.jetzt())
  const wieder = await seite.locator(".ProseMirror").innerHTML()
  for (const t of ["<strong>fett</strong>", "<em>kursiv</em>", "<u>unter</u>", "<s>durch</s>", "<ul", "<ol", "Milch"]) assert.ok(wieder.includes(t), t)
  assert.equal((await stand()).text, md)
})

test("Haken antippen speichert", { skip }, async () => {
  await laden("", "- [ ] Milch\n- [x] Brot")
  await seite.locator("input[type=checkbox]").first().tap()
  assert.equal((await stand()).text, "- [x] Milch\n- [x] Brot")
})

test("Tabelle einfügen, erweitern, verkleinern, löschen", { skip }, async () => {
  await laden("", "Oben", true)
  assert.equal(await seite.locator("#tabelle").isVisible(), false)
  await knopf("Tabelle einfügen").tap()
  assert.equal(await seite.locator("tr").count(), 3)
  assert.equal(await seite.locator("#tabelle").isVisible(), true)
  await seite.keyboard.type("Marke")
  await knopf("Zeile einfügen").tap()
  await knopf("Spalte einfügen").tap()
  assert.equal(await seite.locator("tr").count(), 4)
  assert.equal(await seite.locator("tr").first().locator("th").count(), 3)
  const md = (await stand()).text
  await laden("", md)
  assert.equal(await seite.locator("tr").count(), 4)
  await seite.locator("th").first().click()
  await knopf("Spalte löschen").tap()
  await knopf("Spalte löschen").tap()
  await knopf("Spalte löschen").tap()
  assert.equal(await seite.locator("table").count(), 0)
  assert.match((await stand()).text, /^Oben/)
  assert.deepEqual(fehler, [])
})

test("eingefügtes Markdown wird formatiert, normaler Text nicht", { skip }, async () => {
  await laden("", "", true)
  await seite.evaluate(() => navigator.clipboard.writeText("## Plan\n\n- **eins**\n- zwei"))
  await seite.keyboard.press("Control+v")
  assert.equal(await seite.locator("h2").innerText(), "Plan")
  assert.equal(await seite.locator("li strong").innerText(), "eins")
  await laden("", "", true)
  await seite.evaluate(() => navigator.clipboard.writeText("2*3*4 = 24"))
  await seite.keyboard.press("Control+v")
  assert.equal(await seite.locator(".ProseMirror").innerText(), "2*3*4 = 24")
  const md = (await stand()).text
  await laden("", md)
  assert.equal(await seite.locator(".ProseMirror").innerText(), "2*3*4 = 24")
})

test("Zeilenumbrüche, Sonderzeichen und Leerzeilen bleiben", { skip }, async () => {
  await laden("", "", true)
  for (const z of ["a < b & c", "#kein Titel", "", "", "Ende"]) {
    await seite.keyboard.type(z)
    await seite.keyboard.press("Enter")
  }
  await seite.keyboard.type("oben")
  await seite.keyboard.press("Shift+Enter")
  await seite.keyboard.type("weich")
  const vorher = await seite.locator(".ProseMirror").innerText()
  await laden("", (await stand()).text)
  assert.equal(await seite.locator(".ProseMirror").innerText(), vorher.trimEnd())
})

test("fremdes HTML wird nicht ausgeführt", { skip }, async () => {
  await laden("", '<img src=x onerror="window.boese=1"><script>window.boese=1</script> Text [x](javascript:window.boese=1)')
  await seite.waitForTimeout(200)
  assert.equal(await seite.evaluate(() => window.boese), undefined)
  assert.equal(await seite.locator('a[href^="javascript"]').count(), 0)
})

test("Link lässt sich öffnen", { skip }, async () => {
  await laden("", "Hier: [Seite](https://a.at/b) lesen")
  assert.equal(await knopf("Link öffnen").count(), 0)
  await seite.locator(".ProseMirror a").click()
  await knopf("Link öffnen").tap()
  assert.deepEqual(await seite.evaluate(() => window.links), ["https://a.at/b"])
})

test("Farben des Themes gelten für Blatt, Schrift und Leiste", { skip }, async () => {
  await laden("Titel", "Text")
  await seite.evaluate(() => window.notiz.farben({ blatt: "#1d1733", tinte: "#f4f0ff" }, true))
  const css = (wahl, was) => seite.evaluate(([w, c]) => getComputedStyle(document.querySelector(w))[c], [wahl, was])
  assert.equal(await css("body", "backgroundColor"), "rgb(29, 23, 51)")
  assert.equal(await css("#leiste", "backgroundColor"), "rgb(29, 23, 51)")
  assert.equal(await css("#titel", "color"), "rgb(244, 240, 255)")
  assert.equal(await css("html", "colorScheme"), "dark")
})
