// Was man mit Aufgaben tun kann. Jede Funktion gibt zurück, wie es sich rückgängig machen lässt.
import { datumKurz } from './logik/datum.js';
import { faelligText } from './logik/todo.js';
import { abhaken as wiederholen, regel } from './logik/wiederholung.js';

const S = 'todo_aufgaben';
const LISTEN = 'todo_listen';
const MEIN_TAG = 'todo_mein_tag';

/** Hakt ab oder öffnet wieder. Eine wiederkehrende Aufgabe rückt weiter und hinterlässt eine erledigte Kopie. */
export async function umschalten(daten, id, jetzt, heute) {
  const a = daten.satz(S, id);
  if (!a) return null;
  const w = regel(a.wiederholung);
  if (a.erledigt || !w) {
    const vorher = { erledigt: !!a.erledigt, erledigt_am: a.erledigt_am || '' };
    await daten.aendern(S, id, a.erledigt ? { erledigt: false, erledigt_am: '' } : { erledigt: true, erledigt_am: jetzt.toISOString() });
    return { text: a.erledigt ? 'Wieder offen' : `„${a.titel}“ erledigt`, rueckgaengig: () => daten.aendern(S, id, vorher) };
  }
  const { kopie, naechste } = wiederholen(a, w, jetzt, heute);
  const vorher = Object.fromEntries(Object.keys(naechste).map((k) => [k, a[k]]));
  const neu = await daten.anlegen(S, kopie);
  try {
    await daten.aendern(S, id, naechste);
  } catch (f) {
    await daten.loeschen(S, neu.id).catch(() => {});
    throw f;
  }
  return {
    text: `Erledigt, wieder am ${datumKurz(naechste.faellig)}`,
    rueckgaengig: async () => {
      await daten.aendern(S, id, vorher);
      await daten.loeschen(S, neu.id);
    },
  };
}

/** Legt eine Aufgabe an. `meinTag` nimmt sie gleich für heute vor. */
export async function anlegen(daten, { titel, liste, faellig = '', meinTag = false }, jetzt, heute) {
  const a = await daten.anlegen(S, {
    liste, titel: titel.trim(), beschreibung: '', erledigt: false, erledigt_am: '', faellig, wichtig: false, zustaendig: '',
    wiederholung: null, schritte: [], kopie_von: '', erstellt_am: jetzt.toISOString(), erinnerung: '',
  });
  if (meinTag) await insMeinTag(daten, a.id, jetzt, heute);
  const wann = meinTag ? ' für heute' : faellig ? `, ${faelligText(faellig, heute)}` : '';
  return { id: a.id, text: `„${a.titel}“ eingetragen${wann}`, rueckgaengig: () => daten.loeschen(S, a.id) };
}

const insMeinTag = (daten, aufgabe, jetzt, heute) =>
  daten.anlegen(MEIN_TAG, { besitzer: daten.server.nutzer.id, aufgabe, tag: heute, hinzugefuegt: jetzt.toISOString() });

export async function zuMeinTag(daten, aufgabe, jetzt, heute) {
  if (daten.stand[MEIN_TAG].some((e) => e.aufgabe === aufgabe && e.tag === heute)) return null;
  const e = await insMeinTag(daten, aufgabe, jetzt, heute);
  return { text: 'Für heute vorgenommen', rueckgaengig: () => daten.loeschen(MEIN_TAG, e.id) };
}

export async function ausMeinTag(daten, aufgabe, heute) {
  const da = daten.stand[MEIN_TAG].filter((e) => e.aufgabe === aufgabe && e.tag === heute);
  for (const e of da) await daten.loeschen(MEIN_TAG, e.id);
  return {
    text: 'Aus Mein Tag genommen',
    rueckgaengig: () => daten.anlegen(MEIN_TAG, { besitzer: daten.server.nutzer.id, aufgabe, tag: heute, hinzugefuegt: da[0]?.hinzugefuegt || new Date().toISOString() }),
  };
}

/** Ändert Felder. Mit `text` lässt es sich zurücknehmen. */
export async function aendern(daten, id, felder, text) {
  const a = daten.satz(S, id);
  if (!a) return null;
  const vorher = Object.fromEntries(Object.keys(felder).map((k) => [k, a[k] ?? null]));
  await daten.aendern(S, id, felder);
  return text ? { text, rueckgaengig: () => daten.aendern(S, id, vorher) } : null;
}

/** „Zuständig“ gibt es nur in geteilten Listen. */
export async function verschieben(daten, id, liste) {
  const ziel = daten.satz(LISTEN, liste);
  if (!ziel || daten.satz(S, id)?.liste === liste) return null;
  return aendern(daten, id, { liste, ...(ziel.geteilt ? {} : { zustaendig: '' }) }, `Liegt jetzt in „${ziel.name}“`);
}

export async function loeschen(daten, id) {
  await daten.loeschen(S, id);
  return { text: 'Aufgabe gelöscht' };
}

export async function listeAnlegen(daten, name, geteilt) {
  const reihenfolge = Math.max(-1, ...daten.stand[LISTEN].map((l) => l.reihenfolge || 0)) + 1;
  return daten.anlegen(LISTEN, { name: name.trim(), besitzer: daten.server.nutzer.id, geteilt, reihenfolge });
}

export const listeAendern = (daten, id, felder) => daten.aendern(LISTEN, id, felder);

/** Am Heimserver löscht PocketBase die Aufgaben mit. */
export async function listeLoeschen(daten, id) {
  const name = daten.satz(LISTEN, id)?.name;
  await daten.loeschen(LISTEN, id);
  daten.stand[S] = daten.stand[S].filter((a) => a.liste !== id);
  daten.melden();
  return { text: `„${name}“ gelöscht` };
}
