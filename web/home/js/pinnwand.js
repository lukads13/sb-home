// Anheften, Abnehmen und Sammlungen. Jede Funktion gibt zurück, wie es sich rückgängig machen lässt.
import * as S from './logik/suche.js';

const PINS = 'pinnwand';
const SAMMLUNGEN = 'sammlungen';

async function anheften(daten, modul, eintrag) {
  try {
    await daten.anlegen(PINS, { modul: S.MODUL[modul], eintrag, angelegt: new Date().toISOString() });
  } catch (f) {
    // Der Heimserver nimmt denselben Eintrag nur einmal: Dann hat ihn gerade die andere Person angeheftet
    if (f.status !== 400) throw f;
    await daten.laden();
    if (!S.haengt(daten.stand.pinnwand, modul, eintrag).length) throw f;
  }
}

async function abnehmen(daten, modul, eintrag) {
  for (const p of S.haengt(daten.stand.pinnwand, modul, eintrag)) await daten.loeschen(PINS, p.id);
}

export async function setzen(daten, modul, eintrag, an) {
  await (an ? anheften : abnehmen)(daten, modul, eintrag);
  return { text: an ? 'Hängt an der Pinnwand' : 'Von der Pinnwand genommen', rueckgaengig: () => (an ? abnehmen : anheften)(daten, modul, eintrag) };
}

/** Hängt eine Suche auf. Gibt es sie schon, kommt die vorhandene zurück. */
export async function sammeln(daten, frage) {
  return S.vorhanden(daten.stand.sammlungen, frage) || daten.anlegen(SAMMLUNGEN, { ...S.neueSammlung(frage, Date.now()), besitzer: daten.server.nutzer.id });
}

export async function aendern(daten, id, felder, text) {
  const s = daten.satz(SAMMLUNGEN, id);
  const vorher = Object.fromEntries(Object.keys(felder).map((f) => [f, s[f] ?? null]));
  await daten.aendern(SAMMLUNGEN, id, felder);
  return text ? { text, rueckgaengig: () => daten.aendern(SAMMLUNGEN, id, vorher) } : null;
}

export async function sammlungAbnehmen(daten, id) {
  const { name, frage, geteilt, aus, angelegt, besitzer } = daten.satz(SAMMLUNGEN, id);
  await daten.loeschen(SAMMLUNGEN, id);
  return { text: 'Von der Pinnwand genommen', rueckgaengig: () => daten.anlegen(SAMMLUNGEN, { name, frage, geteilt, aus, angelegt, besitzer }) };
}
