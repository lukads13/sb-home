// Änderungen an Einträgen der Bibliothek und ihren Notizen.
import * as L from './logik/bibliothek.js';

const S = 'lese_eintraege';
const NOTIZEN = 'lese_notizen';

export async function aendern(daten, id, felder, text) {
  const e = daten.satz(S, id);
  if (!e) return null;
  const vorher = Object.fromEntries(Object.keys(felder).map((k) => [k, e[k] ?? '']));
  await daten.aendern(S, id, felder);
  return text ? { text, rueckgaengig: () => daten.aendern(S, id, vorher) } : null;
}

export const statusSetzen = (daten, id, status, tag = '') =>
  aendern(daten, id, L.statusFelder(status, tag), status === 'Wiedervorlage' ? `Wieder am ${L.datumText(tag)}` : `Liegt jetzt unter „${status}“`);

export function verschieben(daten, e) {
  const ziel = L.bereichVon(e) === 'Videos' ? 'Lesen' : 'Videos';
  return aendern(daten, e.id, L.verschieben(e, ziel), `Liegt jetzt unter ${ziel}`);
}

/** Den Titel holt der Heimserver selbst, er kommt kurz danach von allein. */
export const linkAnlegen = (daten, url) => daten.anlegen(S, L.neuerEintrag(url, daten.server.nutzer.id));

export async function loeschen(daten, id) {
  await daten.loeschen(S, id);
  // Die Notiz löscht der Heimserver mit
  for (const n of daten.stand[NOTIZEN].filter((x) => x.eintrag === id)) daten.weg(NOTIZEN, n.id);
  daten.melden();
  return { text: 'Eintrag gelöscht' };
}

export function gedankeSchreiben(daten, eintrag, gedanke) {
  const n = daten.stand[NOTIZEN].find((x) => x.eintrag === eintrag);
  return n ? daten.aendern(NOTIZEN, n.id, { gedanke }) : daten.anlegen(NOTIZEN, { eintrag, zitate: [], gedanke, besitzer: daten.server.nutzer.id });
}
