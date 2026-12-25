// Die gemeinsame Suche und was an der Pinnwand hängt. Entspricht den SuchLogik.kt der Module,
// SammlungLogik und PinnwandLogik der App, ohne Browser.
import * as B from './bibliothek.js';
import * as N from './notizen.js';
import { TAGE_LANG, datumLang, jahr, tageZwischen, wochentag } from './datum.js';
import { schluessel as terminId, uhrzeit } from './kalender.js';
import { erledigt, faelligText, offen, uebersicht } from './todo.js';

/** Namen der Module am Heimserver, wie die App sie in Pins und Sammlungen schreibt. */
export const MODUL = { todo: 'todo', kalender: 'kalender', notizen: 'notizen', bib: 'leseliste' };

export const woerter = (frage) => frage.toLowerCase().split(/\s+/).filter(Boolean);

/** Ein Stück Text rund um das Wort, höchstens etwa `laenge` Zeichen. */
export function ausschnitt(text, wort, laenge = 100) {
  const flach = text.replace(/\s+/g, ' ').trim();
  if (flach.length <= laenge) return flach;
  const start = Math.max(0, Math.min(flach.length - laenge, flach.toLowerCase().indexOf(wort) - Math.floor(laenge / 3)));
  return `${start > 0 ? '… ' : ''}${flach.slice(start, start + laenge).trim()}${start + laenge < flach.length ? ' …' : ''}`;
}

function aufgaben(stand, w, alles) {
  const u = uebersicht(stand.todo_listen);
  return [...u.meine, ...u.geteilt].flatMap((l) => [...offen(stand.todo_aufgaben, l.id), ...(alles ? erledigt(stand.todo_aufgaben, l.id) : [])].flatMap((a) => {
    const titel = a.titel.toLowerCase();
    const schritte = (a.schritte || []).map((s) => s.text);
    const ganz = [a.titel, a.beschreibung, ...schritte].join('\n').toLowerCase();
    if (!w.every((x) => ganz.includes(x))) return [];
    const fehlt = w.find((x) => !titel.includes(x));
    const schritt = fehlt && schritte.find((s) => s.toLowerCase().includes(fehlt));
    const text = !fehlt ? l.name : schritt ? `Schritt: ${schritt}` : `Beschreibung: ${ausschnitt(a.beschreibung, fehlt, 80)}`;
    return [{ id: a.id, eintrag: a.id, titel: a.titel, text: a.erledigt ? `Erledigt, ${text}` : text, geteilt: l.geteilt }];
  }));
}

function notizen(stand, w, alles, jetzt) {
  const namen = new Map(stand.labels.map((l) => [l.id, l.name]));
  return stand.notizen.flatMap((n) => {
    const ort = N.ort(n, jetzt);
    if (ort === 'papierkorb' || (ort === 'archiv' && !alles)) return [];
    const zeilen = N.zeilen(n.text);
    const titel = N.anzeigeTitel(n);
    const labels = (n.labels || []).map((id) => namen.get(id)).filter(Boolean);
    const ganz = [titel, n.quelle_titel, n.quelle_url, ...labels, ...zeilen].join('\n').toLowerCase();
    if (!w.every((x) => ganz.includes(x))) return [];
    const fehlt = w.find((x) => !titel.toLowerCase().includes(x));
    const hat = (t) => t.toLowerCase().includes(fehlt);
    const text = !fehlt ? N.vorschau(n, 100) : zeilen.some(hat) ? ausschnitt(zeilen.find(hat), fehlt)
      : labels.some(hat) ? `Label: ${labels.find(hat)}` : `Quelle: ${n.quelle_titel || n.quelle_url}`;
    return [{ id: n.id, eintrag: n.id, titel, text: ort === 'archiv' ? ['Archiv', text].filter(Boolean).join(', ') : text, geteilt: n.geteilt, spaeter: !!fehlt, am: Date.parse(n.geaendert_am) || 0 }];
  }).sort((a, b) => a.spaeter - b.spaeter || b.am - a.am);
}

const lesen = (stand, frage) => B.suchen(stand.lese_eintraege, Object.fromEntries(stand.lese_notizen.map((n) => [n.eintrag, n])), frage)
  .map(({ eintrag: e, ausschnitt: a }) => ({ id: e.id, eintrag: e.id, titel: B.anzeigeTitel(e), text: a || e.seite || '' }));

/** Schlüssel eines Termins an der Pinnwand: die Kennung bei Google, bei Serien die der Serie. */
export const terminPin = (t) => `s:${t.serie || t.id}`;

/** Von wiederkehrenden Terminen nur das nächste Mal, sonst das letzte. Kommendes zuerst, dann rückwärts. */
export function jeTermin(alle, heute) {
  const je = new Map();
  for (const t of [...alle].sort((a, b) => (a.tagVon < b.tagVon ? -1 : a.tagVon > b.tagVon ? 1 : (a.von || 0) - (b.von || 0)))) {
    const name = `${t.kalender} ${t.serie || t.id}`;
    const da = je.get(name);
    if (!da || da.tagVon < heute) je.set(name, t);
  }
  const liste = [...je.values()];
  const nach = (a, b) => (a.tagVon < b.tagVon ? -1 : a.tagVon > b.tagVon ? 1 : (a.von || 0) - (b.von || 0));
  return [...liste.filter((t) => t.tagVon >= heute).sort(nach), ...liste.filter((t) => t.tagVon < heute).sort((a, b) => nach(b, a))];
}

const NAH = { '-1': 'Gestern', 0: 'Heute', 1: 'Morgen' };
function wann({ tagVon: tag, ganztags, von }, heute) {
  const text = NAH[tageZwischen(heute, tag)] || `${TAGE_LANG[wochentag(tag) - 1]}, ${datumLang(tag)}${jahr(tag) === jahr(heute) ? '' : ` ${jahr(tag)}`}`;
  return ganztags ? text : `${text}, ${uhrzeit(von)}`;
}

const termineSuchen = (termine, w, heute) => jeTermin(termine, heute)
  .filter((t) => w.every((x) => `${t.titel}\n${t.ort}`.toLowerCase().includes(x)))
  .map((t) => ({ id: terminId(t), eintrag: terminPin(t), titel: t.titel, text: wann(t, heute) }));

/**
 * Sucht in allen Modulen; jedes Wort muss vorkommen. `alles` nimmt Erledigtes und das Archiv dazu.
 * Gibt [{ modul, treffer }] zurück, Module ohne Treffer fehlen.
 */
export function suchen({ stand, termine, heute, jetzt }, frage, { alles = false, ohne = [] } = {}) {
  const w = woerter(frage);
  if (!w.length) return [];
  return [
    ['todo', aufgaben(stand, w, alles)],
    ['kalender', termineSuchen(termine, w, heute)],
    ['notizen', notizen(stand, w, alles, jetzt)],
    ['bib', lesen(stand, frage)],
  ].map(([modul, treffer]) => ({ modul, treffer: treffer.filter((t) => !ohne.includes(sammelSchluessel(modul, t.eintrag))) }))
    .filter((g) => g.treffer.length);
}

export const anzahl = (gruppen) => gruppen.reduce((n, g) => n + g.treffer.length, 0);

// --- Sammlungen: eine gespeicherte Suche, nie ihre Treffer ---

export const sammelSchluessel = (modul, eintrag) => `${MODUL[modul]}/${eintrag}`;
/** „raclette “ und „Raclette“ sind dieselbe Sammlung. */
export const alsFrage = (text) => text.trim().toLowerCase().replace(/\s+/g, ' ').slice(0, 200);
export const vorhanden = (alle, text) => alle.find((s) => s.frage === alsFrage(text));
export const neueSammlung = (text, jetzt) => {
  const name = text.trim().slice(0, 100);
  return { name: name.charAt(0).toUpperCase() + name.slice(1), frage: alsFrage(text), geteilt: false, aus: [], angelegt: new Date(jetzt).toISOString() };
};
export const sammelText = (n) => (n === 0 ? 'Gerade passt nichts' : n === 1 ? '1 Eintrag' : `${n} Einträge`);

// --- Pinnwand: nur Verweise, das Gezeigte kommt aus den Modulen ---

export const haengt = (pins, modul, eintrag) => pins.filter((p) => p.modul === MODUL[modul] && p.eintrag === eintrag);
const neuesteZuerst = (a, b) => (b.angelegt || '').localeCompare(a.angelegt || '');

/** Offenes ohne Tag: Wichtiges zuerst, dann das Neueste. Was heute in Mein Tag steht, fehlt. */
export function irgendwann(stand, heute) {
  const heutig = new Set(stand.todo_mein_tag.filter((e) => e.tag === heute).map((e) => e.aufgabe));
  return stand.todo_aufgaben.filter((a) => !a.erledigt && !a.faellig && !heutig.has(a.id))
    .sort((a, b) => !!b.wichtig - !!a.wichtig || (b.erstellt_am || '').localeCompare(a.erstellt_am || ''));
}

/**
 * Was angeheftet ist und diese Person sehen darf, zuletzt Angeheftetes zuerst. Termine haben `tage` bis
 * dahin; vergangene fallen weg.
 */
export function zettel({ stand, termine, heute }) {
  const listen = new Map(stand.todo_listen.map((l) => [l.id, l]));
  const kommend = jeTermin(termine, heute).filter((t) => t.tagBis >= heute);
  const finden = {
    todo: (id) => {
      const a = stand.todo_aufgaben.find((x) => x.id === id && !x.erledigt);
      const l = listen.get(a?.liste);
      return a && { id, titel: a.titel, text: [l?.name, a.faellig && faelligText(a.faellig, heute)].filter(Boolean).join(', '), geteilt: !!l?.geteilt };
    },
    notizen: (id) => {
      const n = stand.notizen.find((x) => x.id === id && !x.geloescht_am);
      return n && { id, titel: N.anzeigeTitel(n), text: N.vorschau(n, 120), geteilt: !!n.geteilt };
    },
    leseliste: (id) => {
      const e = stand.lese_eintraege.find((x) => x.id === id);
      return e && { id, titel: B.anzeigeTitel(e), text: e.seite || '' };
    },
    kalender: (pin) => {
      const t = kommend.find((x) => terminPin(x) === pin);
      return t && { id: terminId(t), titel: t.titel, text: '', tage: Math.max(0, tageZwischen(heute, t.tagVon)) };
    },
  };
  const gesehen = new Set();
  return [...stand.pinnwand].sort(neuesteZuerst).flatMap((p) => {
    const name = `${p.modul}/${p.eintrag}`;
    const z = !gesehen.has(name) && finden[p.modul]?.(p.eintrag);
    if (!z) return [];
    gesehen.add(name);
    return [{ ...z, eintrag: p.eintrag, modul: Object.keys(MODUL).find((m) => MODUL[m] === p.modul) }];
  });
}

export const tageText = (n) => (n === 0 ? 'Heute ist es so weit' : n === 1 ? 'Tag bis' : 'Tage bis');
export const sammlungen = (stand) => [...stand.sammlungen].sort(neuesteZuerst);
