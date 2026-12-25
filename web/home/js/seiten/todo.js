import { html, useState } from '../ansicht.js';
import * as aufgaben from '../aufgaben.js';
import * as logik from '../logik/todo.js';
import { AufgabenZeile, Geteilt, Kopf, Leer, Reiter, Stand } from '../teile.js';
import { NeueAufgabe } from './neu.js';

const SICHTEN = [['', 'Mein Tag'], ['listen', 'Listen'], ['geplant', 'Geplant']];

export const offenHeute = (stand, heute) => logik.meinTag(stand.todo_mein_tag, stand.todo_aufgaben, heute).filter((z) => !z.aufgabe.erledigt).length;

export function TodoLinks({ k, ort }) {
  const { stand, heute } = k;
  const n = offenHeute(stand, heute);
  const Sicht = { '': MeinTag, listen: AlleListen, liste: EineListe, geplant: Geplant, wichtig: Wichtig }[ort.sicht] || MeinTag;
  return html`
    <${Kopf} titel="To-do"><${Stand} modul="todo" gross=${n ? `${n} offen` : 'Nichts offen'} klein="für heute" oeffnen=${() => k.gehe('todo')} /></${Kopf}>
    <${Reiter} modul="todo" aktiv=${['liste', 'wichtig'].includes(ort.sicht) ? 'listen' : ort.sicht} sichten=${SICHTEN} waehlen=${(s) => k.gehe(s ? `todo.${s}` : 'todo')} />
    <${Sicht} key=${ort.ganz} k=${k} id=${ort.teil} />`;
}

const Zeilen = ({ k, liste, unter }) => liste.map((a) => html`<${AufgabenZeile} key=${a.id} ...${k.zeile(a)} ziehbar unter=${unter(a)} />`);

function MeinTag({ k }) {
  const { stand, heute } = k;
  const tag = logik.meinTag(stand.todo_mein_tag, stand.todo_aufgaben, heute);
  const vor = logik.vorschlaege(stand.todo_mein_tag, stand.todo_aufgaben, heute, k.profil);
  const vormerken = (id) => k.tun(() => aufgaben.zuMeinTag(k.daten, id, new Date(), heute));
  return html`
    <${NeueAufgabe} k=${k} wann="heute" />
    ${tag.length ? html`<${Zeilen} k=${k} liste=${tag.map((z) => z.aufgabe)} unter=${(a) => k.liste(a)?.name} />` : html`<${Leer}>Noch nichts für heute vorgenommen.</${Leer}>`}
    ${vor.length > 0 && html`<h2>Passt heute noch dazu?</h2>
      ${vor.map((v) => html`<${AufgabenZeile} key=${v.aufgabe.id} ...${k.zeile(v.aufgabe)} ziehbar unter=${[v.grund, k.liste(v.aufgabe)?.name].filter(Boolean).join(' · ')}
        rechts=${html`<button class="kn" aria-label=${`${v.aufgabe.titel} für heute vornehmen`} onClick=${() => vormerken(v.aufgabe.id)}>Heute</button>`} />`)}`}
    <p class="leer">Mein Tag beginnt um Mitternacht neu. Was offen bleibt, wird morgen wieder vorgeschlagen.</p>`;
}

const termin = (k) => (a) => [a.faellig && logik.faelligText(a.faellig, k.heute), a.zustaendig].filter(Boolean).join(' · ');

function AlleListen({ k }) {
  const { stand } = k;
  const u = logik.uebersicht(stand.todo_listen);
  const stern = logik.wichtig(stand.todo_aufgaben, stand.todo_listen).length;
  return html`
    <${NeueAufgabe} k=${k} />
    ${stern > 0 && html`<button class="kn" onClick=${() => k.gehe('todo.wichtig')}>★ Wichtig (${stern})</button>`}
    ${[...u.meine, ...u.geteilt].map((l) => {
      const offen = logik.offen(stand.todo_aufgaben, l.id);
      return html`<section key=${l.id}>
        <h2><button class="verweis" onClick=${() => k.gehe(`todo.liste.${l.id}`)}>${l.name}${l.geteilt && html`<${Geteilt} />`}</button><small>${offen.length || 'nichts'} offen</small></h2>
        <${Zeilen} k=${k} liste=${offen} unter=${termin(k)} />
      </section>`;
    })}
    <${NeueListe} k=${k} />`;
}

function NeueListe({ k }) {
  const [auf, setAuf] = useState(false);
  const [geteilt, setGeteilt] = useState(false);
  async function anlegen(v) {
    v.preventDefault();
    const name = v.target.elements.name.value.trim();
    if (!name) return;
    let neu;
    if (await k.tun(async () => { neu = await aufgaben.listeAnlegen(k.daten, name, geteilt); })) k.gehe(`todo.liste.${neu.id}`);
  }
  if (!auf) return html`<div class="knr"><button class="kn" onClick=${() => setAuf(true)}>Neue Liste</button></div>`;
  return html`<form class="kasten" onSubmit=${anlegen}>
    <div class="feld"><input name="name" placeholder="Name der Liste" aria-label="Name der Liste" maxlength="200" autocomplete="off" required ref=${(e) => e && !e.dataset.da && ((e.dataset.da = 1), e.focus())} /></div>
    <label class="schalter"><input type="checkbox" checked=${geteilt} onChange=${(v) => setGeteilt(v.target.checked)} />Mit ${k.partner} teilen</label>
    <div class="knr"><button class="kn s">Anlegen</button><button type="button" class="kn" onClick=${() => setAuf(false)}>Abbrechen</button></div>
  </form>`;
}

const SORTIERUNG = (profil, id) => `sbhome_sortierung_${profil}_${id}`;

function EineListe({ k, id }) {
  const { stand, heute } = k;
  const l = k.daten.satz('todo_listen', id);
  const [art, setArt] = useState(() => localStorage.getItem(SORTIERUNG(k.profil, id)) || 'Faelligkeit');
  if (!l) return html`<${Leer}>${k.geladen ? 'Diese Liste gibt es nicht mehr.' : 'Einen Moment …'}</${Leer}>`;
  const offen = logik.sortiert(stand.todo_aufgaben, id, art, stand.todo_mein_tag, heute);
  const fertig = logik.erledigt(stand.todo_aufgaben, id);
  const sortieren = (neu) => {
    localStorage.setItem(SORTIERUNG(k.profil, id), neu);
    setArt(neu);
  };
  return html`
    <h2>${l.name}${l.geteilt && html`<${Geteilt} />`}<small>${l.geteilt ? `Geteilt mit ${k.partner}` : 'Nur für dich'} · ${offen.length} offen</small></h2>
    <${NeueAufgabe} k=${k} liste=${id} />
    <${Zeilen} k=${k} liste=${offen} unter=${termin(k)} />
    ${!offen.length && html`<${Leer}>Alles erledigt. Oben kommt etwas dazu.</${Leer}>`}
    ${fertig.length > 0 && html`<details class="klappe"><summary>Erledigt (${fertig.length})</summary><${Zeilen} k=${k} liste=${fertig} unter=${() => ''} /></details>`}
    <details class="klappe"><summary>Liste einrichten</summary>
      <label class="zeilenfeld"><span>Sortieren</span><select onChange=${(v) => sortieren(v.target.value)}>${Object.entries(logik.SORTIERUNGEN).map(([w, t]) => html`<option value=${w} selected=${w === art}>${t}</option>`)}</select></label>
      <${ListeVerwalten} key=${id} k=${k} l=${l} />
    </details>`;
}

function ListeVerwalten({ k, l }) {
  const [fragt, setFragt] = useState(false);
  const umbenennen = (v) => {
    const name = v.target.value.trim();
    if (name) k.tun(() => aufgaben.listeAendern(k.daten, l.id, { name }).then(() => null));
    else v.target.value = l.name;
  };
  const loeschen = async () => {
    if (await k.tun(() => aufgaben.listeLoeschen(k.daten, l.id))) k.gehe('todo.listen');
  };
  return html`
    <label class="zeilenfeld"><span>Name</span><input value=${l.name} maxlength="200" onChange=${umbenennen} /></label>
    ${(!l.besitzer || l.besitzer === k.ich) && html`<label class="schalter"><input type="checkbox" checked=${!!l.geteilt}
      onChange=${(v) => k.tun(() => aufgaben.listeAendern(k.daten, l.id, { geteilt: v.target.checked }).then(() => null))} />Mit ${k.partner} teilen</label>`}
    ${fragt
      ? html`<div class="knr"><p>${l.geteilt ? `Die Liste und ihre Aufgaben verschwinden auch bei ${k.partner}.` : 'Die Liste und ihre Aufgaben verschwinden.'}</p>
          <button class="kn gefahr" onClick=${loeschen}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`
      : html`<div class="knr"><button class="kn" onClick=${() => setFragt(true)}>Liste löschen</button></div>`}`;
}

function Geplant({ k }) {
  const gruppen = logik.geplant(k.stand.todo_aufgaben, k.heute);
  const unter = (a) => [logik.faelligText(a.faellig, k.heute), k.liste(a)?.name].filter(Boolean).join(' · ');
  return html`
    <${NeueAufgabe} k=${k} wann="morgen" />
    ${gruppen.map((g) => html`<section key=${g.titel}><h2>${g.titel}<small>${g.aufgaben.length}</small></h2><${Zeilen} k=${k} liste=${g.aufgaben} unter=${unter} /></section>`)}
    ${!gruppen.length && html`<${Leer}>Keine Aufgaben mit Datum.</${Leer}>`}`;
}

function Wichtig({ k }) {
  const l = logik.wichtig(k.stand.todo_aufgaben, k.stand.todo_listen);
  return html`<h2>Wichtig<small>aus allen Listen</small></h2>
    <${Zeilen} k=${k} liste=${l} unter=${(a) => [k.liste(a)?.name, termin(k)(a)].filter(Boolean).join(' · ')} />
    ${!l.length && html`<${Leer}>Keine wichtigen Aufgaben. Setz in einer Aufgabe den Stern.</${Leer}>`}`;
}

/** Rechts stehen die Listen, als Weg dorthin und als Ziel beim Ziehen. */
export function TodoRechts({ k, ort }) {
  const [ueber, setUeber] = useState(null);
  const u = logik.uebersicht(k.stand.todo_listen);
  const ziel = (l) => html`<button key=${l.id} class=${`ziel${ueber === l.id ? ' drauf' : ''}`} aria-current=${ort.teil === l.id ? 'true' : null} onClick=${() => k.gehe(`todo.liste.${l.id}`)}
    onDragOver=${(v) => { if (v.dataTransfer.types.includes('text/x-aufgabe')) { v.preventDefault(); setUeber(l.id); } }}
    onDragLeave=${() => setUeber(null)}
    onDrop=${(v) => { v.preventDefault(); setUeber(null); const id = v.dataTransfer.getData('text/x-aufgabe'); if (id) k.tun(() => aufgaben.verschieben(k.daten, id, l.id)); }}>
    <b>${l.name}${l.geteilt && html`<${Geteilt} />`}</b><span class="leise">${logik.anzahlOffen(k.stand.todo_aufgaben, l.id)} offen</span></button>`;
  return html`<${Kopf} titel="Listen" unter="Zieh eine Aufgabe auf eine Liste, um sie zu verschieben" />
    ${u.meine.length > 0 && html`<h2>Nur für dich</h2>${u.meine.map(ziel)}`}
    ${u.geteilt.length > 0 && html`<h2>Geteilt mit ${k.partner}</h2>${u.geteilt.map(ziel)}`}
    ${!k.stand.todo_listen.length && html`<${Leer}>Noch keine Liste. Unter „Listen“ legst du die erste an.</${Leer}>`}`;
}
