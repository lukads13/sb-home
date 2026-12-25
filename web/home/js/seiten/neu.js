import { html, useEffect, useRef, useState } from '../ansicht.js';
import * as aufgaben from '../aufgaben.js';
import { plusTage } from '../logik/datum.js';
import { verstehen } from '../logik/neu.js';
import { faelligText, uebersicht, vorgeschlageneListe } from '../logik/todo.js';
import { LinkFormular } from './bibliothek.js';
import { TerminFormular } from './kalender.js';
import { Blatt, Symbol, farbe } from '../teile.js';

export const WANN = { heute: 'Für heute', morgen: 'Morgen', woche: 'In einer Woche', offen: 'Ohne Tag' };

/** Auswahl aller Listen, eigene zuerst. */
export const ListenWahl = ({ stand, wert, waehlen, name = 'Liste' }) => {
  const u = uebersicht(stand.todo_listen);
  const gruppe = (titel, l) => l.length > 0 && html`<optgroup label=${titel}>${l.map((x) => html`<option value=${x.id} selected=${x.id === wert}>${x.name}</option>`)}</optgroup>`;
  return html`<select aria-label=${name} value=${wert} onChange=${(v) => waehlen(v.target.value)}>${gruppe('Meine Listen', u.meine)}${gruppe('Geteilt', u.geteilt)}</select>`;
};

/** Eine Zeile zum Eintragen. Liste und Tag sind vorgeschlagen und gleich dort änderbar. */
export function NeueAufgabe({ k, liste, wann = 'offen', fokus, fertig, alsLink, alsTermin }) {
  const [text, setText] = useState('');
  const [wahl, setWahl] = useState({});
  const [laeuft, setLaeuft] = useState(false);
  const feld = useRef(null);
  useEffect(() => {
    if (fokus) feld.current?.focus();
  }, []);
  // Eine andere Ansicht bringt ihre eigenen Vorschläge mit
  useEffect(() => setWahl({}), [liste, wann]);

  const ziel = vorgeschlageneListe(k.stand.todo_listen, wahl.liste || liste);
  if (!ziel) return html`<p class="leer">Leg zuerst unter „Listen“ eine Liste an.</p>`;
  const n = verstehen(text, k.heute);
  const w = wahl.wann || (n.tag ? 'text' : wann);
  const tag = { text: n.tag, morgen: plusTage(k.heute, 1), woche: plusTage(k.heute, 7) }[w] || '';
  const meinTag = w === 'heute' || (w === 'text' && n.tag === k.heute);

  async function eintragen(v) {
    v.preventDefault();
    if (!n.roh || laeuft) return;
    setLaeuft(true);
    // Hat jemand den erkannten Tag abgewählt, bleibt der Text, wie er getippt wurde
    const titel = w === 'text' ? n.titelMitZeit : n.roh;
    const ok = await k.tun(() => aufgaben.anlegen(k.daten, { titel, liste: ziel.id, faellig: meinTag ? '' : tag, meinTag }, new Date(), k.heute));
    setLaeuft(false);
    if (!ok) return;
    setText('');
    setWahl((x) => ({ liste: x.liste }));
    feld.current?.focus();
    fertig?.();
  }

  return html`<form class="neuform" style=${farbe('todo')} onSubmit=${eintragen}>
    <div class="feld"><${Symbol} n="plus" /><input ref=${feld} value=${text} onInput=${(v) => setText(v.target.value)} maxlength="500"
      placeholder="Aufgabe eintragen, dann Enter" aria-label="Neue Aufgabe" autocomplete="off" enterkeyhint="done" /></div>
    ${n.roh && html`<div class="neuwahl">
      <${ListenWahl} stand=${k.stand} wert=${ziel.id} waehlen=${(l) => setWahl({ ...wahl, liste: l })} />
      <select aria-label="Wann" value=${w} onChange=${(v) => setWahl({ ...wahl, wann: v.target.value })}>
        ${n.tag && html`<option value="text" selected=${w === 'text'}>${faelligText(n.tag, k.heute)}</option>`}
        ${Object.entries(WANN).map(([id, t]) => html`<option value=${id} selected=${w === id}>${t}</option>`)}
      </select>
      <span class="leise">${ziel.geteilt ? `${k.partner} sieht sie auch` : 'Nur du siehst sie'}</span>
      <button class="kn s" disabled=${laeuft}>Eintragen</button>
      ${n.url && alsLink && html`<button type="button" class="kn" onClick=${() => alsLink(n.url)}>Lieber in die Bibliothek</button>`}
      ${n.zeit && alsTermin && html`<button type="button" class="kn" onClick=${() => alsTermin(n.roh)}>Lieber als Termin</button>`}
    </div>`}
  </form>`;
}

/** „Neu“ von überall: eine Aufgabe, ein Termin oder ein Link gleich hier, eine Notiz im Editor. */
export function NeuBlatt({ k, art: vorgabe = 'todo', tag, stunde, schliessen }) {
  const termine = k.kalender.verbunden && k.kalender.schreibbare().length > 0;
  const [art, setArt] = useState(vorgabe === 'kalender' && !termine ? 'todo' : vorgabe);
  const [termin, setTermin] = useState('');
  const [link, setLink] = useState('');
  const notiz = (v) => {
    v.preventDefault();
    k.neueNotiz({ titel: v.target.elements.titel.value.trim() });
    schliessen();
  };
  return html`<${Blatt} titel="Was gibt es Neues?" schliessen=${schliessen}>
    <div class="knr" role="group" aria-label="Was es wird">${[['todo', 'Aufgabe'], ...(termine ? [['kalender', 'Termin']] : []), ['notizen', 'Notiz'], ['bib', 'Link']].map(([id, name]) => html`<button class="kn" key=${id} style=${farbe(id)} aria-pressed=${String(art === id)} onClick=${() => setArt(id)}><${Symbol} n=${id} />${name}</button>`)}</div>
    ${art === 'todo'
      ? html`<${NeueAufgabe} k=${k} wann="heute" fokus fertig=${schliessen} alsLink=${(url) => { setLink(url); setArt('bib'); }} alsTermin=${termine && ((text) => { setTermin(text); setArt('kalender'); })} />`
      : art === 'kalender' ? html`<${TerminFormular} k=${k} tag=${tag} stunde=${stunde} text=${termin} fertig=${schliessen} />`
      : art === 'bib' ? html`<${LinkFormular} k=${k} url=${link} fertig=${schliessen} />`
      : html`<form onSubmit=${notiz}><div class="feld"><${Symbol} n="notizen" /><input name="titel" maxlength="300" placeholder="Titel, dann Enter zum Schreiben" aria-label="Titel der Notiz" autocomplete="off" ref=${(e) => e && !e.dataset.da && ((e.dataset.da = 1), e.focus())} /></div>
          <div class="neuwahl"><span class="leise">Nur du siehst sie</span><button class="kn s">Schreiben</button></div></form>`}
  </${Blatt}>`;
}
