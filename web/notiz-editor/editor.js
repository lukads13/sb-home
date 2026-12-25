// Editor des Moduls Notizen. Läuft in einer WebView und spricht mit der App über
// window.NotizApp (geaendert, linkOeffnen, bereit). Die App ruft window.notiz auf.
import { Editor } from "@tiptap/core"
import { TaskItem, TaskList } from "@tiptap/extension-list"
import { TableKit } from "@tiptap/extension-table"
import { Placeholder } from "@tiptap/extensions"
import { Markdown } from "@tiptap/markdown"
import StarterKit from "@tiptap/starter-kit"
import { istMarkdown } from "./markdown.js"

const app = window.NotizApp ?? { geaendert() {}, linkOeffnen() {}, bereit() {} }
const titel = document.getElementById("titel")
const formatLeiste = document.getElementById("format")
const tabellenLeiste = document.getElementById("tabelle")

let warten = 0
let zuletzt = ""
let geladen = false
let alle = []

const editor = new Editor({
  element: document.getElementById("text"),
  extensions: [
    StarterKit.configure({ heading: { levels: [1, 2, 3] }, link: { openOnClick: false, autolink: true, defaultProtocol: "https" } }),
    TableKit.configure({ table: { resizable: false, renderWrapper: true } }),
    TaskList,
    TaskItem.configure({ nested: true, a11y: { checkboxLabel: (punkt, erledigt) => `${punkt.textContent || "Leerer Punkt"}, ${erledigt ? "erledigt" : "offen"}` } }),
    Placeholder.configure({ placeholder: "Notiz" }),
    Markdown,
  ],
  editorProps: {
    attributes: { "aria-label": "Text der Notiz", autocapitalize: "sentences" },
    handlePaste(view, ereignis) {
      const text = ereignis.clipboardData?.getData("text/plain") ?? ""
      if (editor.isActive("codeBlock") || !istMarkdown(text)) return false
      return editor.commands.insertContent(text, { contentType: "markdown" })
    },
  },
  onUpdate: melden,
  onTransaction: zustandZeigen,
})

// --- Änderungen an die App ---

// Kurze Notizen gehen bei jedem Tastendruck hinüber, bei langen wartet der Editor kurz.
function melden() {
  clearTimeout(warten)
  if (editor.state.doc.content.size < 20000) jetzt()
  else warten = setTimeout(jetzt, 400)
}

function jetzt() {
  clearTimeout(warten)
  // Vor dem Laden ist der Editor leer. Geht die Notiz da schon wieder zu, darf das nicht als ihr Text gelten.
  if (!geladen) return
  const text = markdown()
  const stand = JSON.stringify([titel.value, text])
  if (stand === zuletzt) return
  zuletzt = stand
  app.geaendert(titel.value, text)
}

function markdown() {
  return editor.isEmpty ? "" : editor.getMarkdown().trim()
}

// --- Leiste ---

const symbol = (...pfade) => `<svg viewBox="0 0 24 24" aria-hidden="true">${pfade.map((p) => `<path d="${p}"/>`).join("")}</svg>`
const k = () => editor.chain().focus()

const formate = [
  ["Fett", "<b>F</b>", () => k().toggleBold().run(), () => editor.isActive("bold")],
  ["Kursiv", "<i>K</i>", () => k().toggleItalic().run(), () => editor.isActive("italic")],
  ["Unterstrichen", "<u>U</u>", () => k().toggleUnderline().run(), () => editor.isActive("underline")],
  ["Durchgestrichen", "<s>D</s>", () => k().toggleStrike().run(), () => editor.isActive("strike")],
  ["Haken", symbol("M4 6.5l1.5 1.5L8 5.5", "M4 16.5l1.5 1.5L8 15.5", "M12 7h8M12 17h8"), () => k().toggleTaskList().run(), () => editor.isActive("taskList")],
  ["Aufzählung", symbol("M5 6h.01M5 12h.01M5 18h.01", "M10 6h10M10 12h10M10 18h10"), () => k().toggleBulletList().run(), () => editor.isActive("bulletList")],
  ["Nummern", symbol("M4 4.5l1.5-1v5", "M4 15.5c0-2 3-2 3 0 0 1.5-3 2-3 4h3", "M11 6h9M11 17h9"), () => k().toggleOrderedList().run(), () => editor.isActive("orderedList")],
  ["Überschrift", "Ü", () => k().toggleHeading({ level: 2 }).run(), () => editor.isActive("heading")],
  ["Tabelle einfügen", symbol("M4 5h16v14H4z", "M4 10h16M4 14.5h16M12 5v14"), () => k().insertTable({ rows: 3, cols: 2, withHeaderRow: true }).run(), null, () => !editor.isActive("table")],
  ["Link öffnen", symbol("M9 15l6-6", "M10 6l2-2a4 4 0 0 1 6 6l-2 2", "M14 18l-2 2a4 4 0 0 1-6-6l2-2"), () => app.linkOeffnen(editor.getAttributes("link").href ?? ""), null, () => editor.isActive("link")],
  ["Rückgängig", symbol("M8 5L4 9l4 4", "M4 9h10a5 5 0 0 1 0 10h-3"), () => k().undo().run(), null, () => editor.can().undo()],
  ["Wiederholen", symbol("M16 5l4 4-4 4", "M20 9H10a5 5 0 0 0 0 10h3"), () => k().redo().run(), null, () => editor.can().redo()],
]

const tabellen = [
  ["Zeile einfügen", "+ Zeile", () => k().addRowAfter().run()],
  ["Spalte einfügen", "+ Spalte", () => k().addColumnAfter().run()],
  ["Zeile löschen", "− Zeile", () => zeileLoeschen()],
  ["Spalte löschen", "− Spalte", () => spalteLoeschen()],
  ["Tabelle löschen", "Tabelle löschen", () => k().deleteTable().run()],
]

function tabelle() {
  const { $from } = editor.state.selection
  for (let i = $from.depth; i > 0; i--) if ($from.node(i).type.name === "table") return $from.node(i)
  return null
}
// Die letzte Zeile oder Spalte zu löschen heißt: Tabelle weg
const zeileLoeschen = () => (tabelle()?.childCount === 1 ? k().deleteTable().run() : k().deleteRow().run())
const spalteLoeschen = () => (tabelle()?.firstChild.childCount === 1 ? k().deleteTable().run() : k().deleteColumn().run())

function knoepfe(leiste, liste) {
  return liste.map(([name, inhalt, aktion, an, geht]) => {
    const b = document.createElement("button")
    b.type = "button"
    b.setAttribute("aria-label", name)
    b.innerHTML = inhalt
    // Der Text behält den Fokus, sonst klappt die Tastatur bei jedem Tipp zu
    b.addEventListener("pointerdown", (e) => e.preventDefault())
    b.addEventListener("mousedown", (e) => e.preventDefault())
    b.addEventListener("click", aktion)
    leiste.append(b)
    return { b, name, an, geht }
  })
}
alle = [...knoepfe(formatLeiste, formate), ...knoepfe(tabellenLeiste, tabellen)]

function zustandZeigen() {
  for (const { b, name, an, geht } of alle) {
    if (an) b.setAttribute("aria-pressed", String(an()))
    if (geht) {
      const ja = geht()
      if (name === "Link öffnen" || name === "Tabelle einfügen") b.hidden = !ja
      else b.disabled = !ja
    }
  }
  tabellenLeiste.hidden = !editor.isActive("table")
}

// --- Titel ---

function titelHoehe() {
  titel.style.height = "0"
  titel.style.height = titel.scrollHeight + "px"
}
titel.addEventListener("input", () => {
  if (titel.value.includes("\n")) titel.value = titel.value.replace(/\s*\n\s*/g, " ")
  titelHoehe()
  melden()
})
titel.addEventListener("keydown", (e) => {
  if (e.key === "Enter") {
    e.preventDefault()
    editor.commands.focus("start")
  }
})
window.addEventListener("resize", () => {
  titelHoehe()
  // Tastatur ging auf: die Stelle mit dem Cursor im Blick behalten
  if (editor.isFocused) editor.commands.scrollIntoView()
})

// --- Aufrufe aus der App ---

window.notiz = {
  /** Zeigt eine Notiz. `neu` setzt den Cursor in den Text. */
  laden(t, text, neu) {
    clearTimeout(warten)
    geladen = true
    titel.value = t
    editor.chain().setMeta("addToHistory", false).setContent(text, { contentType: "markdown", emitUpdate: false }).run()
    zuletzt = JSON.stringify([titel.value, markdown()])
    titelHoehe()
    zustandZeigen()
    if (neu) editor.commands.focus("end")
  },
  /** Farben des Themes: { blatt, tinte, leise, linie, nebel, auswahl, modul } als CSS-Werte. */
  farben(werte, dunkel) {
    const wurzel = document.documentElement.style
    for (const [name, wert] of Object.entries(werte)) wurzel.setProperty("--" + name, wert)
    wurzel.colorScheme = dunkel ? "dark" : "light"
  },
  /** Meldet sofort, was noch wartet (vor dem Schließen). */
  jetzt,
}

zustandZeigen()
app.bereit()
