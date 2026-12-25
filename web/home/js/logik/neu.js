// Versteht Tag, Uhrzeit und Link in einem frei getippten Text, z. B. „Zahnarzt am Freitag um 15 Uhr“.
// Feste Regeln, kein Dienst. Entspricht NeuLogik.kt der App.
import { TAGE_LANG, jahr, lesen as tagLesen, plusTage, wochentag } from './datum.js';

const LINK = /https?:\/\/[^\s<>"]+/;
const DATUM = /(?<![\d.])(?:am )?(\d{1,2})\.\s?(\d{1,2})\.(\d{4})?(?!\d)/i;
// „Guten Morgen“ ist kein Tag, darum zählt „Morgen“ groß nur am Anfang.
const NAH = /^(Heute|Morgen|Übermorgen)(?= )|(?<!\p{L})(heute|morgen|übermorgen)(?!\p{L})/u;
const WOCHENTAG = /(?<!\p{L})(?:am |nächsten )?(Montag|Dienstag|Mittwoch|Donnerstag|Freitag|Samstag|Sonntag)(?!\p{L})/iu;
const ZEIT = /(?<![\d.,:])(?:um )?(?:(\d{1,2})[:.](\d{2}) ?Uhr|(\d{1,2}):(\d{2})|(\d{1,2}) ?Uhr)(?![\d\p{L}])/iu;
const zwei = (n) => String(n).padStart(2, '0');

function ohne(t, m) {
  const r = (t.slice(0, m.index) + t.slice(m.index + m[0].length)).replace(/\s+/g, ' ').replaceAll(' ,', ',').replace(/^[ ,]+|[ ,]+$/g, '');
  return r.charAt(0).toUpperCase() + r.slice(1);
}

function tagFinden(t, heute) {
  let m = DATUM.exec(t);
  if (m) {
    const im = (j) => tagLesen(`${j}-${zwei(m[2])}-${zwei(m[1])}`);
    const tag = im(m[3] || jahr(heute));
    if (tag) return [!m[3] && tag < heute ? im(jahr(heute) + 1) || tag : tag, ohne(t, m)];
  }
  m = NAH.exec(t);
  if (m) return [plusTage(heute, ['heute', 'morgen', 'übermorgen'].indexOf(m[0].toLowerCase())), ohne(t, m)];
  m = WOCHENTAG.exec(t);
  if (m) {
    const ziel = TAGE_LANG.findIndex((n) => n.toLowerCase() === m[1].toLowerCase()) + 1;
    return [plusTage(heute, (ziel - wochentag(heute) + 7) % 7 || 7), ohne(t, m)];
  }
  return [null, t];
}

function zeitFinden(t) {
  const m = ZEIT.exec(t);
  if (!m) return [null, t];
  const [h, min] = [Number(m[1] ?? m[3] ?? m[5]), Number(m[2] ?? m[4] ?? 0)];
  return h > 23 || min > 59 ? [null, t] : [`${zwei(h)}:${zwei(min)}`, ohne(t, m)];
}

/** `titel` ist ohne Tag und Uhrzeit, `titelMitZeit` nur ohne Tag, für Einträge ohne Uhrzeit wie Aufgaben. */
export function verstehen(text, heute) {
  const roh = text.trim();
  const link = LINK.exec(roh);
  if (link) return { roh, titel: roh, titelMitZeit: roh, tag: null, zeit: null, url: link[0].replace(/[.,);]+$/, '') };
  const [tag, ohneTag] = tagFinden(roh, heute);
  const [zeit, ohneZeit] = zeitFinden(ohneTag);
  return { roh, titel: ohneZeit || roh, titelMitZeit: ohneTag || roh, tag, zeit, url: null };
}
