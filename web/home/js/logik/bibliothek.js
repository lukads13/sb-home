// Regeln der Bibliothek, entspricht LeseLogik.kt und VideoLogik.kt der App.
import { neueId } from '../daten.js';

export const KATEGORIEN = [
  'Arbeit & Karriere',
  'Kochen & Brot',
  'Freizeit & Kultur',
  'Fitness & Gesundheit',
  'Wissen & Lernen',
  'Technik & Basteln',
  'Haus & Küche',
  'Reisen & Draußen',
];

export const BEREICHE = {
  Lesen: { reiter: ['Neu', 'Wiedervorlage', 'Weiterverwenden', 'Gelesen'], fertig: 'Gelesen' },
  Videos: { reiter: ['Neu', 'Angefangen', 'Weiterverwenden', 'Gesehen'], fertig: 'Gesehen' },
};

export const ERKLAERUNG = {
  Neu: 'Noch nicht angeschaut',
  Wiedervorlage: 'Später nochmal, mit Erinnerung am Handy',
  Angefangen: 'Geöffnet, nicht fertig',
  Weiterverwenden: 'Fertig, du willst etwas daraus machen',
  Gelesen: 'Erledigt, bleibt als Archiv',
  Gesehen: 'Fertig geschaut, bleibt als Archiv',
};

export const SORTIERUNGEN = {
  Standard: 'Neueste zuerst',
  Aelteste: 'Älteste zuerst',
  Alphabet: 'Alphabetisch',
};

export const WANN = { Morgen: 1, 'In 1 Woche': 7, 'In 1 Monat': 30 };

const vergleich = new Intl.Collator('de').compare;

/** Datum als "YYYY-MM-DD" in Ortszeit. */
export function tagText(d) {
  const z = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${z(d.getMonth() + 1)}-${z(d.getDate())}`;
}

export function pbDatum(tag) {
  return `${tag} 00:00:00.000Z`;
}

export function wiedervorlageAm(heute, tage) {
  const d = new Date(heute.getFullYear(), heute.getMonth(), heute.getDate() + tage);
  return tagText(d);
}

/** Erste Web-Adresse in einem eingefügten Text. */
export function urlAusText(text) {
  const m = /https?:\/\/[^\s<>"]+/.exec(text || '');
  return m ? m[0].replace(/[.,);]+$/, '') : null;
}

export function seiteAusUrl(url) {
  const m = /^https?:\/\/(?:www\.)?([^/:?#]+)/.exec(url || '');
  return m ? m[1] : '';
}

/** Erkennt Videos an der Adresse: YouTube, Vimeo, TED-Talks, Instagram-Reels, TikTok. */
export function istVideo(url) {
  const seite = seiteAusUrl(url);
  const nachSchema = url.includes('://') ? url.slice(url.indexOf('://') + 3) : url;
  const pfad = nachSchema.includes('/') ? nachSchema.slice(nachSchema.indexOf('/') + 1).toLowerCase() : '';
  return (
    seite.endsWith('youtube.com') || seite === 'youtu.be' || seite.endsWith('vimeo.com') ||
    seite.endsWith('tiktok.com') ||
    (seite.endsWith('ted.com') && pfad.startsWith('talks/')) ||
    (seite.endsWith('instagram.com') && (pfad.startsWith('reel/') || pfad.startsWith('reels/')))
  );
}

export function bereichVon(e) {
  return e.art === 'Video' ? 'Videos' : 'Lesen';
}

/** Alte Status zeigt die App umgerechnet: bei Videos Gelesen als Gesehen, Wiedervorlage als Neu. */
export function umgerechnet(status, ziel) {
  if (ziel === 'Videos') {
    if (status === 'Gelesen') return 'Gesehen';
    if (status === 'Wiedervorlage') return 'Neu';
    return status;
  }
  if (status === 'Gesehen') return 'Gelesen';
  if (status === 'Angefangen') return 'Neu';
  return status;
}

export function anzeigeStatus(e) {
  return umgerechnet(e.status || 'Neu', bereichVon(e));
}

/** Felder, die sich beim Verschieben in den anderen Bereich ändern. */
export function verschieben(e, ziel) {
  if (bereichVon(e) === ziel) return {};
  const status = umgerechnet(e.status || 'Neu', ziel);
  return {
    art: ziel === 'Videos' ? 'Video' : 'Artikel',
    status,
    wiedervorlage: status === 'Wiedervorlage' ? e.wiedervorlage : '',
  };
}

/** Öffnen eines Videos: aus „Neu“ wird „Angefangen“. Liefert die geänderten Felder oder null. */
export function beimOeffnen(e) {
  return bereichVon(e) === 'Videos' && anzeigeStatus(e) === 'Neu' ? { status: 'Angefangen' } : null;
}

/** Felder für einen neuen Status; die Wiedervorlage braucht einen Tag. */
export function statusFelder(status, wiedervorlageTag = '') {
  return { status, wiedervorlage: status === 'Wiedervorlage' && wiedervorlageTag ? pbDatum(wiedervorlageTag) : '' };
}

const STICHWORTE = [
  ['Kochen & Brot', ['rezept', 'chefkoch', 'brot', 'backen', 'sauerteig', 'kochen', 'essen', 'kuche', 'küche', 'pasta']],
  ['Fitness & Gesundheit', ['fitness', 'training', 'laufen', 'gesund', 'yoga', 'workout', 'ernährung']],
  ['Reisen & Draußen', ['reise', 'wandern', 'urlaub', 'hotel', 'camping', 'berg', 'travel', 'hike']],
  ['Technik & Basteln', ['github', 'raspberry', 'arduino', 'android', 'kotlin', 'linux', 'diy', '3d', 'code']],
  ['Arbeit & Karriere', ['karriere', 'job', 'bewerbung', 'linkedin', 'leadership', 'management', 'business']],
  ['Haus & Küche', ['garten', 'haus', 'wohnung', 'möbel', 'putzen', 'ikea', 'renovier']],
  ['Freizeit & Kultur', ['film', 'musik', 'buch', 'theater', 'serie', 'spiel', 'konzert']],
  ['Wissen & Lernen', ['wikipedia', 'lernen', 'wissen', 'kurs', 'studie', 'science']],
];

export function kategorieVorschlag(url, titel = '') {
  const text = `${url} ${titel}`.toLowerCase();
  const treffer = STICHWORTE.find(([, worte]) => worte.some((w) => text.includes(w)));
  return treffer ? treffer[0] : null;
}

/** Felder für einen neuen Eintrag. Den Titel holt der Heimserver selbst. */
export function neuerEintrag(url, besitzer, jetzt = new Date()) {
  return {
    id: neueId(),
    url,
    titel: '',
    seite: seiteAusUrl(url),
    art: istVideo(url) ? 'Video' : 'Artikel',
    kategorie: kategorieVorschlag(url) || '',
    status: 'Neu',
    wiedervorlage: '',
    gespeichert: jetzt.toISOString().replace('T', ' '),
    besitzer,
  };
}

export function anzeigeTitel(e) {
  return (e.titel || '').trim() || e.seite || e.url;
}

/** "2020-03-27 00:00:00.000Z" -> "27.03.2020", sonst leer. */
export function datumText(wert) {
  const teile = (wert || '').slice(0, 10).split('-');
  if (teile.length !== 3 || teile.some((t) => !t)) return '';
  return `${teile[2]}.${teile[1]}.${teile[0]}`;
}

/** Zeile unter dem Titel: Quelle, Kategorie, Wiedervorlage oder Speicherdatum. */
export function unterzeile(e, mitNotiz = false) {
  const status = anzeigeStatus(e);
  const datum = status === 'Wiedervorlage' && e.wiedervorlage
    ? `wieder am ${datumText(e.wiedervorlage)}`
    : (datumText(e.gespeichert) ? `gespeichert ${datumText(e.gespeichert)}` : '');
  return [e.seite, e.kategorie, datum, mitNotiz ? 'mit Notiz' : ''].filter(Boolean).join(', ');
}

export function sortieren(liste, sortierung = 'Standard') {
  const kopie = [...liste];
  if (sortierung === 'Aelteste') return kopie.sort((a, b) => (a.gespeichert || '').localeCompare(b.gespeichert || ''));
  if (sortierung === 'Alphabet') return kopie.sort((a, b) => vergleich(anzeigeTitel(a), anzeigeTitel(b)));
  return kopie.sort((a, b) => (b.gespeichert || '').localeCompare(a.gespeichert || ''));
}

export function filtern(liste, { bereich = 'Lesen', status = 'Neu', kategorie = null, sortierung = 'Standard' } = {}) {
  return sortieren(
    liste.filter((e) => bereichVon(e) === bereich && anzeigeStatus(e) === status && (!kategorie || e.kategorie === kategorie)),
    sortierung,
  );
}

export function anzahlJeStatus(liste, bereich, kategorie = null) {
  const n = {};
  for (const s of BEREICHE[bereich].reiter) n[s] = 0;
  for (const e of liste) {
    if (bereichVon(e) !== bereich || (kategorie && e.kategorie !== kategorie)) continue;
    const s = anzeigeStatus(e);
    if (s in n) n[s]++;
  }
  return n;
}

export function notizText(n) {
  return n ? [...(n.zitate || []), n.gedanke || ''].join(' ') : '';
}

export function hatNotiz(n) {
  return !!n && ((n.zitate || []).length > 0 || (n.gedanke || '').trim() !== '');
}

/** Ein kurzes Stück Text rund um das gesuchte Wort. */
export function ausschnitt(text, wort, umfeld = 50) {
  const i = text.toLowerCase().indexOf(wort.toLowerCase());
  if (i < 0) return text.slice(0, umfeld * 2);
  const von = Math.max(0, i - umfeld);
  const bis = Math.min(text.length, i + wort.length + umfeld);
  return (von > 0 ? '…' : '') + text.slice(von, bis).trim() + (bis < text.length ? '…' : '');
}

/**
 * Sucht in allen Reitern eines Bereichs. Jedes Wort muss in Titel, Quelle, Adresse, Kategorie
 * oder Notiz vorkommen. Liefert {eintrag, ausschnitt}, der Ausschnitt nur bei Treffern in der Notiz.
 */
export function suchen(liste, notizen, frage, { bereich = null, sortierung = 'Standard' } = {}) {
  const woerter = (frage || '').toLowerCase().split(/\s+/).filter(Boolean);
  if (!woerter.length) return [];
  const treffer = [];
  for (const e of sortieren(liste, sortierung)) {
    if (bereich && bereichVon(e) !== bereich) continue;
    const nt = notizText(notizen[e.id]);
    const eigen = [e.titel, e.seite, e.url, e.kategorie].join(' ').toLowerCase();
    const alles = `${eigen} ${nt.toLowerCase()}`;
    if (!woerter.every((w) => alles.includes(w))) continue;
    const nurNotiz = woerter.find((w) => !eigen.includes(w));
    treffer.push({ eintrag: e, ausschnitt: nurNotiz ? ausschnitt(nt, nurNotiz) : null });
  }
  return treffer;
}

/** Kategorien zur Auswahl: die festen, dahinter alle, die Einträge sonst noch benutzen. */
export function kategorien(liste) {
  const benutzt = [...new Set(liste.map((e) => (e.kategorie || '').trim()).filter((k) => k && !KATEGORIEN.includes(k)))];
  return [...KATEGORIEN, ...benutzt.sort(vergleich)];
}

/** Alle Einträge mit Notiz, über beide Bereiche, nach Titel. */
export function mitNotizen(liste, notizen) {
  return liste.filter((e) => hatNotiz(notizen[e.id])).sort((a, b) => vergleich(anzeigeTitel(a), anzeigeTitel(b)));
}

export function notizAuszug(n) {
  if (!n) return '';
  if ((n.zitate || []).length) return `„${n.zitate[0]}“`;
  return (n.gedanke || '').trim().split('\n')[0];
}

// ---------- Videos: Zeiten ----------

function abfrage(url, name) {
  const q = url.includes('?') ? url.slice(url.indexOf('?') + 1).split('#')[0] : '';
  for (const teil of q.split('&')) {
    const [k, v] = teil.split('=');
    if (k === name && v) return decodeURIComponent(v);
  }
  return null;
}

const YOUTUBE_ID = /^[A-Za-z0-9_-]{11}$/;

/** {art: 'YouTube'|'Vimeo', id} oder {art: 'Seite'|'Extern'}. */
export function quelle(url) {
  const seite = seiteAusUrl(url);
  const nachSchema = url.includes('://') ? url.slice(url.indexOf('://') + 3) : url;
  const pfad = (nachSchema.includes('/') ? nachSchema.slice(nachSchema.indexOf('/') + 1) : '').split('#')[0];
  const ohneAbfrage = pfad.split('?')[0];
  if (seite === 'youtu.be') {
    const id = ohneAbfrage.split('/')[0];
    return YOUTUBE_ID.test(id) ? { art: 'YouTube', id } : { art: 'Seite' };
  }
  if (seite.endsWith('youtube.com') || seite.endsWith('youtube-nocookie.com')) {
    const ausPfad = /^(?:shorts|embed|live|v)\/([^/?]+)/.exec(ohneAbfrage);
    const id = [abfrage(url, 'v'), ausPfad && ausPfad[1]].find((x) => x && YOUTUBE_ID.test(x));
    return id ? { art: 'YouTube', id } : { art: 'Seite' };
  }
  if (seite.endsWith('vimeo.com')) {
    const m = /(?:^|\/)(\d{5,})(?:\/|$)/.exec(ohneAbfrage);
    return m ? { art: 'Vimeo', id: m[1] } : { art: 'Seite' };
  }
  if (seite.endsWith('instagram.com') || seite.endsWith('tiktok.com')) return { art: 'Extern' };
  return { art: 'Seite' };
}

/** Adresse zum Ansehen ab einer Stelle; ohne bekannten Anbieter die Originaladresse. */
export function linkAb(url, sekunden) {
  const q = quelle(url);
  const s = Math.floor(sekunden);
  if (q.art === 'YouTube') return `https://www.youtube.com/watch?v=${q.id}${s >= 1 ? `&t=${s}s` : ''}`;
  if (q.art === 'Vimeo') return `https://vimeo.com/${q.id}${s >= 1 ? `#t=${s}s` : ''}`;
  return url;
}

export function springbar(url) {
  const a = quelle(url).art;
  return a === 'YouTube' || a === 'Vimeo';
}

const ZEIT = /(?<![\d:])(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)(?![\d:])/g;

/** Zeiten wie 4:30 oder 1:02:03 im Text: {von, bis, text, sekunden}. */
export function zeitmarken(text) {
  const marken = [];
  for (const m of (text || '').matchAll(ZEIT)) {
    const s = (Number(m[1] || 0) * 3600) + Number(m[2]) * 60 + Number(m[3]);
    marken.push({ von: m.index, bis: m.index + m[0].length, text: m[0], sekunden: s });
  }
  return marken;
}

/** Bei YouTube und Vimeo werden Zeiten zu Markdown-Links an die Stelle. */
export function zeitenVerlinken(text, url) {
  if (!springbar(url)) return text;
  let ergebnis = text;
  for (const z of zeitmarken(text).reverse()) {
    ergebnis = ergebnis.slice(0, z.von) + `[${z.text}](${linkAb(url, Math.max(1, z.sekunden))})` + ergebnis.slice(z.bis);
  }
  return ergebnis;
}

/** Notiz als Markdown, gleich wie am Handy. */
export function alsMarkdown(e, n) {
  let md = `## ${anzeigeTitel(e)}\n\n${e.url}\n`;
  const zitate = (n && n.zitate) || [];
  if (zitate.length) {
    md += '\n';
    for (const z of zitate) md += `> ${z.replace(/\n/g, ' ')}\n\n`;
  }
  const gedanke = ((n && n.gedanke) || '').trim();
  if (gedanke) {
    const text = bereichVon(e) === 'Videos' ? zeitenVerlinken(gedanke, e.url) : gedanke;
    md += (zitate.length ? '' : '\n') + text + '\n';
  }
  return md;
}

// ---------- Wiedervorlage und Angefangenes ----------

/** Einträge in der Wiedervorlage, deren Tag heute oder früher ist. */
export const faellig = (liste, heute) => liste.filter((e) => bereichVon(e) === 'Lesen' && e.status === 'Wiedervorlage'
  && (e.wiedervorlage || '').length >= 10 && e.wiedervorlage.slice(0, 10) <= heute);

/** Das zuletzt gespeicherte angefangene Video. Wie weit gelesen ist, weiß nur das Handy. */
export const angefangen = (liste) => filtern(liste, { bereich: 'Videos', status: 'Angefangen' })[0] || null;
