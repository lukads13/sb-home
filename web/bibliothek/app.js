// Bibliothek am PC: Liste, Eintrag und Notizen. Daten direkt aus PocketBase am Heimserver.
import * as L from './logik.js';
import { Heimserver, PROFILE } from './heimserver.js';

const EINTRAG_FELDER = 'id,url,titel,seite,art,kategorie,status,wiedervorlage,gespeichert';
const NOTIZ_FELDER = 'id,eintrag,zitate,gedanke';
const ANSICHT = 'bibliothek_ansicht';

const server = new Heimserver();
const $ = (id) => document.getElementById(id);

const gemerkt = JSON.parse(localStorage.getItem(ANSICHT) || '{}');
const s = {
  bereich: gemerkt.bereich || 'Lesen',
  reiter: gemerkt.reiter || 'Neu',
  kategorie: '',
  sortierung: gemerkt.sortierung || 'Standard',
  frage: '',
  notizenAn: false,
  wahl: null,
  wvOffen: false,
  eintraege: [],
  notizen: {},
  entwurf: null, // {id, gedanke} solange die Notiz ungespeichert ist
  geladen: 0,
  profilWahl: server.profil || PROFILE[0].name,
};

function ansichtMerken() {
  localStorage.setItem(ANSICHT, JSON.stringify({ bereich: s.bereich, reiter: s.reiter, sortierung: s.sortierung }));
}

/** Kleiner Baukasten für Elemente, Text immer als Text (nie als HTML). */
function h(tag, attr = {}, ...kinder) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attr)) {
    if (v == null || v === false) continue;
    if (k.startsWith('on')) el.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === 'class') el.className = v;
    else el.setAttribute(k, v === true ? '' : String(v));
  }
  for (const k of kinder.flat()) if (k != null && k !== false) el.append(k instanceof Node ? k : String(k));
  return el;
}

let toastZeit;
function sag(text) {
  const t = $('toast');
  t.textContent = text;
  t.hidden = false;
  clearTimeout(toastZeit);
  toastZeit = setTimeout(() => { t.hidden = true; }, 3200);
}

async function versuche(arbeit) {
  try {
    return await arbeit();
  } catch (f) {
    if (f.status === 401) { zeigeAnmelden('Die Anmeldung ist abgelaufen. Bitte neu anmelden.'); return undefined; }
    sag(f.message);
    return undefined;
  }
}

// ---------- Anmelden ----------

function zeigeAnmelden(fehler = '') {
  document.body.classList.remove('ist-angemeldet');
  for (const el of document.querySelectorAll('.nur-angemeldet')) el.hidden = true;
  $('bibliothek').hidden = true;
  $('laden').hidden = true;
  $('anmelden').hidden = false;
  const profile = $('profile');
  profile.replaceChildren(...PROFILE.map((p) => h('button', {
    type: 'button', role: 'radio', class: 'pille', 'aria-checked': p.name === s.profilWahl,
    onclick: () => { s.profilWahl = p.name; zeigeAnmelden(); $('passwort').focus(); },
  }, p.name)));
  $('anmelde-fehler').textContent = fehler;
  $('anmelde-fehler').hidden = !fehler;
  $('passwort').focus();
}

$('anmelde-form').addEventListener('submit', async (ev) => {
  ev.preventDefault();
  const knopf = ev.submitter;
  if (knopf) knopf.disabled = true;
  try {
    await server.anmelden(s.profilWahl, $('passwort').value);
    $('passwort').value = '';
    await starten();
  } catch (f) {
    zeigeAnmelden(f.message);
  } finally {
    if (knopf) knopf.disabled = false;
  }
});

$('abmelden').addEventListener('click', async () => {
  await notizSichern();
  server.abmelden();
  s.eintraege = [];
  s.notizen = {};
  s.wahl = null;
  zeigeAnmelden();
});

// ---------- Laden ----------

async function laden() {
  const [eintraege, notizen] = await Promise.all([
    server.alle('lese_eintraege', EINTRAG_FELDER),
    server.alle('lese_notizen', NOTIZ_FELDER),
  ]);
  s.eintraege = eintraege;
  s.notizen = Object.fromEntries(notizen.map((n) => [n.eintrag, n]));
  s.geladen = Date.now();
}

async function starten() {
  $('anmelden').hidden = true;
  $('laden').hidden = false;
  try {
    await server.erneuern();
    await laden();
  } catch (f) {
    if (f.status === 401 || !server.angemeldet) { zeigeAnmelden(f.status === 401 ? 'Bitte neu anmelden.' : ''); return; }
    $('laden').textContent = f.message;
    return;
  }
  $('laden').hidden = true;
  for (const el of document.querySelectorAll('.nur-angemeldet')) el.hidden = false;
  $('bibliothek').hidden = false;
  $('profil-name').textContent = server.profil || '';
  allesZeigen();
}

// Kommt das Fenster wieder nach vorn, holt die Seite den Stand vom Handy nach.
document.addEventListener('visibilitychange', async () => {
  if (document.visibilityState !== 'visible' || !server.angemeldet || Date.now() - s.geladen < 30_000) return;
  if (s.entwurf) return; // eine offene Notiz nicht überschreiben
  await versuche(async () => { await laden(); allesZeigen(); });
});

// ---------- Was gerade sichtbar ist ----------

function sichtbar() {
  if (s.notizenAn) {
    return L.mitNotizen(s.eintraege, s.notizen).map((e) => ({ eintrag: e, ausschnitt: L.notizAuszug(s.notizen[e.id]) }));
  }
  if (s.frage.trim()) {
    return L.suchen(s.eintraege, s.notizen, s.frage, { bereich: s.bereich, sortierung: s.sortierung })
      .filter((t) => !s.kategorie || t.eintrag.kategorie === s.kategorie);
  }
  return L.filtern(s.eintraege, { bereich: s.bereich, status: s.reiter, kategorie: s.kategorie || null, sortierung: s.sortierung })
    .map((e) => ({ eintrag: e, ausschnitt: null }));
}

function gewaehlt() {
  return s.eintraege.find((e) => e.id === s.wahl) || null;
}

function allesZeigen() {
  kopfZeigen();
  listeZeigen();
  eintragZeigen();
}

function kopfZeigen() {
  for (const b of document.querySelectorAll('[data-bereich]')) b.setAttribute('aria-selected', String(!s.notizenAn && b.dataset.bereich === s.bereich));
  for (const z of document.querySelectorAll('[data-zahl]')) z.textContent = s.eintraege.filter((e) => L.bereichVon(e) === z.dataset.zahl).length;
  $('notizen-zahl').textContent = L.mitNotizen(s.eintraege, s.notizen).length;
  $('notizen-knopf').setAttribute('aria-pressed', String(s.notizenAn));
}

function listeZeigen() {
  $('notizen-kopf').hidden = !s.notizenAn;
  $('listen-kopf').hidden = s.notizenAn;
  const suche = !!s.frage.trim();

  const n = L.anzahlJeStatus(s.eintraege, s.bereich, s.kategorie || null);
  $('reiter').replaceChildren(...L.BEREICHE[s.bereich].reiter.map((r) => h('button', {
    role: 'tab', 'aria-selected': !suche && r === s.reiter, title: L.ERKLAERUNG[r],
    onclick: () => { s.reiter = r; s.frage = ''; $('suche').value = ''; ansichtMerken(); listeZeigen(); },
  }, h('span', {}, r), h('span', {}, n[r]))));

  const kat = $('kategorie');
  kat.replaceChildren(h('option', { value: '' }, 'Kategorie: Alle'), ...L.kategorien(s.eintraege).map((k) => h('option', { value: k }, k)));
  kat.value = s.kategorie;
  const sort = $('sortierung');
  sort.replaceChildren(...Object.entries(L.SORTIERUNGEN).map(([k, t]) => h('option', { value: k }, t)));
  sort.value = s.sortierung;

  const zeilen = sichtbar();
  $('hinweis').textContent = suche
    ? `${zeilen.length} ${zeilen.length === 1 ? 'Treffer' : 'Treffer'} in allen Reitern`
    : L.ERKLAERUNG[s.reiter];

  const liste = $('zeilen');
  if (!zeilen.length) {
    liste.replaceChildren(h('div', { class: 'leer' }, s.notizenAn
      ? 'Noch keine Notizen. Wähle einen Eintrag und schreib etwas in das Feld „Notiz“.'
      : suche
        ? 'Nichts gefunden. Die Suche schaut in Titel, Quelle, Kategorie und Notizen.'
        : 'Hier liegt gerade nichts. Neue Links kommen über „Link hinzufügen“ oder am Handy über Teilen → Bibliothek.'));
    return;
  }
  liste.replaceChildren(...zeilen.map(({ eintrag: e, ausschnitt }) => {
    const anderBereich = s.notizenAn ? `${L.bereichVon(e)}, ` : '';
    const meta = anderBereich + L.unterzeile(e, !s.notizenAn && L.hatNotiz(s.notizen[e.id])) + (suche ? `, „${L.anzeigeStatus(e)}“` : '');
    return h('button', {
      class: 'zeile', role: 'option', 'aria-selected': e.id === s.wahl, 'data-id': e.id,
      onclick: () => waehlen(e.id),
    },
    h('span', { class: `punkt${L.bereichVon(e) === 'Videos' ? ' video' : ''}`, 'aria-hidden': 'true' }),
    h('span', { class: 'zeile-text' },
      h('span', { class: 'zeile-titel' }, L.anzeigeTitel(e)),
      h('span', { class: 'zeile-meta' }, meta),
      ausschnitt ? h('span', { class: 'zeile-auszug' }, ausschnitt) : null));
  }));
}

async function waehlen(id) {
  if (id === s.wahl) return;
  await notizSichern();
  s.wahl = id;
  s.wvOffen = false;
  for (const z of document.querySelectorAll('.zeile')) z.setAttribute('aria-selected', String(z.dataset.id === id));
  eintragZeigen();
}

// Pfeiltasten in der Liste, „/“ springt in die Suche.
$('zeilen').addEventListener('keydown', (ev) => {
  if (ev.key !== 'ArrowDown' && ev.key !== 'ArrowUp') return;
  ev.preventDefault();
  const ids = [...document.querySelectorAll('.zeile')].map((z) => z.dataset.id);
  if (!ids.length) return;
  const i = ids.indexOf(s.wahl);
  const neu = ids[Math.max(0, Math.min(ids.length - 1, i < 0 ? 0 : i + (ev.key === 'ArrowDown' ? 1 : -1)))];
  waehlen(neu).then(() => document.querySelector(`.zeile[data-id="${neu}"]`)?.focus());
});
document.addEventListener('keydown', (ev) => {
  if (ev.key === '/' && !['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement?.tagName) && server.angemeldet) {
    ev.preventDefault();
    $('suche').focus();
  }
});

// ---------- Eintrag rechts ----------

function eintragZeigen() {
  const ziel = $('eintrag');
  const e = gewaehlt();
  if (!e) {
    ziel.replaceChildren(h('p', { class: 'leer-rechts' }, 'Wähle links einen Eintrag.'));
    return;
  }
  const bereich = L.bereichVon(e);
  const video = bereich === 'Videos';
  const status = L.anzeigeStatus(e);

  const statusKnoepfe = L.BEREICHE[bereich].reiter.map((r) => h('button', {
    class: 'pille', 'aria-pressed': r === status, title: L.ERKLAERUNG[r],
    onclick: () => {
      if (r === 'Wiedervorlage') { s.wvOffen = !s.wvOffen; eintragZeigen(); return; }
      statusSetzen(e, r);
    },
  }, r));

  const wann = s.wvOffen ? h('div', { class: 'wann' },
    h('span', {}, 'Wieder anzeigen:'),
    ...Object.entries(L.WANN).map(([text, tage]) => h('button', {
      class: 'knopf-umriss klein', onclick: () => statusSetzen(e, 'Wiedervorlage', L.wiedervorlageAm(new Date(), tage)),
    }, text)),
    h('input', {
      type: 'date', 'aria-label': 'Tag wählen', min: L.wiedervorlageAm(new Date(), 1),
      onchange: (ev) => ev.target.value && statusSetzen(e, 'Wiedervorlage', ev.target.value),
    })) : null;

  const wvText = status === 'Wiedervorlage' && e.wiedervorlage
    ? h('span', { class: 'klein leise' }, `Wieder am ${L.datumText(e.wiedervorlage)}. Die Erinnerung kommt am Handy.`)
    : null;

  const katWahl = h('select', {
    onchange: (ev) => aendern(e, { kategorie: ev.target.value }, `Kategorie „${ev.target.value || 'keine'}“.`),
  }, h('option', { value: '' }, 'Keine'), ...L.kategorien(s.eintraege).map((k) => h('option', { value: k }, k)));
  katWahl.value = e.kategorie || '';

  ziel.replaceChildren(h('div', { class: 'eintrag-innen' },
    h('div', {},
      h('div', { class: 'quelle' }, [bereich, e.seite].filter(Boolean).join(', ')),
      h('h1', {}, L.anzeigeTitel(e))),
    h('div', { class: 'reihe' },
      h('button', { class: 'knopf-voll', onclick: () => original(e) }, video ? 'Im Original ansehen' : 'Im Original lesen'),
      h('button', { class: 'knopf-umriss', onclick: () => kopieren(e.url, 'Link kopiert.') }, 'Link kopieren')),
    h('div', { class: 'feld status' },
      h('span', {}, 'Status'),
      h('div', { class: 'reihe' }, statusKnoepfe),
      wann, wvText),
    h('label', { class: 'feld' }, 'Kategorie', katWahl),
    notizTeil(e),
    h('div', { class: 'unten' },
      h('button', { class: 'knopf-link', onclick: () => verschieben(e) }, video ? 'Zu „Lesen“ verschieben' : 'Zu „Videos“ verschieben'),
      h('button', { class: 'knopf-link gefahr', onclick: () => loeschenFragen(e) }, 'Löschen'))));
}

// ---------- Notiz ----------

function gespeicherterGedanke(id) {
  return s.notizen[id]?.gedanke || '';
}

/** Notiz-Karte: markierte Stellen vom Handy, eigene Gedanken, bei Videos Sprungmarken. */
function notizTeil(e) {
  const n = s.notizen[e.id];
  const video = L.bereichVon(e) === 'Videos';
  const zitate = n?.zitate || [];
  const text = s.entwurf?.id === e.id ? s.entwurf.gedanke : gespeicherterGedanke(e.id);

  const feld = h('textarea', {
    'aria-label': 'Eigene Gedanken',
    placeholder: video ? 'Was nimmst du mit? Zeiten wie 4:30 werden zu Sprungmarken.' : 'Eigene Gedanken',
  });
  feld.value = text;
  const sprung = h('div', { class: 'sprung', 'aria-live': 'polite' });
  const speichern = h('button', { class: 'knopf-voll', onclick: () => notizSichern(true) }, 'Speichern');
  const stand = h('span', { class: 'klein leise' });

  const auffrischen = () => {
    const geaendert = feld.value !== gespeicherterGedanke(e.id);
    speichern.disabled = !geaendert;
    stand.textContent = geaendert ? 'Nicht gespeichert' : (n ? 'Geteilt mit dem Handy' : '');
    if (video && L.springbar(e.url)) {
      const marken = L.zeitmarken(feld.value);
      sprung.replaceChildren(...(marken.length
        ? ['Springen zu ', ...marken.flatMap((m, i) => [i ? ', ' : '', h('a', { href: L.linkAb(e.url, m.sekunden), target: '_blank', rel: 'noopener' }, m.text)])]
        : []));
    }
  };
  feld.addEventListener('input', () => {
    s.entwurf = { id: e.id, gedanke: feld.value };
    auffrischen();
  });
  feld.addEventListener('keydown', (ev) => {
    if ((ev.ctrlKey || ev.metaKey) && (ev.key === 's' || ev.key === 'Enter')) {
      ev.preventDefault();
      notizSichern(true);
    }
  });
  auffrischen();

  return h('div', { class: 'karte notiz' },
    h('div', { class: 'notiz-kopf' }, h('h2', {}, 'Notiz'), stand),
    zitate.map((z) => h('div', { class: 'zitat' }, `„${z}“`)),
    zitate.length ? null : h('span', { class: 'klein leise' }, video
      ? 'Freier Text. Zeiten wie 12:34 öffnen das Video an dieser Stelle.'
      : 'Noch keine markierten Stellen. Markieren geht in der Leseansicht am Handy.'),
    feld,
    sprung,
    h('div', { class: 'reihe' },
      speichern,
      h('button', {
        class: 'knopf-umriss',
        onclick: () => {
          const gedanke = s.entwurf?.id === e.id ? s.entwurf.gedanke : gespeicherterGedanke(e.id);
          const md = L.alsMarkdown(e, { zitate, gedanke });
          kopieren(md, video && L.springbar(e.url) ? 'Kopiert, Zeiten als Links an die Stelle.' : 'Als Markdown kopiert.');
        },
      }, 'Als Markdown kopieren')));
}

let sichert = null;

/**
 * Speichert die offene Notiz, falls sie sich geändert hat. Läuft auch beim Wechsel des Eintrags,
 * damit nichts verloren geht. [zeigen] meldet das Ergebnis und zeigt die Karte neu.
 */
async function notizSichern(zeigen = false) {
  if (sichert) await sichert;
  const entwurf = s.entwurf;
  if (!entwurf || entwurf.gedanke === gespeicherterGedanke(entwurf.id)) {
    s.entwurf = null;
    return;
  }
  sichert = (async () => {
    const alt = s.notizen[entwurf.id];
    let ok;
    if (alt) {
      ok = await versuche(() => server.aendern('lese_notizen', alt.id, { gedanke: entwurf.gedanke }));
      if (ok) alt.gedanke = entwurf.gedanke;
    } else {
      const neu = { id: L.neueId(), eintrag: entwurf.id, zitate: [], gedanke: entwurf.gedanke, besitzer: server.nutzer.id };
      ok = await versuche(() => server.anlegen('lese_notizen', neu));
      if (ok) s.notizen[entwurf.id] = { id: neu.id, eintrag: neu.eintrag, zitate: [], gedanke: neu.gedanke };
    }
    if (!ok) return false;
    if (s.entwurf === entwurf) s.entwurf = null;
    kopfZeigen();
    if (zeigen) {
      listeZeigen();
      eintragZeigen();
      sag('Notiz gespeichert. Das Handy sieht sie beim nächsten Abgleich.');
    }
    return true;
  })();
  try {
    await sichert;
  } finally {
    sichert = null;
  }
}

// Beim Schließen des Tabs warnt der Browser, wenn noch etwas ungespeichert ist.
window.addEventListener('beforeunload', (ev) => {
  if (s.entwurf && s.entwurf.gedanke !== gespeicherterGedanke(s.entwurf.id)) ev.preventDefault();
});

function original(e) {
  const fenster = window.open(e.url, '_blank', 'noopener');
  if (!fenster) sag('Der Browser hat das neue Fenster blockiert.');
  const felder = L.beimOeffnen(e);
  if (felder) aendern(e, felder, 'Steht jetzt unter „Angefangen“.');
}

async function kopieren(text, meldung) {
  try {
    await navigator.clipboard.writeText(text);
    sag(meldung);
  } catch {
    sag('Kopieren ging nicht. Der Browser hat den Zugriff verweigert.');
  }
}

/** Ändert Felder am Heimserver und zeigt sofort den neuen Stand. */
async function aendern(e, felder, meldung) {
  const neu = await versuche(() => server.aendern('lese_eintraege', e.id, felder));
  if (!neu) return false;
  Object.assign(e, felder);
  allesZeigen();
  if (meldung) sag(meldung);
  return true;
}

function statusSetzen(e, status, tag = '') {
  s.wvOffen = false;
  const meldung = status === 'Wiedervorlage' ? `Wiedervorlage am ${L.datumText(tag)}.` : `Nach „${status}“ verschoben.`;
  return aendern(e, L.statusFelder(status, tag), meldung);
}

async function verschieben(e) {
  const ziel = L.bereichVon(e) === 'Videos' ? 'Lesen' : 'Videos';
  if (await aendern(e, L.verschieben(e, ziel), `Verschoben nach ${ziel}.`)) {
    // Der Eintrag bleibt gewählt; die Liste wechselt mit, damit man ihn weiter sieht.
    if (!s.notizenAn) {
      s.bereich = ziel;
      s.reiter = L.anzeigeStatus(e);
      ansichtMerken();
      allesZeigen();
    }
  }
}

function loeschenFragen(e) {
  const d = $('loeschen-dialog');
  $('loeschen-text').textContent = `„${L.anzeigeTitel(e)}“ verschwindet auch am Handy${L.hatNotiz(s.notizen[e.id]) ? ', zusammen mit der Notiz' : ''}.`;
  d.returnValue = '';
  d.onclose = async () => {
    if (d.returnValue !== 'ja') return;
    const ok = await versuche(async () => { await server.loeschen('lese_eintraege', e.id); return true; });
    if (!ok) return;
    s.eintraege = s.eintraege.filter((x) => x.id !== e.id);
    delete s.notizen[e.id];
    if (s.entwurf?.id === e.id) s.entwurf = null;
    s.wahl = null;
    allesZeigen();
    sag('Gelöscht.');
  };
  d.showModal();
}

// ---------- Kopf ----------

for (const b of document.querySelectorAll('[data-bereich]')) {
  b.addEventListener('click', async () => {
    await notizSichern();
    s.bereich = b.dataset.bereich;
    s.notizenAn = false;
    if (!L.BEREICHE[s.bereich].reiter.includes(s.reiter)) s.reiter = 'Neu';
    if (gewaehlt() && L.bereichVon(gewaehlt()) !== s.bereich) s.wahl = null;
    ansichtMerken();
    allesZeigen();
  });
}

$('suche').addEventListener('input', (ev) => {
  s.frage = ev.target.value;
  if (s.notizenAn && s.frage.trim()) { s.notizenAn = false; kopfZeigen(); }
  listeZeigen();
});
$('kategorie').addEventListener('change', (ev) => { s.kategorie = ev.target.value; listeZeigen(); });
$('sortierung').addEventListener('change', (ev) => { s.sortierung = ev.target.value; ansichtMerken(); listeZeigen(); });

function notizenUmschalten() {
  s.notizenAn = !s.notizenAn;
  s.frage = '';
  $('suche').value = '';
  if (s.notizenAn && !L.hatNotiz(s.notizen[s.wahl])) s.wahl = L.mitNotizen(s.eintraege, s.notizen)[0]?.id ?? null;
  allesZeigen();
}
$('notizen-knopf').addEventListener('click', async () => { await notizSichern(); notizenUmschalten(); });
$('zur-liste').addEventListener('click', async () => { await notizSichern(); notizenUmschalten(); });

// ---------- Link hinzufügen ----------

function hinzuVorschau() {
  const url = L.urlAusText($('hinzu-url').value);
  const vorschau = $('hinzu-vorschau');
  $('hinzu-speichern').disabled = !url;
  if (!url) { vorschau.textContent = 'Füge eine Adresse ein, die mit http beginnt.'; return; }
  const doppelt = s.eintraege.find((e) => e.url === url);
  if (doppelt) { vorschau.textContent = `Ist schon in der Bibliothek: „${L.anzeigeTitel(doppelt)}“.`; return; }
  const kat = L.kategorieVorschlag(url);
  vorschau.replaceChildren('Landet unter ', h('b', {}, `${L.istVideo(url) ? 'Videos' : 'Lesen'} › Neu`),
    kat ? `, Kategorie ${kat}.` : '.', ' Den Titel holt der Heimserver.');
}

$('hinzu-knopf').addEventListener('click', async () => {
  $('hinzu-url').value = '';
  try {
    const zwischenablage = await navigator.clipboard.readText();
    if (L.urlAusText(zwischenablage)) $('hinzu-url').value = L.urlAusText(zwischenablage);
  } catch { /* ohne Erlaubnis bleibt das Feld leer */ }
  hinzuVorschau();
  $('hinzu-dialog').showModal();
  $('hinzu-url').select();
});
$('hinzu-url').addEventListener('input', hinzuVorschau);
$('hinzu-abbrechen').addEventListener('click', () => $('hinzu-dialog').close());
$('hinzu-form').addEventListener('submit', async (ev) => {
  ev.preventDefault();
  const url = L.urlAusText($('hinzu-url').value);
  if (!url) return;
  const doppelt = s.eintraege.find((e) => e.url === url);
  $('hinzu-dialog').close();
  if (doppelt) { zeigeEintrag(doppelt); sag('War schon da, hier ist er.'); return; }
  const felder = L.neuerEintrag(url, server.nutzer.id);
  const angelegt = await versuche(() => server.anlegen('lese_eintraege', felder));
  if (!angelegt) return;
  const e = { ...felder, ...pick(angelegt) };
  delete e.besitzer;
  s.eintraege.push(e);
  zeigeEintrag(e);
  sag(`Gespeichert unter ${L.bereichVon(e)} › Neu.`);
  if (!e.titel) setTimeout(() => titelNachholen(e.id), 4000);
});

function pick(r) {
  const o = {};
  for (const k of EINTRAG_FELDER.split(',')) if (r[k] !== undefined) o[k] = r[k];
  return o;
}

async function titelNachholen(id) {
  const e = s.eintraege.find((x) => x.id === id);
  if (!e || e.titel) return;
  const frisch = await server.holen('lese_eintraege', id, EINTRAG_FELDER).catch(() => null);
  if (frisch?.titel) {
    Object.assign(e, pick(frisch));
    allesZeigen();
  }
}

function zeigeEintrag(e) {
  s.notizenAn = false;
  s.frage = '';
  $('suche').value = '';
  s.bereich = L.bereichVon(e);
  s.reiter = L.anzeigeStatus(e);
  s.kategorie = '';
  s.wahl = e.id;
  ansichtMerken();
  allesZeigen();
  document.querySelector(`.zeile[data-id="${e.id}"]`)?.scrollIntoView({ block: 'nearest' });
}

// ---------- Start ----------

if (server.angemeldet) starten();
else zeigeAnmelden();
