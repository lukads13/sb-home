import { html, useState } from '../ansicht.js';
import * as logik from '../logik/notizen.js';
import * as notizen from '../notizen.js';
import { Geteilt, Kopf, Leer, Reiter, Stand, Symbol, farbe } from '../teile.js';
import { Eingabe } from '../textfeld.js';

const SICHTEN = [['', 'Notizen'], ['nachschlagen', 'Nachschlagen'], ['geteilt', 'Geteilt']];
const anzahl = (n) => (n === 1 ? '1 Notiz' : `${n} Notizen`);

export function NotizenLinks({ k, ort }) {
  const jetzt = Date.now();
  const letzte = logik.zuletzt(k.stand.notizen, jetzt);
  const Sicht = { archiv: Archiv, papierkorb: Papierkorb, labels: Labels }[ort.sicht];
  return html`
    <${Kopf} titel="Notizen">${letzte && html`<${Stand} modul="notizen" gross=${logik.anzeigeTitel(letzte)} klein="zuletzt notiert" oeffnen=${() => k.oeffnen('notizen', letzte.id)} />`}</${Kopf}>
    <${Reiter} modul="notizen" aktiv=${ort.sicht} sichten=${SICHTEN} waehlen=${(s) => k.gehe(s ? `notizen.${s}` : 'notizen')} />
    ${Sicht ? html`<${Sicht} k=${k} jetzt=${jetzt} />` : html`<${Uebersicht} k=${k} jetzt=${jetzt} sicht=${ort.sicht} />`}`;
}

function NotizZeile({ k, n, jetzt, unter, rechts }) {
  const an = k.offen?.id === n.id;
  const merkmale = logik.merkmale(n, k.stand.labels, jetzt, unter);
  const vorschau = logik.vorschau(n, 110);
  return html`<div class=${`z${an ? ' an' : ''}`} style=${farbe('notizen')}>
    <span class="bo"><${Symbol} n="notizen" /></span>
    <button class="t" aria-current=${an ? 'true' : null} onClick=${() => k.oeffnen('notizen', n.id)}>
      <b>${logik.anzeigeTitel(n)}${n.geteilt && html`<${Geteilt} />`}</b>
      ${vorschau && html`<small>${vorschau}</small>`}
      ${merkmale && html`<small class="merk">${merkmale}</small>`}
    </button>
    ${rechts || html`<span class="leise">${logik.datumText(n.geaendert_am, jetzt)}</span>`}
  </div>`;
}

const LEER = {
  '': () => 'Noch keine Notiz. Mit „Neu“ legst du eine an.',
  nachschlagen: () => 'Was du länger aufheben willst, zum Beispiel Maße oder Haushaltstipps. Es bleibt hier stehen, bis du es wegräumst.',
  geteilt: (k) => `Noch nichts geteilt. Was du hier neu anlegst, sieht ${k.partner} gleich mit.`,
};

function Uebersicht({ k, jetzt, sicht }) {
  const { stand } = k;
  const [wahl, setWahl] = useState(null);
  const alle = sicht === 'geteilt' ? logik.geteilt(stand.notizen, jetzt) : logik.uebersicht(stand.notizen, sicht === 'nachschlagen', jetzt);
  const labels = logik.benutzt(stand.labels, alle);
  // Ist das gewählte Label hier nicht (mehr) in Gebrauch, zählt es nicht
  const filter = labels.some((l) => l.id === wahl) ? wahl : null;
  const liste = filter ? alle.filter((n) => logik.hatLabel(n, filter)) : alle;
  const unten = [['archiv', 'Archiv', logik.archiv(stand.notizen, jetzt).length], ['papierkorb', 'Papierkorb', logik.papierkorb(stand.notizen, k.ich, jetzt).length], ['labels', 'Labels', stand.labels.length]];
  return html`
    ${labels.length > 0 && html`<div class="knr" role="group" aria-label="Nur ein Label zeigen" style=${farbe('notizen')}>
      ${labels.map((l) => html`<button class="kn" key=${l.id} aria-pressed=${String(l.id === filter)} onClick=${() => setWahl(l.id === filter ? null : l.id)}>${l.name}</button>`)}</div>`}
    ${liste.map((n) => html`<${NotizZeile} key=${n.id} k=${k} n=${n} jetzt=${jetzt} unter=${logik.teilText(n, k.ich, k.partner)} />`)}
    ${!liste.length && html`<${Leer}>${k.geladen ? (LEER[sicht] || LEER[''])(k) : 'Einen Moment …'}</${Leer}>`}
    ${!k.daten.offline && html`<div class="knr"><button class="kn" onClick=${() => k.neueNotiz({ nachschlagen: sicht === 'nachschlagen', geteilt: sicht === 'geteilt', labels: filter ? [filter] : [] })}>Neue Notiz</button></div>`}
    <h2>Weggeräumt</h2>
    <div class="knr">${unten.map(([id, name, n]) => html`<button class="kn" key=${id} onClick=${() => k.gehe(`notizen.${id}`)}>${name}${n > 0 && ` (${n})`}</button>`)}</div>`;
}

function Archiv({ k, jetzt }) {
  const liste = logik.archiv(k.stand.notizen, jetzt);
  return html`<h2>Archiv<small>${anzahl(liste.length)}</small></h2>
    ${liste.map((n) => html`<${NotizZeile} key=${n.id} k=${k} n=${n} jetzt=${jetzt} unter=${logik.teilText(n, k.ich, k.partner)}
      rechts=${html`<button class="kn" aria-label=${`${logik.anzeigeTitel(n)} hervorholen`} onClick=${() => k.tun(() => notizen.aendern(k.daten, n.id, logik.hervorholen(), 'Wieder in den Notizen'))}>Hervorholen</button>`} />`)}
    ${!liste.length && html`<${Leer}>Leer. Was du archivierst, liegt hier. Gelöscht wird im Archiv nichts.</${Leer}>`}`;
}

function Papierkorb({ k, jetzt }) {
  const [fragt, setFragt] = useState(false);
  const liste = logik.papierkorb(k.stand.notizen, k.ich, jetzt);
  const leeren = () => {
    setFragt(false);
    k.tun(() => notizen.endgueltigLoeschen(k.daten, liste.map((n) => n.id)));
  };
  return html`<h2>Papierkorb<small>${anzahl(liste.length)}</small></h2>
    ${liste.map((n) => html`<${NotizZeile} key=${n.id} k=${k} n=${n} jetzt=${jetzt} unter=${logik.papierkorbText(n.geloescht_am, jetzt)}
      rechts=${html`<button class="kn" aria-label=${`${logik.anzeigeTitel(n)} wiederherstellen`} onClick=${() => k.tun(() => notizen.aendern(k.daten, n.id, logik.wiederherstellen(), 'Wiederhergestellt'))}>Zurückholen</button>`} />`)}
    ${!liste.length && html`<${Leer}>Leer. Gelöschte Notizen bleiben hier ${logik.PAPIERKORB_TAGE} Tage.</${Leer}>`}
    ${liste.length > 0 && (fragt
      ? html`<div class="knr"><p>${anzahl(liste.length)} ${liste.length === 1 ? 'lässt' : 'lassen'} sich danach nicht mehr zurückholen.</p><button class="kn gefahr" onClick=${leeren}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`
      : html`<div class="knr"><button class="kn" onClick=${() => setFragt(true)}>Papierkorb leeren</button></div>`)}`;
}

function Labels({ k }) {
  const { stand } = k;
  return html`<h2>Labels</h2>
    ${logik.sortiert(stand.labels).map((l) => html`<${LabelZeile} key=${l.id} k=${k} l=${l} n=${stand.notizen.filter((x) => logik.hatLabel(x, l.id) && !x.geloescht_am).length} />`)}
    ${!stand.labels.length && html`<${Leer}>Noch keine Labels. Damit fasst du Notizen zu einem Thema zusammen, auch wenn sie an verschiedenen Orten liegen.</${Leer}>`}
    <${NeuesLabel} k=${k} />`;
}

function LabelZeile({ k, l, n }) {
  const [fragt, setFragt] = useState(false);
  if (!logik.istEigene(l, k.ich)) return html`<div class="kasten"><p><b>${l.name}</b></p><p class="leise">${anzahl(n)} · von ${k.partner}</p></div>`;
  const still = (felder) => k.tun(() => notizen.labelAendern(k.daten, l.id, felder).then(() => null));
  return html`<details class="klappe kasten"><summary><b>${l.name}</b>${l.geteilt && html`<${Geteilt} />`}<span class="leise">${anzahl(n)}</span></summary>
    <label class="zeilenfeld"><span>Name</span><${Eingabe} wert=${l.name} maxlength="100" uebernehmen=${(name) => name.trim() && still({ name: name.trim() })} /></label>
    <label class="schalter"><input type="checkbox" checked=${!!l.geteilt} onChange=${(v) => still({ geteilt: v.target.checked })} /><span>Mit ${k.partner} teilen<br /><small class="leise">Nur das Label. Notizen teilst du einzeln.</small></span></label>
    ${fragt
      ? html`<div class="knr"><p>Nur das Label verschwindet, die Notizen bleiben.</p><button class="kn gefahr" onClick=${() => k.tun(() => notizen.labelLoeschen(k.daten, l.id))}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`
      : html`<div class="knr"><button class="kn" onClick=${() => setFragt(true)}>Label löschen</button></div>`}
  </details>`;
}

/** Ein Feld für ein neues Label. `fertig` bekommt das Label. */
export function NeuesLabel({ k, fertig }) {
  const [name, setName] = useState('');
  async function anlegen(v) {
    v.preventDefault();
    if (!name.trim()) return;
    if (await k.tun(async () => { const l = await notizen.labelAnlegen(k.daten, name, false); await fertig?.(l); })) setName('');
  }
  return html`<form onSubmit=${anlegen}><div class="feld"><${Symbol} n="plus" /><input value=${name} onInput=${(v) => setName(v.target.value)} maxlength="100" placeholder="Neues Label, dann Enter" aria-label="Neues Label" autocomplete="off" /></div></form>`;
}

export const NotizenRechts = () => html`<${Leer}>Wähl links eine Notiz. Rechts schreibst du gleich weiter, mit der ganzen Tastatur.</${Leer}>`;
