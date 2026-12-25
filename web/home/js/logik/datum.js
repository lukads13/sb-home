// Tage ohne Uhrzeit als Text „2026-12-25“, wie im Feld faellig am Heimserver.
// Gerechnet wird in UTC, damit die Zeitumstellung keinen Tag verschiebt.

export const TAGE_KURZ = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So'];
export const TAGE_LANG = ['Montag', 'Dienstag', 'Mittwoch', 'Donnerstag', 'Freitag', 'Samstag', 'Sonntag'];
export const MONATE = ['Januar', 'Februar', 'März', 'April', 'Mai', 'Juni', 'Juli', 'August', 'September', 'Oktober', 'November', 'Dezember'];

const zwei = (n) => String(n).padStart(2, '0');
const utc = (tag) => new Date(`${tag}T00:00:00Z`);
const text = (d) => d.toISOString().slice(0, 10);

/** Ein gültiger Tag oder null. */
export function lesen(wert) {
  const t = String(wert ?? '').slice(0, 10);
  if (!/^\d{4}-\d\d-\d\d$/.test(t)) return null;
  const d = utc(t);
  return Number.isNaN(d.getTime()) || text(d) !== t ? null : t;
}

/** Der Kalendertag eines Zeitpunkts in der Zeitzone des Browsers. */
export const tagVon = (zeit) => `${zeit.getFullYear()}-${zwei(zeit.getMonth() + 1)}-${zwei(zeit.getDate())}`;

export function plusTage(tag, n) {
  const d = utc(tag);
  d.setUTCDate(d.getUTCDate() + n);
  return text(d);
}

export const tageZwischen = (von, bis) => Math.round((utc(bis) - utc(von)) / 86400000);

/** 1 = Montag bis 7 = Sonntag, wie in der App. */
export const wochentag = (tag) => utc(tag).getUTCDay() || 7;
export const tagImMonat = (tag) => Number(tag.slice(8));
export const monat = (tag) => Number(tag.slice(5, 7));
export const jahr = (tag) => Number(tag.slice(0, 4));
export const monatslaenge = (j, m) => new Date(Date.UTC(j, m, 0)).getUTCDate();

/** n Monate weiter, am Tag `anker` oder am Monatsletzten. */
export function plusMonate(tag, n, anker = tagImMonat(tag)) {
  const alle = jahr(tag) * 12 + monat(tag) - 1 + n;
  const j = Math.floor(alle / 12);
  const m = (alle % 12) + 1;
  return `${String(j).padStart(4, '0')}-${zwei(m)}-${zwei(Math.min(anker, monatslaenge(j, m)))}`;
}

/** „Di., 15.12.“ */
export const datumKurz = (tag) => `${TAGE_KURZ[wochentag(tag) - 1]}., ${tagImMonat(tag)}.${monat(tag)}.`;

/** „15. Dezember“ */
export const datumLang = (tag) => `${tagImMonat(tag)}. ${MONATE[monat(tag) - 1]}`;
