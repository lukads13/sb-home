// Baut Editor, Stile und Seite zu einer einzigen HTML-Datei für das Modul Notizen.
import { build } from "esbuild"
import { mkdir, readFile, writeFile } from "node:fs/promises"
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
console.log(`${ziel}: ${Math.round(code.length / 1024)} KB Code`)
