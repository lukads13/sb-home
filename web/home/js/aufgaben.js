// Was man mit Aufgaben tun kann. Jede Funktion gibt zurück, wie es sich rückgängig machen lässt.
import { datumKurz } from './logik/datum.js';
import { abhaken as wiederholen, regel } from './logik/wiederholung.js';

const S = 'todo_aufgaben';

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
