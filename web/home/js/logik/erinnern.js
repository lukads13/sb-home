// Vorschläge für „Erinnern“, entspricht ErinnerLogik.kt der App. Die Benachrichtigung kommt am Handy.
import { datumKurz, plusTage, tagVon } from './datum.js';

const am = (tag, stunde) => new Date(`${tag}T${String(stunde).padStart(2, '0')}:00:00`);

/** „Heute, 18:00“, „Morgen, 9:00“, „Mo., 21.12., 9:00“ */
export function text(zeit, heute) {
  const uhr = `${zeit.getHours()}:${String(zeit.getMinutes()).padStart(2, '0')}`;
  const tag = tagVon(zeit);
  if (tag === heute) return `Heute, ${uhr}`;
  return `${tag === plusTage(heute, 1) ? 'Morgen' : datumKurz(tag)}, ${uhr}`;
}

/** 18 Uhr, ab 17 Uhr die übernächste volle Stunde, nach 22 Uhr nichts mehr. */
export function spaeterHeute(jetzt) {
  const h = jetzt.getHours();
  if (h < 17) return am(tagVon(jetzt), 18);
  return h + 2 <= 23 ? am(tagVon(jetzt), h + 2) : null;
}

/** Was gerade wählbar ist. */
export function optionen(jetzt, faellig) {
  const heute = tagVon(jetzt);
  return [
    ['Später heute', spaeterHeute(jetzt)],
    ['Morgen', am(plusTage(heute, 1), 9)],
    ['1 Tag vorher', faellig && am(plusTage(faellig, -1), 9)],
    ['1 Woche vorher', faellig && am(plusTage(faellig, -7), 9)],
  ].filter(([, zeit]) => zeit && zeit > jetzt).map(([name, zeit]) => ({ name, zeit }));
}
