// Reine Kalender-Rechnerei, entspricht KalenderLogik.kt und KalenderRaster.kt der App.
// Ein Termin hat `tagVon` und `tagBis` (einschließlich) und, wenn nicht ganztägig, `von` und `bis` in Millisekunden.
import { MONATE, TAGE_KURZ, TAGE_LANG, datumLang, jahr, monat, monatslaenge, plusTage, tagImMonat, tagVon, tageZwischen, wochentag } from './datum.js';

const TAG_MIN = 24 * 60;
const MIN_DAUER = 20;
const zwei = (n) => String(n).padStart(2, '0');

/** Adresse eines Termins: Ein Termin kann in zwei Kalendern stehen und hat dort dieselbe Id. */
export const schluessel = (t) => `${encodeURIComponent(t.id)}~${encodeURIComponent(t.kalender)}`;

/** Rechnet einen Termin vom Heimserver in die Zeitzone des Browsers um. */
export function einordnen(roh, kalender) {
  if (roh.ganztags) {
    // Google nennt als Ende den Tag danach
    const letzter = plusTage(roh.ende, -1);
    return { ...roh, kalender, tagVon: roh.beginn, tagBis: letzter < roh.beginn ? roh.beginn : letzter };
  }
  const von = Date.parse(roh.beginn);
  const bis = Math.max(von, Date.parse(roh.ende));
  // Ein Termin bis genau Mitternacht zählt nicht zum Folgetag
  return { ...roh, kalender, von, bis, tagVon: tagVon(new Date(von)), tagBis: tagVon(new Date(Math.max(von, bis - 1))) };
}

const reihenfolge = (a, b) => b.ganztags - a.ganztags || (a.von || 0) - (b.von || 0) || a.titel.localeCompare(b.titel, 'de');
export const termineAm = (termine, tag) => termine.filter((t) => t.tagVon <= tag && t.tagBis >= tag).sort(reihenfolge);

export const uhrzeit = (ms) => {
  const d = new Date(ms);
  return `${zwei(d.getHours())}:${zwei(d.getMinutes())}`;
};

/** Minuten seit Mitternacht nach der Uhr; andere Tage liegen am Rand. */
export function minutenAm(tag, ms) {
  const d = new Date(ms);
  const t = tagVon(d);
  if (t !== tag) return t < tag ? 0 : TAG_MIN;
  return d.getHours() * 60 + d.getMinutes();
}

/** Ordnet die Termine eines Tages (ohne ganztägige) in Spalten, damit sich überschneidende nebeneinander stehen. */
export function platzieren(termine, tag) {
  const zeitlich = termineAm(termine, tag).filter((t) => !t.ganztags).map((termin) => {
    const von = minutenAm(tag, termin.von);
    return { termin, von, bis: Math.max(minutenAm(tag, termin.bis), Math.min(TAG_MIN, von + MIN_DAUER)) };
  }).sort((a, b) => a.von - b.von || b.bis - a.bis);
  let gruppe = [];
  let ende = -1;
  const abschliessen = () => {
    const spalten = [];
    for (const p of gruppe) {
      const frei = spalten.findIndex((bis) => bis <= p.von);
      p.spalte = frei < 0 ? spalten.length : frei;
      spalten[p.spalte] = p.bis;
    }
    for (const p of gruppe) p.spalten = spalten.length;
    gruppe = [];
  };
  for (const p of zeitlich) {
    if (p.von >= ende) {
      abschliessen();
      ende = p.bis;
    } else ende = Math.max(ende, p.bis);
    gruppe.push(p);
  }
  abschliessen();
  return zeitlich;
}

/**
 * Welche Stunden die Wochenansicht zeigt: 7 bis 22 Uhr, mehr nur, wenn dort etwas liegt. Was vom Vortag
 * in die Nacht reicht, zieht die Seite nicht auf Mitternacht auf, es steht schon am Vortag.
 */
export function stunden(termine, tage) {
  const alle = tage.flatMap((tag) => platzieren(termine, tag).map((p) => ({ ...p, neu: p.termin.tagVon === tag })));
  return {
    von: Math.min(7, ...alle.filter((p) => p.neu).map((p) => Math.floor(p.von / 60))),
    bis: Math.max(22, ...alle.map((p) => Math.ceil(p.bis / 60))),
  };
}

/** Kalenderwoche nach ISO: die Woche gehört zum Jahr ihres Donnerstags. */
export function kw(tag) {
  const donnerstag = plusTage(tag, 4 - wochentag(tag));
  return Math.floor(tageZwischen(`${donnerstag.slice(0, 4)}-01-01`, donnerstag) / 7) + 1;
}

export const montag = (tag) => plusTage(tag, 1 - wochentag(tag));
const reihe = (von, n) => Array.from({ length: n }, (_, i) => plusTage(von, i));
export const wochenTage = (tag) => reihe(montag(tag), 7);

/** Alle Tage des Monatsrasters: volle Wochen vom ersten bis zum letzten Tag des Monats. */
export function monatsTage(tag) {
  const start = montag(`${tag.slice(0, 7)}-01`);
  const letzter = `${tag.slice(0, 7)}-${zwei(monatslaenge(jahr(tag), monat(tag)))}`;
  return reihe(start, tageZwischen(start, montag(letzter)) + 7);
}

export const monateVon = (von, bis) => {
  const liste = [];
  for (let m = von.slice(0, 7); m <= bis.slice(0, 7); m = plusTage(`${m}-28`, 4).slice(0, 7)) liste.push(m);
  return liste;
};

/** „Woche 52, 21. bis 27. Dezember“ */
export function wochenTitel(tag) {
  const t = wochenTage(tag);
  const [a, b] = [t[0], t[6]];
  return `Woche ${kw(a)}, ${monat(a) === monat(b) ? `${tagImMonat(a)}.` : datumLang(a)} bis ${datumLang(b)}`;
}
export const monatsTitel = (tag) => `${MONATE[monat(tag) - 1]} ${jahr(tag)}`;

const tagKurz = (tag) => `${TAGE_KURZ[wochentag(tag) - 1]}, ${tagImMonat(tag)}.${monat(tag)}.`;

/** „18:00 bis 19:30“, über Mitternacht mit Tag, „ganztägig“. */
export function zeitspanne(t) {
  if (t.ganztags) return t.tagVon === t.tagBis ? 'ganztägig' : `ganztägig bis ${tagKurz(t.tagBis)}`;
  if (t.von === t.bis) return uhrzeit(t.von);
  const ende = tagVon(new Date(t.bis));
  return `${uhrzeit(t.von)} bis ${ende === t.tagVon ? '' : `${tagKurz(ende)}, `}${uhrzeit(t.bis)}`;
}

/** „Donnerstag, 17. Dezember, 18:00 bis 19:30“ */
export const wann = (t) => `${TAGE_LANG[wochentag(t.tagVon) - 1]}, ${datumLang(t.tagVon)}, ${zeitspanne(t)}`;

/** Was in der Zeile eines Tages vorne steht: die Uhrzeit, bei Terminen vom Vortag „bis 10:00“. */
export function zeitAm(t, tag) {
  if (t.ganztags) return '';
  if (t.tagVon === tag) return uhrzeit(t.von);
  return t.tagBis === tag ? `bis ${uhrzeit(t.bis)}` : '';
}

/** Der heutige Tag: ganztägige Termine, was vorbei ist, und was noch kommt oder gerade läuft. */
export function tagesblatt(termine, heute, jetzt) {
  const alle = termineAm(termine, heute);
  const mitZeit = alle.filter((t) => !t.ganztags);
  return { ganztags: alle.filter((t) => t.ganztags), vorbei: mitZeit.filter((t) => t.bis <= jetzt), kommt: mitZeit.filter((t) => t.bis > jetzt) };
}

function dauer(ms) {
  const min = Math.floor(ms / 60000);
  if (min < 1) return 'gleich';
  if (min < 60) return min === 1 ? 'noch 1 Minute' : `noch ${min} Minuten`;
  const std = Math.floor((min + 30) / 60);
  return std === 1 ? 'noch 1 Stunde' : `noch ${std} Stunden`;
}

/** Der Tag in zwei kurzen Zeilen, z. B. „Frei bis 14:30“ und „noch 4 Stunden“. Ganztägiges belegt den Tag nicht. */
export function stand(termine, heute, jetzt) {
  const alle = termineAm(termine, heute).filter((t) => !t.ganztags && !t.abgesagt);
  const laeuft = alle.filter((t) => t.von <= jetzt && t.bis > jetzt).sort((a, b) => a.bis - b.bis)[0];
  if (laeuft) return { gross: laeuft.titel, klein: `bis ${uhrzeit(laeuft.bis)}`, termin: laeuft };
  const naechster = alle.find((t) => t.von > jetzt);
  if (naechster) return { gross: `Frei bis ${uhrzeit(naechster.von)}`, klein: dauer(naechster.von - jetzt), termin: naechster };
  return alle.length ? { gross: 'Ab jetzt frei', klein: 'keine Termine mehr' } : { gross: 'Heute frei', klein: 'keine Termine' };
}

/** „30 Minuten vorher“, „1 Stunde vorher“, „2 Tage vorher“, „Zum Beginn“. */
export function erinnerungText(minuten) {
  if (minuten <= 0) return 'Zum Beginn';
  const [n, eins, mehr] = minuten % TAG_MIN === 0 ? [minuten / TAG_MIN, 'Tag', 'Tage']
    : minuten % 60 === 0 ? [minuten / 60, 'Stunde', 'Stunden'] : [minuten, 'Minute', 'Minuten'];
  return `${n} ${n === 1 ? eins : mehr} vorher`;
}

const ZEICHEN = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: ' ', auml: 'ä', ouml: 'ö', uuml: 'ü', Auml: 'Ä', Ouml: 'Ö', Uuml: 'Ü', szlig: 'ß' };

/** Google liefert Beschreibungen teils als HTML; hier zählt nur der Text. */
export function reinText(text) {
  if (!/<\/?[a-z][^>]*>|&(#\d+|[a-z]+);/i.test(text)) return text.trim();
  return text
    .replace(/<li[^>]*>/gi, '• ')
    .replace(/<br\s*\/?>|<\/(p|div|li|ul|ol|h\d)>/gi, '\n')
    .replace(/<\/?[a-z][^>]*>/gi, '')
    .replace(/&(#\d+|[a-z]+);/gi, (ganz, z) => (z[0] === '#' ? String.fromCodePoint(Math.min(0x10ffff, Number(z.slice(1)))) : ZEICHEN[z] ?? ganz))
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

/** Dunkle oder helle Schrift auf einer Terminfarbe, je nachdem, was sich besser liest. */
export function schriftAuf(farbe) {
  if (!/^#[0-9a-f]{6}$/i.test(farbe)) return null;
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(farbe.slice(i, i + 2), 16) / 255).map((x) => (x <= 0.03928 ? x / 12.92 : ((x + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.19 ? '#231a45' : '#fff';
}
