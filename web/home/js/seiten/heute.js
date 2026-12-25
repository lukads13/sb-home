import { html } from '../ansicht.js';
import { TAGE_KURZ, TAGE_LANG, datumLang, plusTage, tagImMonat, wochentag } from '../logik/datum.js';
import { heuteAufgaben, tage } from '../logik/todo.js';
import { faellig } from '../logik/bibliothek.js';
import * as L from '../logik/kalender.js';
import { EintragZeile } from './bibliothek.js';
import { TerminZeile, useJetzt, useTermine } from './kalender.js';
import { AufgabenZeile, Kopf, Sonne, Stand } from '../teile.js';

const NAECHSTE_TAGE = 5;

/** Heute und die nächsten Tage kommen gemeinsam, damit beide Seiten dasselbe zeigen. */
const useHeute = (k) => useTermine(k, k.heute, plusTage(k.heute, NAECHSTE_TAGE));

function Tagesblatt({ k, termine, jetzt }) {
  const { ganztags, vorbei, kommt } = L.tagesblatt(termine, k.heute, jetzt);
  const zeile = (t, alt) => html`<${TerminZeile} key=${L.schluessel(t)} k=${k} t=${t} tag=${k.heute} vorbei=${alt} />`;
  return html`
    ${ganztags.map((t) => zeile(t))}
    ${vorbei.map((t) => zeile(t, true))}
    <div class="jetzt"><${Sonne} />jetzt ${L.uhrzeit(jetzt)}<i class="welle"></i></div>
    ${kommt.map((t) => zeile(t))}`;
}

export function HeuteLinks({ k }) {
  const { stand, geladen, heute, profil, zeile, kalender } = k;
  const jetzt = useJetzt();
  const termine = useHeute(k);
  const wieder = faellig(stand.lese_eintraege, heute);
  const a = heuteAufgaben(stand, heute, profil);
  const da = kalender.verbunden && kalender.da(heute, heute);
  const s = da && L.stand(termine, heute, jetzt);
  const getrennt = kalender.stand?.eingerichtet && !kalender.verbunden;
  return html`
    <${Kopf} titel=${TAGE_LANG[wochentag(heute) - 1]} unter=${datumLang(heute)}>
      ${s && html`<${Stand} modul="kalender" gross=${s.gross} klein=${s.klein} oeffnen=${() => (s.termin ? k.oeffnen('kalender', L.schluessel(s.termin)) : k.gehe('kalender'))} />`}
    <//>
    ${da && html`<${Tagesblatt} k=${k} termine=${termine} jetzt=${jetzt} />`}
    ${kalender.fehler && html`<p class="leise">${kalender.fehler}</p>`}
    ${getrennt && !k.daten.offline && html`<button class="verweis leise" onClick=${() => k.gehe('kalender')}>${kalender.stand.bekannt ? 'Google Kalender neu verbinden' : 'Google Kalender verbinden, dann stehen hier deine Termine'}</button>`}
    ${a && html`
      <h2>${a.titel}${a.stand && html`<small>${a.stand}</small>`}</h2>
      ${a.hinweis && html`<p class="leise">${a.hinweis}</p>`}
      ${a.zeilen.map((z) => html`<${AufgabenZeile} key=${z.aufgabe.id} ...${zeile(z.aufgabe)} unter=${z.unter} />`)}`}
    ${wieder.length > 0 && html`<h2>Wieder ansehen<small>aus der Bibliothek</small></h2>${wieder.map((e) => html`<${EintragZeile} key=${e.id} k=${k} e=${e} />`)}`}
    ${!a && !wieder.length && html`<p class="leer">${geladen ? 'Für heute ist nichts offen. Genieß den Tag.' : 'Das Heft wird aufgeschlagen …'}</p>`}`;
}

export function HeuteRechts({ k }) {
  const { stand, heute, zeile, kalender } = k;
  const termine = kalender.termine();
  const name = new Map(stand.todo_listen.map((l) => [l.id, l.name]));
  return html`
    <${Kopf} titel="Die nächsten Tage">${kalender.verbunden && html`<button class="kn" onClick=${() => k.gehe('kalender')}>Ganze Woche</button>`}<//>
    ${tage(stand.todo_aufgaben, plusTage(heute, 1), NAECHSTE_TAGE).map(({ tag, aufgaben }, i) => {
      const am = L.termineAm(termine, tag);
      return html`
      <div class="tagb" key=${tag}>
        <div class="d">${i ? TAGE_KURZ[wochentag(tag) - 1] : 'morgen'}<b>${tagImMonat(tag)}</b></div>
        ${aufgaben.length + am.length
          ? html`<div>${am.map((t) => html`<${TerminZeile} key=${L.schluessel(t)} k=${k} t=${t} tag=${tag} />`)}${aufgaben.map((a) => html`<${AufgabenZeile} key=${a.id} ...${zeile(a)} unter=${name.get(a.liste)} />`)}</div>`
          : html`<p>Noch frei</p>`}
      </div>`;
    })}`;
}
