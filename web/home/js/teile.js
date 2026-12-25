// Symbole, Sticker und die kleinen Bausteine, die jede Seite benutzt.
import { html, useLayoutEffect, useRef } from './ansicht.js';

const SYMBOLE = {
  heute: '<circle cx="12" cy="12" r="4.5"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6 19 19M19 5l-1.4 1.4M6.4 17.6 5 19"/>',
  wand: '<path d="M8.5 3.5h7l-1 6 3 3.5v1.5h-11V13l3-3.5z"/><path d="M12 14.5V21"/>',
  todo: '<rect x="4" y="4" width="16" height="16" rx="4"/><path d="M8.5 12.3l2.5 2.4 4.700-5"/>',
  notizen: '<path d="M6 4h12a2 2 0 0 1 2 2v8l-6 6H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM20 14h-4a2 2 0 0 0-2 2v4M8 9h8M8 13h4"/>',
  bib: '<path d="M12 6.500C10 5 7 4.500 4 5v13c3-.5 6 0 8 1.5M12 6.500C14 5 17 4.500 20 5v13c-3-.5-6 0-8 1.5M12 6.500v13"/>',
  kalender: '<rect x="4" y="5.500" width="16" height="15" rx="3"/><path d="M8 3v4M16 3v4M4 10.500h16"/>',
  raus: '<path d="M14 4h6v6M20 4l-9 9M18 14v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4"/>',
  lupe: '<circle cx="11" cy="11" r="6.500"/><path d="M16 16l4.500 4.500"/>',
  mehr: '<path d="M6 12h.01M12 12h.01M18 12h.01" stroke-width="3"/>',
  regler: '<path d="M4 8h9M19 8h1M4 16h1M11 16h9"/><circle cx="16" cy="8" r="2.600"/><circle cx="8" cy="16" r="2.600"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  weit: '<path d="M9 5l7 7-7 7"/>',
  zu: '<path d="M6 6l12 12M18 6L6 18"/>',
  zwei: '<circle cx="8.500" cy="8.500" r="3.5"/><path d="M2.500 19.500c.6-3.700 3-5.500 6-5.500s5.400 1.800 6 5.500M15 5.300a3.5 3.5 0 0 1 0 6.400M17.500 14.500c2.200.6 3.600 2.300 4 5"/>',
};

export const Symbol = ({ n, klasse = 'i', name }) =>
  html`<svg class=${klasse} viewBox="0 0 24 24" role=${name ? 'img' : null} aria-label=${name} aria-hidden=${name ? null : 'true'} dangerouslySetInnerHTML=${{ __html: SYMBOLE[n] }} />`;

/** Farbe eines Moduls für alles darunter (`--c`). */
export const farbe = (modul) => ({ '--c': `var(--${modul})` });

const STICKER = [
  { form: 'M24 5l5.6 11.7 12.9 1.7-9.4 9 2.300 12.800L24 34l-11.400 6.200 2.300-12.800-9.400-9 12.900-1.700z', farbe: 'todo', y: 23, dreh: -9 },
  { form: 'M24 41C10 32 6 25 6 18a9.500 9.500 0 0 1 18-4 9.500 9.500 0 0 1 18 4c0 7-4 14-18 23z', farbe: 'fotos', y: 21, dreh: 7 },
  { form: 'M9 7l9 5q6-2 12 0l9-5v18a15 14 0 0 1-30 0z', farbe: 'bib', y: 24, dreh: -5 },
  { form: 'M24 5c14 9 17 23 3 33l-1 5h-4l-1-5C7 28 10 14 24 5z', farbe: 'notizen', y: 24, dreh: 8 },
];

/** Welcher Sticker, hängt an der Id: Dieselbe Aufgabe bekommt immer denselben. */
export function Sticker({ id }) {
  const s = STICKER[[...id].reduce((n, z) => (n * 31 + z.charCodeAt(0)) % 9973, 7) % STICKER.length];
  return html`<svg class="st" viewBox="-2 -2 52 52" aria-hidden="true" style=${{ '--dr': `${s.dreh}deg` }}>
    <path d=${s.form} fill="#fff" stroke="#231a4540" stroke-width="9.5" stroke-linejoin="round" />
    <path d=${s.form} fill="#fff" stroke="#fff" stroke-width="7.5" stroke-linejoin="round" />
    <path d=${s.form} fill=${`var(--${s.farbe})`} />
    <g fill="none" stroke="#231a45" stroke-linecap="round">
      <path d=${`M19 ${s.y}v.01M29 ${s.y}v.01`} stroke-width="3.6" />
      <path d=${`M21 ${s.y + 4.5}q3 3 6 0`} stroke-width="2.6" />
    </g>
  </svg>`;
}

export const Haken = ({ aufgabe, klebt, umschalten }) =>
  html`<button class=${`ok${klebt ? ' da' : ''}`} aria-pressed=${String(!!aufgabe.erledigt)}
    aria-label=${`${aufgabe.titel} ${aufgabe.erledigt ? 'wieder öffnen' : 'abhaken'}`} onClick=${() => umschalten(aufgabe.id)}>
    ${aufgabe.erledigt ? html`<${Sticker} id=${aufgabe.id} />` : html`<i></i>`}
  </button>`;

/** Die Sonne auf „Heute“, sie steht bei der Uhrzeit. */
export const Sonne = () => html`<svg viewBox="0 0 48 48" aria-hidden="true">
  <path d="M24 3v5M24 40v5M3 24h5M40 24h5M9 9l3.5 3.5M35.5 35.5 39 39M39 9l-3.5 3.5M12.5 35.5 9 39" fill="none" stroke="var(--todo)" stroke-width="3.5" stroke-linecap="round" />
  <circle cx="24" cy="24" r="12" fill="var(--todo)" />
  <path d="M20 22v.01M28 22v.01M21 27q3 3 6 0" fill="none" stroke="#231a45" stroke-width="2.6" stroke-linecap="round" />
</svg>`;

export const Geteilt = () => html`<${Symbol} n="zwei" klasse="i gt" name="geteilt" />`;

/** Eine Aufgabe als Zeile: Häkchen, Titel, darunter klein, wozu sie gehört. */
export const AufgabenZeile = ({ aufgabe, unter, geteilt, an, klebt, oeffnen, umschalten, ziehbar, rechts }) =>
  html`<div class=${`z${an ? ' an' : ''}`} style=${farbe('todo')} draggable=${ziehbar ? 'true' : null}
    onDragStart=${ziehbar && ((v) => { v.dataTransfer.setData('text/x-aufgabe', aufgabe.id); v.dataTransfer.effectAllowed = 'move'; })}>
    <${Haken} aufgabe=${aufgabe} klebt=${klebt} umschalten=${umschalten} />
    <button class="t" aria-current=${an ? 'true' : null} onClick=${() => oeffnen(aufgabe.id)}>
      <b class=${aufgabe.erledigt ? 'weg' : ''}>${aufgabe.wichtig && html`<span role="img" aria-label="wichtig">★ </span>`}${aufgabe.titel}${geteilt && html`<${Geteilt} />`}</b>
      ${unter && html`<small>${unter}</small>`}
    </button>
    ${rechts}
  </div>`;

export const Leer = ({ children }) => html`<p class="leer">${children}</p>`;

/** Die Ansichten eines Moduls. `sichten` = [Adresse, Name]. */
export const Reiter = ({ modul, sichten, aktiv, waehlen }) =>
  html`<nav class="reiter" style=${farbe(modul)} aria-label="Ansichten">${sichten.map(([id, name]) => html`<button key=${id} aria-current=${id === aktiv ? 'page' : null} onClick=${() => waehlen(id)}>${name}</button>`)}</nav>`;

/** Der kurze Stand rechts im Kopf, zugleich ein Absprung. */
export const Stand = ({ modul, gross, klein, oeffnen }) =>
  html`<button class="stand" style=${farbe(modul)} onClick=${oeffnen}><b>${gross}</b><small>${klein}</small></button>`;

export const Kopf = ({ titel, unter, children }) =>
  html`<div class="kopf"><div><h1>${titel}</h1>${unter && html`<small>${unter}</small>`}</div>${children}</div>`;

/** Kopfzeile eines geöffneten Eintrags mit Modul und Schließen. */
export const EintragKopf = ({ modul, name, schliessen, nadel, children }) =>
  html`<div class="zu" style=${farbe(modul)}>
    <span><i class="pu"></i>${name}</span>
    ${children}
    ${nadel && html`<button class="rund nadel" aria-label="An die Pinnwand" title=${nadel.an ? 'Hängt an der Pinnwand' : 'An die Pinnwand'} aria-pressed=${String(nadel.an)} onClick=${nadel.umschalten}><${Symbol} n="wand" /></button>`}
    <button class="rund" aria-label="Eintrag schließen" onClick=${schliessen}><${Symbol} n="zu" /></button>
  </div>`;

/** Ein Blatt über der Seite, schließt mit Esc, × oder einem Klick daneben. */
export function Blatt({ titel, schliessen, children }) {
  const blatt = useRef(null);
  // Vor den Effekten der Felder darin, sonst nähme das Öffnen ihnen den Cursor wieder weg
  useLayoutEffect(() => {
    blatt.current.showModal();
  }, []);
  return html`<dialog class="blase" ref=${blatt} aria-label=${titel} onClose=${schliessen} onClick=${(v) => v.target === blatt.current && blatt.current.close()}>
    <div class="zu"><h2>${titel}</h2><button class="rund" aria-label="Schließen" onClick=${() => blatt.current.close()}><${Symbol} n="zu" /></button></div>
    ${children}
  </dialog>`;
}
