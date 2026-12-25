// Baut Editor, Stile und Seite zu einer einzigen HTML-Datei für das Modul Notizen und legt dieselben
// Teile einzeln nach web/home/editor.
import { build } from "esbuild"
import { copyFile, mkdir, readFile, writeFile } from "node:fs/promises"
import { dirname, join } from "node:path"
import { fileURLToPath } from "node:url"

const hier = dirname(fileURLToPath(import.meta.url))
const ziel = join(hier, "../../android/feature/notizen/src/main/assets/notiz-editor.html")

const { outputFiles } = await build({
  entryPoints: [join(hier, "editor.js")],
  bundle: true,
  minify: true,
  format: "iife",
  target: "chrome87",
  legalComments: "none",
  write: false,
})
// „</script“ im Code würde die Seite vorzeitig beenden
const code = outputFiles[0].text.replaceAll("</script", "<\\/script")
const stil = await readFile(join(hier, "style.css"), "utf8")
const seite = await readFile(join(hier, "seite.html"), "utf8")
await mkdir(dirname(ziel), { recursive: true })
await writeFile(ziel, seite.replace("/*STIL*/", () => stil).replace("/*CODE*/", () => code))

// Dieselben Teile einzeln für SB Home im Browser: Dort verbietet die Seite Code im HTML
const web = join(hier, "../home/editor")
const schriften = await readFile(join(hier, "../home/style.css"), "utf8").then((s) => s.match(/^@font-face\{.*$/gm).join("\n").replaceAll("url(schrift/", "url(../schrift/"))
const webStil = await readFile(join(hier, "web.css"), "utf8")
await mkdir(web, { recursive: true })
await writeFile(join(web, "editor.js"), outputFiles[0].text)
await writeFile(join(web, "style.css"), `/* Gebaut aus web/notiz-editor, nicht hier ändern */\n${schriften}\n${stil.replace(/^@font-face.*\n/gm, "")}${webStil}`)
await writeFile(join(web, "index.html"), seite
  .replace("<title>", () => `<meta http-equiv="Content-Security-Policy" content="default-src 'self'; style-src 'self' 'unsafe-inline'; object-src 'none'; base-uri 'none'; form-action 'none'">\n<title>`)
  .replace("<style>/*STIL*/</style>", () => '<link rel="stylesheet" href="style.css">')
  .replace("<script>/*CODE*/</script>", () => '<script src="bruecke.js"></script>\n<script src="editor.js"></script>'))
await copyFile(join(hier, "bruecke.js"), join(web, "bruecke.js"))
console.log(`${ziel}: ${Math.round(code.length / 1024)} KB Code`)
