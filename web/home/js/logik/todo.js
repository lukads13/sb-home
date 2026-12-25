// Reine Logik für To-do, entspricht TodoLogik.kt und SammelLogik.kt der App.
import { MONATE, datumKurz, jahr, monat, plusTage, tagImMonat, tageZwischen, wochentag } from './datum.js';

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

/** Erledigte Aufgaben einer Liste, zuletzt erledigte oben. */
export const erledigt = (aufgaben, liste) =>
  aufgaben.filter((a) => a.liste === liste && a.erledigt).sort((a, b) => vergleich((x) => x.erledigt_am || '')(b, a));

export const anzahlOffen = (aufgaben, liste) => aufgaben.filter((a) => a.liste === liste && !a.erledigt).length;

/** Alle offenen Aufgaben mit Stern, nach Listenname und dann wie in der Liste. */
export function wichtig(aufgaben, listen) {
  const name = new Map(listen.map((l) => [l.id, l.name.toLowerCase()]));
  return aufgaben.filter((a) => a.wichtig && !a.erledigt && name.has(a.liste)).sort(vergleich((a) => name.get(a.liste), ohneDatum, faellig, erstellt));
}

/** Offene Aufgaben mit Datum in Gruppen; leere fehlen. */
export function geplant(aufgaben, heute) {
  const mit = aufgaben.filter((a) => a.faellig && !a.erledigt).sort(vergleich(faellig, erstellt));
  const morgen = plusTage(heute, 1);
  return [
    ['Überfällig', (t) => t < heute],
    ['Heute', (t) => t === heute],
    ['Morgen', (t) => t === morgen],
    ['Später', (t) => t > morgen],
  ].map(([titel, passt]) => ({ titel, aufgaben: mit.filter((a) => passt(a.faellig)) })).filter((g) => g.aufgaben.length);
}

export const SORTIERUNGEN = { Faelligkeit: 'Fälligkeit', Erstellt: 'Erstelldatum', Alphabetisch: 'Alphabetisch', MeinTag: 'Zu Mein Tag hinzugefügt' };
const deutsch = new Intl.Collator('de', { sensitivity: 'accent' });

/** Offene Aufgaben einer Liste in der gewählten Reihenfolge. */
export function sortiert(aufgaben, liste, art, eintraege, heute) {
  const l = offen(aufgaben, liste);
  const neuesteZuerst = (a, b) => vergleich(erstellt)(b, a);
  if (art === 'Erstellt') return l.sort(neuesteZuerst);
  if (art === 'Alphabetisch') return l.sort((a, b) => deutsch.compare(a.titel, b.titel));
  if (art === 'MeinTag') {
    const platz = new Map(meinTag(eintraege, aufgaben, heute).map((z, i) => [z.aufgabe.id, i]));
    return l.sort((a, b) => (platz.get(a.id) ?? Infinity) - (platz.get(b.id) ?? Infinity) || neuesteZuerst(a, b));
  }
  return l;
}

/** Liste, die „Neu“ vorschlägt: die gerade offene, sonst die erste eigene, sonst die erste geteilte. */
export function vorgeschlageneListe(listen, id) {
  const u = uebersicht(listen);
  return listen.find((l) => l.id === id) || u.meine[0] || u.geteilt[0] || null;
}

/** Heute, Morgen, nächster Montag. */
export const schnellwahl = (heute) => [
  { name: 'Heute', tag: heute },
  { name: 'Morgen', tag: plusTage(heute, 1) },
  { name: 'Nächste Woche', tag: plusTage(heute, 8 - wochentag(heute)) },
];

/** „Erstellt am 2. Dezember“, mit Jahr, wenn es nicht das laufende ist. */
export function erstelltText(tag, heute) {
  return `Erstellt am ${tagImMonat(tag)}. ${MONATE[monat(tag) - 1]}${jahr(tag) === jahr(heute) ? '' : ` ${jahr(tag)}`}`;
}
