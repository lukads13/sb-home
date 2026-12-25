// Änderungen an Notizen und Labels. Titel und Text gehen über den Schreiber.
import * as logik from './logik/notizen.js';

const S = 'notizen';
const LABELS = 'labels';

/** Lage und Schalter. Rückgängig fasst nie den Text an, der kann inzwischen weitergeschrieben sein. */
export async function aendern(daten, id, felder, text) {
  const n = daten.satz(S, id);
  if (!n) return null;
  const vorher = Object.fromEntries(Object.keys(felder).map((k) => [k, n[k] ?? '']));
  await daten.aendern(S, id, felder);
  return text ? { text, rueckgaengig: () => daten.aendern(S, id, vorher) } : null;
}

export async function endgueltigLoeschen(daten, ids) {
  for (const id of ids) await daten.loeschen(S, id);
  return { text: ids.length === 1 ? 'Endgültig gelöscht' : 'Papierkorb geleert' };
}

/** Legt ein Label an oder nimmt das vorhandene mit diesem Namen. */
export async function labelAnlegen(daten, name, geteilt) {
  return logik.mitName(daten.stand[LABELS], name) || daten.anlegen(LABELS, { besitzer: daten.server.nutzer.id, name: name.trim(), geteilt });
}

export const labelAendern = (daten, id, felder) => daten.aendern(LABELS, id, felder);

/** Die Notizen bleiben unberührt; eine Id ohne Label zeigt niemand an. */
export async function labelLoeschen(daten, id) {
  const name = daten.satz(LABELS, id)?.name;
  await daten.loeschen(LABELS, id);
  return { text: `„${name}“ gelöscht, die Notizen bleiben` };
}
