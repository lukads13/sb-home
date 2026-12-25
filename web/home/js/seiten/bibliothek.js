import { html, useState } from '../ansicht.js';
import * as bibliothek from '../bibliothek.js';
import * as L from '../logik/bibliothek.js';
import { EintragKopf, Kopf, Leer, Reiter, Stand, Symbol, farbe } from '../teile.js';
import { Eingabe, Textfeld } from '../textfeld.js';

const SICHTEN = [['', 'Lesen'], ['videos', 'Videos'], ['notizen', 'Mit Notiz']];
const SORTIERUNG = 'sbhome_sortierung_bibliothek';

/** Die gewählte Kategorie gilt weiter, wenn man den Status wechselt. */
const gewaehlt = {};

const notizenVon = (stand) => Object.fromEntries(stand.lese_notizen.map((n) => [n.eintrag, n]));

export function BibliothekLinks({ k, ort }) {
  const letztes = L.angefangen(k.stand.lese_eintraege);
  return html`
    <${Kopf} titel="Bibliothek">${letztes && html`<${Stand} modul="bib" gross=${L.anzeigeTitel(letztes)} klein="angefangen" oeffnen=${() => k.oeffnen('bib', letztes.id)} />`}</${Kopf}>
    <${Reiter} modul="bib" aktiv=${ort.sicht === 'lesen' ? '' : ort.sicht} sichten=${SICHTEN} waehlen=${(s) => k.gehe(s ? `bib.${s}` : 'bib')} />
    ${ort.sicht === 'notizen' ? html`<${MitNotiz} k=${k} />` : html`<${Liste} key=${ort.sicht} k=${k} bereich=${ort.sicht === 'videos' ? 'Videos' : 'Lesen'} status=${ort.teil} />`}`;
}

export function EintragZeile({ k, e, unter }) {
  const an = k.offen?.id === e.id;
  return html`<div class=${`z${an ? ' an' : ''}`} style=${farbe('bib')}><span class="bo"><${Symbol} n="bib" /></span>
    <button class="t" aria-current=${an ? 'true' : null} onClick=${() => k.oeffnen('bib', e.id)}><b>${L.anzeigeTitel(e)}</b><small>${unter || L.unterzeile(e)}</small></button></div>`;
}

function Liste({ k, bereich, status }) {
  const { lese_eintraege: alle } = k.stand;
  const [frage, setFrage] = useState('');
  const [kategorie, setKategorie] = useState(gewaehlt[bereich] || '');
  const [sortierung, setSortierung] = useState(() => localStorage.getItem(SORTIERUNG) || 'Standard');
  const notizen = notizenVon(k.stand);
  const reiter = L.BEREICHE[bereich].reiter.includes(status) ? status : 'Neu';
  const zahl = L.anzahlJeStatus(alle, bereich, kategorie || null);
  const kategorien = L.kategorien(alle).filter((x) => x === kategorie || alle.some((e) => e.kategorie === x && L.bereichVon(e) === bereich));
  const treffer = frage.trim() ? L.suchen(alle, notizen, frage, { bereich, sortierung }).filter((t) => !kategorie || t.eintrag.kategorie === kategorie) : null;
  const zeilen = treffer || L.filtern(alle, { bereich, status: reiter, kategorie: kategorie || null, sortierung }).map((eintrag) => ({ eintrag }));
  const waehlen = (wert) => {
    gewaehlt[bereich] = wert;
    setKategorie(wert);
  };
  const sortieren = (wert) => {
    localStorage.setItem(SORTIERUNG, wert);
    setSortierung(wert);
  };
  return html`
    <div class="feld"><${Symbol} n="lupe" /><input type="search" value=${frage} onInput=${(v) => setFrage(v.target.value)} placeholder="Titel, Quelle oder Notiz suchen" aria-label="In der Bibliothek suchen" autocomplete="off" /></div>
    ${!treffer && html`<div class="knr" role="group" aria-label="Status" style=${farbe('bib')}>${L.BEREICHE[bereich].reiter.map((r) => html`<button class="kn" key=${r} aria-pressed=${String(r === reiter)} title=${L.ERKLAERUNG[r]}
      onClick=${() => k.gehe(`bib.${bereich.toLowerCase()}.${r}`)}>${r}${zahl[r] > 0 && ` (${zahl[r]})`}</button>`)}</div>`}
    <div class="neuwahl">
      <select aria-label="Kategorie" onChange=${(v) => waehlen(v.target.value)}><option value="">Alle Kategorien</option>${kategorien.map((x) => html`<option value=${x} selected=${x === kategorie}>${x}</option>`)}</select>
      <select aria-label="Sortieren" onChange=${(v) => sortieren(v.target.value)}>${Object.entries(L.SORTIERUNGEN).map(([w, t]) => html`<option value=${w} selected=${w === sortierung}>${t}</option>`)}</select>
    </div>
    ${treffer && html`<p class="leise" role="status">${treffer.length} Treffer unter ${bereich}</p>`}
    ${zeilen.map(({ eintrag: e, ausschnitt }) => html`<${EintragZeile} key=${e.id} k=${k} e=${e}
      unter=${ausschnitt || [L.unterzeile(e, L.hatNotiz(notizen[e.id])), treffer && L.anzeigeStatus(e)].filter(Boolean).join(', ')} />`)}
    ${!zeilen.length && html`<${Leer}>${!k.geladen ? 'Einen Moment …' : treffer ? 'Nichts gefunden. Gesucht wird in Titel, Quelle, Kategorie und Notizen.' : 'Hier liegt gerade nichts. Links kommen über „Neu“ oder am Handy über Teilen dazu.'}</${Leer}>`}`;
}

function MitNotiz({ k }) {
  const notizen = notizenVon(k.stand);
  const liste = L.mitNotizen(k.stand.lese_eintraege, notizen);
  return html`${liste.map((e) => html`<${EintragZeile} key=${e.id} k=${k} e=${e} unter=${L.notizAuszug(notizen[e.id])} />`)}
    ${!liste.length && html`<${Leer}>Noch keine Notizen. Öffne einen Eintrag und schreib etwas in das Feld „Notiz“.</${Leer}>`}`;
}

export const BibliothekRechts = () => html`<${Leer}>Wähl links einen Eintrag. Rechts stehen deine Notizen dazu.</${Leer}>`;

export function EintragSeite({ k, id }) {
  const e = k.daten.satz('lese_eintraege', id);
  const [wann, setWann] = useState(false);
  const [fragt, setFragt] = useState(false);
  if (!e) return html`<${EintragKopf} modul="bib" name="Bibliothek" schliessen=${k.schliessen} /><${Leer}>${k.geladen ? 'Diesen Eintrag gibt es nicht mehr.' : 'Einen Moment …'}</${Leer}>`;
  const bereich = L.bereichVon(e);
  const video = bereich === 'Videos';
  const status = L.anzeigeStatus(e);
  const wieder = status === 'Wiedervorlage' && L.datumText(e.wiedervorlage);
  const setzen = (s, tag) => {
    setWann(false);
    k.tun(() => bibliothek.statusSetzen(k.daten, id, s, tag));
  };
  const kopieren = (text, meldung) => navigator.clipboard.writeText(text).then(() => k.sagen(meldung), () => k.sagen('Kopieren ging nicht. Der Browser hat es nicht erlaubt.'));
  const geoeffnet = () => {
    const felder = L.beimOeffnen(e);
    if (felder && !k.daten.offline) k.tun(() => bibliothek.aendern(k.daten, id, felder, 'Liegt jetzt unter „Angefangen“'));
  };
  const loeschen = async () => (await k.tun(() => bibliothek.loeschen(k.daten, id))) && k.schliessen();
  const notiz = k.stand.lese_notizen.find((n) => n.eintrag === id);
  return html`
    <${EintragKopf} modul="bib" name=${bereich} schliessen=${k.schliessen} nadel=${k.nadel('bib', id)} />
    <h1>${L.anzeigeTitel(e)}</h1>
    <p class="leise">${[e.seite, L.datumText(e.gespeichert) && `gespeichert ${L.datumText(e.gespeichert)}`].filter(Boolean).join(', ')}</p>
    <div class="knr" style=${farbe('bib')}>
      ${/^https?:/i.test(e.url) && html`<a class="kn v" href=${e.url} target="_blank" rel="noopener noreferrer" onClick=${geoeffnet}><${Symbol} n="raus" />${video ? 'Im Original ansehen' : 'Im Original lesen'}</a>`}
      <button class="kn" onClick=${() => kopieren(e.url, 'Link kopiert')}>Link kopieren</button></div>
    <h2>Status</h2>
    <div class="knr" role="group" aria-label="Status" style=${farbe('bib')}>${L.BEREICHE[bereich].reiter.map((s) => html`<button class="kn" key=${s} aria-pressed=${String(s === status)} title=${L.ERKLAERUNG[s]}
      onClick=${() => (s === 'Wiedervorlage' ? setWann(!wann) : s !== status && setzen(s))}>${s}</button>`)}</div>
    ${wieder && !wann && html`<p class="leise">Wieder am ${wieder}. Die Erinnerung kommt am Handy.</p>`}
    ${wann && html`<div class="knr" role="group" aria-label="Wann wieder ansehen">${Object.entries(L.WANN).map(([name, tage]) => html`<button class="kn" onClick=${() => setzen('Wiedervorlage', L.wiedervorlageAm(new Date(), tage))}>${name}</button>`)}
      <${Eingabe} type="date" aria-label="An einem bestimmten Tag" min=${L.wiedervorlageAm(new Date(), 1)} wert=${(e.wiedervorlage || '').slice(0, 10)} uebernehmen=${(tag) => tag > k.heute && setzen('Wiedervorlage', tag)} /></div>`}
    <label class="zeilenfeld"><span>Kategorie</span><select onChange=${(v) => k.tun(() => bibliothek.aendern(k.daten, id, { kategorie: v.target.value }).then(() => null))}>
      ${['', ...L.kategorien(k.stand.lese_eintraege)].map((x) => html`<option value=${x} selected=${x === (e.kategorie || '')}>${x || 'Keine'}</option>`)}</select></label>
    <${EintragNotiz} k=${k} e=${e} notiz=${notiz} video=${video} kopieren=${kopieren} />
    ${fragt
      ? html`<div class="knr"><p>„${L.anzeigeTitel(e)}“ verschwindet auch am Handy${L.hatNotiz(notiz) ? ', zusammen mit der Notiz' : ''}.</p><button class="kn gefahr" onClick=${loeschen}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`
      : html`<div class="knr"><button class="kn" onClick=${() => k.tun(() => bibliothek.verschieben(k.daten, e))}>Zu ${video ? 'Lesen' : 'Videos'} verschieben</button><button class="kn" onClick=${() => setFragt(true)}>Eintrag löschen</button></div>`}`;
}

function EintragNotiz({ k, e, notiz, video, kopieren }) {
  const zitate = notiz?.zitate || [];
  const gedanke = notiz?.gedanke || '';
  const marken = video && L.springbar(e.url) ? L.zeitmarken(gedanke) : [];
  return html`<h2>Notiz</h2>
    ${zitate.map((z) => html`<blockquote>${z}</blockquote>`)}
    <${Textfeld} key=${e.id} id=${`${e.id}/gedanke`} name="Notiz zum Eintrag" klasse="gross" wert=${gedanke} offline=${k.daten.offline}
      platzhalter=${video ? 'Was nimmst du mit? Zeiten wie 4:30 werden zu Sprungmarken.' : 'Eigene Gedanken'}
      speichern=${(text) => k.tun(() => bibliothek.gedankeSchreiben(k.daten, e.id, text).then(() => null))} />
    ${marken.length > 0 && html`<p>Springen zu ${marken.map((m, i) => html`${i ? ', ' : ''}<a href=${L.linkAb(e.url, m.sekunden)} target="_blank" rel="noopener noreferrer">${m.text}</a>`)}</p>`}
    ${L.hatNotiz(notiz) && html`<div class="knr"><button class="kn" onClick=${() => kopieren(L.alsMarkdown(e, notiz), 'Notiz als Markdown kopiert')}>Als Markdown kopieren</button></div>`}`;
}

/** Einen Link hinzufügen. Zeigt vorher, wo er landet, und erkennt, was schon da ist. */
export function LinkFormular({ k, url: vorgabe = '', fertig }) {
  const [text, setText] = useState(vorgabe);
  const [laeuft, setLaeuft] = useState(false);
  const url = L.urlAusText(text);
  const da = url && k.stand.lese_eintraege.find((e) => e.url === url);
  const kategorie = url && L.kategorieVorschlag(url);
  const zeigen = (e) => {
    k.gehe(`bib.${L.bereichVon(e).toLowerCase()}.${L.anzeigeStatus(e)}`);
    k.oeffnen('bib', e.id);
    fertig();
  };
  async function speichern(v) {
    v.preventDefault();
    if (!url || laeuft) return;
    if (da) return zeigen(da);
    setLaeuft(true);
    let neu;
    const ok = await k.tun(async () => { neu = await bibliothek.linkAnlegen(k.daten, url); });
    setLaeuft(false);
    if (ok) zeigen(neu);
  }
  return html`<form onSubmit=${speichern} style=${farbe('bib')}>
    <div class="feld"><${Symbol} n="bib" /><input value=${text} onInput=${(v) => setText(v.target.value)} placeholder="Adresse einfügen" aria-label="Adresse" autocomplete="off" ref=${(e) => e && !e.dataset.da && ((e.dataset.da = 1), e.focus())} /></div>
    <div class="neuwahl"><span class="leise">${!url ? 'Eine Adresse, die mit http beginnt'
      : da ? `Ist schon da: „${L.anzeigeTitel(da)}“`
        : `Kommt zu ${L.istVideo(url) ? 'Videos' : 'Lesen'}${kategorie ? `, Kategorie ${kategorie}` : ''}. Nur du siehst ihn.`}</span>
      <button class="kn s" disabled=${!url || laeuft}>${da ? 'Zeigen' : 'Speichern'}</button></div>
  </form>`;
}
