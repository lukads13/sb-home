import { html } from '../ansicht.js';
import { TAGE_KURZ, TAGE_LANG, datumLang, plusTage, tagImMonat, wochentag } from '../logik/datum.js';
import { heuteAufgaben, tage } from '../logik/todo.js';
import { faellig } from '../logik/bibliothek.js';
import { EintragZeile } from './bibliothek.js';
import { AufgabenZeile, Kopf } from '../teile.js';

const NAECHSTE_TAGE = 5;

export function HeuteLinks({ k }) {
  const { stand, geladen, heute, profil, zeile } = k;
  const wieder = faellig(stand.lese_eintraege, heute);
  const a = heuteAufgaben(stand, heute, profil);
  return html`
    <${Kopf} titel=${TAGE_LANG[wochentag(heute) - 1]} unter=${datumLang(heute)} />
    ${a && html`
      <h2>${a.titel}${a.stand && html`<small>${a.stand}</small>`}</h2>
      ${a.hinweis && html`<p class="leise">${a.hinweis}</p>`}
      ${a.zeilen.map((z) => html`<${AufgabenZeile} key=${z.aufgabe.id} ...${zeile(z.aufgabe)} unter=${z.unter} />`)}`}
    ${wieder.length > 0 && html`<h2>Wieder ansehen<small>aus der Bibliothek</small></h2>${wieder.map((e) => html`<${EintragZeile} key=${e.id} k=${k} e=${e} />`)}`}
    ${!a && !wieder.length && html`<p class="leer">${geladen ? 'Für heute ist nichts offen. Genieß den Tag.' : 'Das Heft wird aufgeschlagen …'}</p>`}`;
}

export function HeuteRechts({ k: { stand, heute, zeile } }) {
  const name = new Map(stand.todo_listen.map((l) => [l.id, l.name]));
  return html`
    <${Kopf} titel="Die nächsten Tage" />
    ${tage(stand.todo_aufgaben, plusTage(heute, 1), NAECHSTE_TAGE).map(({ tag, aufgaben }, i) => html`
      <div class="tagb" key=${tag}>
        <div class="d">${i ? TAGE_KURZ[wochentag(tag) - 1] : 'morgen'}<b>${tagImMonat(tag)}</b></div>
        ${aufgaben.length
          ? html`<div>${aufgaben.map((a) => html`<${AufgabenZeile} key=${a.id} ...${zeile(a)} unter=${name.get(a.liste)} />`)}</div>`
          : html`<p>Noch frei</p>`}
      </div>`)}`;
}
