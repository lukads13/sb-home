// Reine Logik für To-do, entspricht TodoLogik.kt und SammelLogik.kt der App.
import { datumKurz, plusTage, tageZwischen } from './datum.js';

const vergleich = (...schluessel) => (a, b) => {
  for (const s of schluessel) {
    const [x, y] = [s(a), s(b)];
    if (x < y) return -1;
    if (x > y) return 1;
  }
  return 0;
};
const ohneDatum = (a) => (a.faellig ? 0 : 1);
const faellig = (a) => a.faellig || '';
const erstellt = (a) => a.erstellt_am || '';

/** Eigene und geteilte Listen, je in ihrer Reihenfolge. */
export function uebersicht(listen) {
  const sortiert = [...listen].sort(vergleich((l) => l.reihenfolge || 0, (l) => l.name.toLowerCase()));
  return { meine: sortiert.filter((l) => !l.geteilt), geteilt: sortiert.filter((l) => l.geteilt) };
}

/** Offene Aufgaben einer Liste: mit Datum zuerst, dann in der Reihenfolge des Anlegens. */
export const offen = (aufgaben, liste) =>
  aufgaben.filter((a) => a.liste === liste && !a.erledigt).sort(vergleich(ohneDatum, faellig, erstellt));

/** Mein Tag von heute, in der Reihenfolge des Hinzufügens. Erledigte bleiben bis Mitternacht. */
export function meinTag(eintraege, aufgaben, heute) {
  const nachId = new Map(aufgaben.map((a) => [a.id, a]));
  const gesehen = new Set();
  return eintraege
    .filter((e) => e.tag === heute && nachId.has(e.aufgabe))
    .sort(vergleich((e) => e.hinzugefuegt || ''))
    .filter((e) => !gesehen.has(e.aufgabe) && gesehen.add(e.aufgabe))
    .map((e) => ({ aufgabe: nachId.get(e.aufgabe), eintrag: e }));
}

export const GRUENDE = ['Überfällig', 'Heute fällig', 'Dir zugewiesen', 'Von gestern übrig'];

/** Vorschläge für Mein Tag, jede Aufgabe einmal beim ersten passenden Grund. */
export function vorschlaege(eintraege, aufgaben, heute, ich) {
  const am = (tag) => new Set(eintraege.filter((e) => e.tag === tag).map((e) => e.aufgabe));
  const drin = am(heute);
  const gestern = am(plusTage(heute, -1));
  const grund = (a) => {
    if (a.faellig && a.faellig < heute) return 0;
    if (a.faellig === heute) return 1;
    if (ich && a.zustaendig === ich) return 2;
    return gestern.has(a.id) ? 3 : -1;
  };
  return aufgaben
    .filter((a) => !a.erledigt && !drin.has(a.id))
    .map((aufgabe) => ({ aufgabe, stufe: grund(aufgabe) }))
    .filter((v) => v.stufe >= 0)
    .sort(vergleich((v) => v.stufe, (v) => faellig(v.aufgabe), (v) => erstellt(v.aufgabe)))
    .map((v) => ({ aufgabe: v.aufgabe, grund: GRUENDE[v.stufe] }));
}

/** Die Aufgaben auf „Heute“: Mein Tag, oder die Vorschläge, solange Mein Tag leer ist. Null, wenn nichts da ist. */
export function heuteAufgaben(stand, heute, ich) {
  const { todo_mein_tag: eintraege, todo_aufgaben: aufgaben, todo_listen: listen } = stand;
  const name = new Map(listen.map((l) => [l.id, l.name]));
  const tag = meinTag(eintraege, aufgaben, heute);
  const vor = vorschlaege(eintraege, aufgaben, heute, ich);
  if (tag.length) {
    const alt = vor.find((v) => v.grund === GRUENDE[0]);
    return {
      titel: 'Wann es passt',
      stand: `${tag.filter((z) => z.aufgabe.erledigt).length} von ${tag.length}`,
      hinweis: alt ? `„${alt.aufgabe.titel}“ ist überfällig` : '',
      zeilen: tag.map((z) => ({ aufgabe: z.aufgabe, unter: name.get(z.aufgabe.liste) || '' })),
    };
  }
  if (!vor.length) return null;
  return {
    titel: 'Passt heute etwas davon?',
    stand: '',
    hinweis: '',
    zeilen: vor.map((v) => ({ aufgabe: v.aufgabe, unter: [v.grund, name.get(v.aufgabe.liste)].filter(Boolean).join(' · ') })),
  };
}

/** Offene Aufgaben je Tag, für „Die nächsten Tage“. */
export function tage(aufgaben, von, anzahl) {
  return Array.from({ length: anzahl }, (_, i) => {
    const tag = plusTage(von, i);
    return { tag, aufgaben: aufgaben.filter((a) => a.faellig === tag && !a.erledigt).sort(vergleich(erstellt)) };
  });
}

/** „Heute“, „Morgen“, „Seit 3 Tagen“, „Di., 15.12.“ */
export function faelligText(tag, heute) {
  const n = tageZwischen(heute, tag);
  if (n === 0) return 'Heute';
  if (n === 1) return 'Morgen';
  if (n === -1) return 'Gestern';
  return n < 0 ? `Seit ${-n} Tagen` : datumKurz(tag);
}

/** „Heute, Di., 15.12.“ */
export function faelligLang(tag, heute) {
  const [t, kurz] = [faelligText(tag, heute), datumKurz(tag)];
  return t === kurz ? kurz : `${t}, ${kurz}`;
}
