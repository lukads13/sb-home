// Wiederkehrende Aufgaben. Entspricht Wiederholung.kt der App; gemeinsame Testfälle in
// android/feature/todo/src/test/resources/faelle/wiederholung.json halten beide gleich.
import { TAGE_KURZ, TAGE_LANG, plusMonate, plusTage, tagImMonat, tageZwischen, wochentag } from './datum.js';

export const ARTEN = {
  tag: { text: 'Täglich', einzahl: 'Tag', mehrzahl: 'Tage' },
  werktag: { text: 'Wochentags', einzahl: 'Woche', mehrzahl: 'Wochen' },
  woche: { text: 'Wöchentlich', einzahl: 'Woche', mehrzahl: 'Wochen' },
  monat: { text: 'Monatlich', einzahl: 'Monat', mehrzahl: 'Monate' },
  jahr: { text: 'Jährlich', einzahl: 'Jahr', mehrzahl: 'Jahre' },
};
const WERKTAGE = [1, 2, 3, 4, 5];
const ganz = (n) => Number.isInteger(n);

/** Regel aus dem Feld `wiederholung`, oder null. */
export function regel(o) {
  if (!o || typeof o !== 'object' || !Object.hasOwn(ARTEN, o.art)) return null;
  const tage = Array.isArray(o.tage) ? [...new Set(o.tage.filter((n) => ganz(n) && n >= 1 && n <= 7))].sort() : [];
  return {
    art: o.art,
    abstand: Math.min(99, Math.max(1, ganz(o.abstand) ? o.abstand : 1)),
    tage: o.art === 'werktag' ? WERKTAGE : tage,
    abErledigen: o.modus === 'erledigen',
    monatstag: ganz(o.monatstag) && o.monatstag >= 1 && o.monatstag <= 31 ? o.monatstag : null,
  };
}

/** Das Gegenstück zu `regel`: wie die App es am Heimserver ablegt. */
export function alsJson(w) {
  const { art, abstand, tage, abErledigen, monatstag } = w;
  return { art, abstand, tage, modus: abErledigen ? 'erledigen' : 'plan', ...(monatstag ? { monatstag } : {}) };
}

/** Neue Regel; Woche merkt sich den Tag des Fälligkeitsdatums, Monat den Monatstag. */
export const vorlage = (art, faellig) => ({
  art,
  abstand: 1,
  tage: art === 'werktag' ? WERKTAGE : art === 'woche' ? [wochentag(faellig)] : [],
  abErledigen: false,
  monatstag: art === 'monat' ? tagImMonat(faellig) : null,
});

export function text(w) {
  const { text: name, einzahl, mehrzahl } = ARTEN[w.art];
  const einheit = w.abstand > 1 ? mehrzahl : einzahl;
  if (w.abErledigen) return w.abstand === 1 ? `${name} nach dem Abhaken` : `Alle ${w.abstand} ${einheit} nach dem Abhaken`;
  if (w.art === 'werktag') return w.abstand === 1 ? 'Wochentags' : `Alle ${w.abstand} Wochen, Mo bis Fr`;
  if (w.art === 'woche') {
    const kurz = w.tage.map((t) => TAGE_KURZ[t - 1]).join(', ');
    if (!w.tage.length) return w.abstand === 1 ? 'Wöchentlich' : `Alle ${w.abstand} Wochen`;
    if (w.abstand > 1) return `Alle ${w.abstand} Wochen am ${kurz}`;
    return w.tage.length === 1 ? `Jeden ${TAGE_LANG[w.tage[0] - 1]}` : `Jede Woche am ${kurz}`;
  }
  if (w.art === 'monat') return (w.abstand === 1 ? 'Monatlich' : `Alle ${w.abstand} Monate`) + (w.monatstag ? ` am ${w.monatstag}.` : '');
  return w.abstand === 1 ? name : `Alle ${w.abstand} ${einheit}`;
}

/** Ein Schritt im Plan ab `von`. */
export function schritt(w, von, anker = tagImMonat(von)) {
  if (w.art === 'tag') return plusTage(von, w.abstand);
  if (w.art === 'monat') return plusMonate(von, w.abstand, anker);
  if (w.art === 'jahr') return plusMonate(von, 12 * w.abstand);
  if (!w.tage.length) return plusTage(von, 7 * w.abstand);
  const heute = wochentag(von);
  const spaeter = w.tage.find((t) => t > heute);
  if (spaeter) return plusTage(von, spaeter - heute);
  return plusTage(von, 1 - heute + 7 * w.abstand + w.tage[0] - 1);
}

/** Nächster Termin nach dem Abhaken am Tag `heute`. */
export function naechster(w, faellig, heute) {
  if (w.abErledigen) return schritt(w.art === 'woche' ? { ...w, tage: [] } : w, heute);
  let d = faellig || heute;
  const anker = w.monatstag ?? tagImMonat(d);
  for (let i = 0; i < 5000; i++) {
    d = schritt(w, d, anker);
    if (d > heute) break;
  }
  return d;
}

/** Erster Termin, wenn eine Aufgabe ohne Datum eine Regel bekommt. */
export function startTermin(w, heute) {
  if (w.abErledigen || !w.tage.length || w.tage.includes(wochentag(heute))) return heute;
  return plusTage(heute, Math.min(...w.tage.map((t) => (t - wochentag(heute) + 7) % 7)));
}

/**
 * Abhaken einer wiederkehrenden Aufgabe: Eine erledigte Kopie entsteht, und die Aufgabe selbst rückt
 * auf den nächsten Termin. Gibt die Felder der Kopie und die geänderten Felder der Aufgabe zurück.
 */
export function abhaken(a, w, jetzt, heute) {
  const { id, collectionId, collectionName, created, updated, ...felder } = a;
  const neu = naechster(w, a.faellig, heute);
  let erinnerung = a.erinnerung || '';
  const zeit = new Date(erinnerung);
  if (erinnerung && !Number.isNaN(zeit.getTime())) {
    zeit.setDate(zeit.getDate() + tageZwischen(a.faellig || heute, neu));
    erinnerung = zeit.toISOString();
  }
  return {
    kopie: { ...felder, erledigt: true, erledigt_am: jetzt.toISOString(), wiederholung: null, kopie_von: id, erinnerung: '' },
    naechste: { faellig: neu, erinnerung, schritte: (a.schritte || []).map((s) => ({ ...s, erledigt: false })), erledigt: false, erledigt_am: '' },
  };
}
