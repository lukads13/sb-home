// Regeln der Notizen, entspricht NotizLogik.kt und SuchLogik.kt der App.
import { MONATE, jahr, monat, plusTage, tageZwischen, tagImMonat, tagVon } from './datum.js';

export const MERKER_TAGE = 7;
export const PAPIERKORB_TAGE = 30;
export const MAX_TITEL = 300;
export const MAX_TEXT = 400000;
const TAG_MS = 86400000;

const zeit = (wert) => (wert ? new Date(wert).getTime() || 0 : 0);

/** 'uebersicht', 'archiv' oder 'papierkorb'. Ein abgelaufener Merker liegt ohne weitere Änderung im Archiv. */
export function ort(n, jetzt) {
  if (n.geloescht_am) return 'papierkorb';
  if (n.archiviert_am || (n.merker_bis && zeit(n.merker_bis) <= jetzt)) return 'archiv';
  return 'uebersicht';
}

export const istEigene = (x, ich) => !x.besitzer || x.besitzer === ich;

/** Laufende Merker zuerst (der älteste oben), dann Angeheftetes, dann das zuletzt Geänderte. */
export const uebersicht = (alle, nachschlagen, jetzt) => alle
  .filter((n) => ort(n, jetzt) === 'uebersicht' && !!n.nachschlagen === nachschlagen)
  .sort((a, b) => !a.merker_bis - !b.merker_bis
    || zeit(a.merker_bis) - zeit(b.merker_bis)
    || !a.angeheftet - !b.angeheftet
    || zeit(b.geaendert_am) - zeit(a.geaendert_am)
    || (a.id < b.id ? -1 : 1));

export const geteilt = (alle, jetzt) => [...uebersicht(alle, false, jetzt), ...uebersicht(alle, true, jetzt)].filter((n) => n.geteilt);

export const zuletzt = (alle, jetzt) => alle.filter((n) => ort(n, jetzt) === 'uebersicht').reduce((a, n) => (a && zeit(a.geaendert_am) >= zeit(n.geaendert_am) ? a : n), null);

export const archiv = (alle, jetzt) => alle.filter((n) => ort(n, jetzt) === 'archiv').sort((a, b) => zeit(b.archiviert_am || b.merker_bis) - zeit(a.archiviert_am || a.merker_bis));

/** Nur eigene: Was die andere Person gelöscht hat, liegt in ihrem Papierkorb. */
export const papierkorb = (alle, ich, jetzt) => alle.filter((n) => ort(n, jetzt) === 'papierkorb' && istEigene(n, ich)).sort((a, b) => zeit(b.geloescht_am) - zeit(a.geloescht_am));

// --- Änderungen, als Felder für den Heimserver ---

export const archivieren = (jetzt) => ({ archiviert_am: new Date(jetzt).toISOString() });
/** Ein Merker wird dabei zur gewöhnlichen Notiz, sonst wäre er gleich wieder weg. */
export const hervorholen = () => ({ archiviert_am: '', merker_bis: '' });
export const loeschen = (jetzt) => ({ geloescht_am: new Date(jetzt).toISOString() });
export const wiederherstellen = () => ({ geloescht_am: '' });
/** Angeheftetes und Nachgeschlagenes soll bleiben, darum endet dabei ein Merker. */
export const anheften = (an) => ({ angeheftet: an, ...(an ? { merker_bis: '' } : {}) });
export const nachschlagen = (an) => ({ nachschlagen: an, ...(an ? { merker_bis: '' } : {}) });
export const merker = (an, jetzt) => (an ? { merker_bis: new Date(jetzt + MERKER_TAGE * TAG_MS).toISOString(), angeheftet: false, nachschlagen: false } : { merker_bis: '' });

// --- Anzeige ---

export function teilText(n, ich, partner) {
  if (!istEigene(n, ich)) return `Von ${partner}`;
  return n.geteilt ? `Geteilt mit ${partner}` : null;
}

export function merkerText(bis, jetzt) {
  const tage = tageZwischen(tagVon(new Date(jetzt)), tagVon(new Date(bis)));
  if (tage <= 0) return 'noch heute';
  return tage === 1 ? 'noch bis morgen' : `noch ${tage} Tage`;
}

export function papierkorbText(geloescht, jetzt) {
  const rest = PAPIERKORB_TAGE - Math.floor((jetzt - zeit(geloescht)) / TAG_MS);
  return rest <= 1 ? 'verschwindet morgen' : `verschwindet in ${rest} Tagen`;
}

/** Heute die Uhrzeit, sonst „gestern“, „3. Dez.“ oder mit Jahr. */
export function datumText(wert, jetzt) {
  if (!zeit(wert)) return '';
  const d = new Date(wert);
  const tag = tagVon(d);
  const heute = tagVon(new Date(jetzt));
  if (tag === heute) return `${d.getHours()}:${String(d.getMinutes()).padStart(2, '0')}`;
  if (tag === plusTage(heute, -1)) return 'gestern';
  const name = MONATE[monat(tag) - 1];
  return `${tagImMonat(tag)}. ${name.length > 4 ? `${name.slice(0, 3)}.` : name}${jahr(tag) === jahr(heute) ? '' : ` ${jahr(tag)}`}`;
}

/** Titel, sonst die erste Zeile des Texts. */
export const anzeigeTitel = (n) => (n.titel || '').trim() || zeilen(n.text)[0] || 'Leere Notiz';

/** Der Anfang des Texts in einer Zeile, ohne das, was schon als Titel dasteht. */
export function vorschau(n, laenge = 160) {
  const z = zeilen(n.text);
  const text = ((n.titel || '').trim() ? z : z.slice(1)).join(' · ');
  return text.length <= laenge ? text : `${text.slice(0, laenge).trimEnd()} …`;
}

const HAKEN = /^\s*(?:>\s*)*[-*+] \[([ xX])\] /gm;
/** „2 von 5“ abgehakt, null ohne Haken. */
export function hakenStand(text) {
  const haken = [...(text || '').matchAll(HAKEN)];
  return haken.length ? `${haken.filter((h) => h[1].trim()).length} von ${haken.length}` : null;
}

/** Was unter einer Notiz in der Liste steht. */
export const merkmale = (n, labels, jetzt, unter) => [
  unter,
  n.merker_bis && ort(n, jetzt) === 'uebersicht' && `Merker, ${merkerText(n.merker_bis, jetzt)}`,
  n.angeheftet && 'Oben gehalten',
  hakenStand(n.text) && `${hakenStand(n.text)} erledigt`,
  labelsVon(n, labels).map((l) => l.name).join(', '),
].filter(Boolean).join(' · ');

const TABELLEN_LINIE = /^(?:\|?(?:\s*:?-{3,}:?\s*\|)+\s*(?::?-{3,}:?)?\s*|-{3,}|\*{3,}|```\w*)$/;
const ZEILENANFANG = /^(?:>\s*)*(?:#{1,6}\s+|(?:[-*+]|\d+[.)])\s+(?:\[[ xX]\]\s+)?|\[[ xX]\]\s+)?/;
const LINK = /!?\[([^\]]*)\]\([^)\s]*(?:\s+"[^"]*")?\)/g;
const HTML = /<\/?(?:u|br|b|i|em|strong|s|p)\s*\/?>/gi;
// **fett**, *kursiv*, ~~durch~~, ++unterstrichen++ und `Code`, nur paarweise und nicht nach einem \
const AUSZEICHNUNG = /(?<![\\\w])(\*{1,3}|~~|\+\+|`)(?=\S)(.+?)(?<=\S)(?<!\\)\1/g;
const MASKIERT = /\\([\\`*_{}[\]()#+\-.!~|>&<])/g;

/** Markdown als einfache Zeilen, zum Anzeigen und Suchen. Keine vollständige Umwandlung, nur lesbar. */
export const zeilen = (markdown) => (markdown || '').split('\n').map(zeile).filter(Boolean);

function zeile(roh) {
  let z = roh.trim();
  if (TABELLEN_LINIE.test(z)) return '';
  if (z.length > 1 && z.startsWith('|') && z.endsWith('|')) z = z.replace(/^\|+|\|+$/g, '').split('|').map((t) => t.trim()).filter(Boolean).join(', ');
  z = z.replace(ZEILENANFANG, '').replace(LINK, '$1').replace(HTML, '').replaceAll('&nbsp;', ' ');
  // Dreimal, weil Auszeichnungen ineinander stecken können
  for (let i = 0; i < 3; i++) z = z.replace(AUSZEICHNUNG, '$2');
  return z.replace(MASKIERT, '$1').replaceAll('&lt;', '<').replaceAll('&gt;', '>').replaceAll('&amp;', '&').trim();
}

// --- Labels ---

const labelIds = (n) => (Array.isArray(n.labels) ? n.labels : []);
export const sortiert = (labels) => [...labels].sort((a, b) => a.name.localeCompare(b.name, 'de'));
/** Gibt es den Namen schon, wird dieses Label genommen statt ein zweites angelegt. */
export const mitName = (labels, name) => labels.find((l) => l.name.trim().toLowerCase() === name.trim().toLowerCase()) || null;
export const umgeschaltet = (n, id) => (labelIds(n).includes(id) ? labelIds(n).filter((l) => l !== id) : [...labelIds(n), id]);
export const hatLabel = (n, id) => labelIds(n).includes(id);
export const labelsVon = (n, labels) => labelIds(n).map((id) => labels.find((l) => l.id === id)).filter(Boolean);
/** Labels, die in dieser Liste vorkommen, für die Filterleiste. */
export const benutzt = (labels, notizen) => sortiert(labels.filter((l) => notizen.some((n) => hatLabel(n, l.id))));
