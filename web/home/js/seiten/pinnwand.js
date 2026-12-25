import { html, useEffect, useState } from '../ansicht.js';
import * as S from '../logik/suche.js';
import * as pinnwand from '../pinnwand.js';
import { Blatt, EintragKopf, Geteilt, Haken, Kopf, Leer, Symbol, farbe } from '../teile.js';
import { Textfeld } from '../textfeld.js';

const NAMEN = { todo: 'To-do', kalender: 'Kalender', notizen: 'Notizen', bib: 'Bibliothek' };
const AUF_DER_KARTE = 5;
const AM_ANFANG = 5;

/** Woraus Suche und Pinnwand schöpfen. Termine kommen aus gut zwei Jahren rund um heute. */
function useQuelle(k, mitTerminen = true) {
  const { kalender, daten } = k;
  const wahl = kalender.sichtbare().map((x) => x.id).join();
  useEffect(() => {
    if (mitTerminen) kalender.jahrBrauchen();
  }, [wahl, daten.offline, mitTerminen]);
  return { stand: k.stand, termine: kalender.jahrTermine(), heute: k.heute, jetzt: Date.now() };
}

function Zettel({ k, modul, klasse = '', oeffnen, abnehmen, name, children }) {
  return html`<div class="pw"><div class=${`pin ${klasse}`} style=${modul ? farbe(modul) : null}>
    ${oeffnen ? html`<button class="pint" onClick=${oeffnen}>${children}</button>` : children}
    ${abnehmen && !k.daten.offline && html`<button class="rund ab" aria-label=${`${name} von der Pinnwand nehmen`} title="Von der Pinnwand nehmen" onClick=${abnehmen}><${Symbol} n="zu" /></button>`}
  </div></div>`;
}

function Irgendwann({ k }) {
  const alle = S.irgendwann(k.stand, k.heute);
  // Eben Abgehaktes bleibt stehen, bis man die Seite verlässt oder es zurücknimmt
  const [eben, setEben] = useState([]);
  const zeilen = [...alle.slice(0, AUF_DER_KARTE), ...k.stand.todo_aufgaben.filter((a) => a.erledigt && eben.includes(a.id))];
  const umschalten = (id) => {
    setEben([...eben, id]);
    k.umschalten(id);
  };
  if (!zeilen.length) return null;
  const mehr = alle.length - Math.min(alle.length, AUF_DER_KARTE);
  return html`<${Zettel} k=${k} modul="todo"><h2>Irgendwann</h2>
    ${zeilen.map((a) => html`<div class="z" key=${a.id}><${Haken} aufgabe=${a} klebt=${k.klebt === a.id} umschalten=${umschalten} />
      <button class="t" onClick=${() => k.oeffnen('todo', a.id)}><b class=${a.erledigt ? 'weg' : ''}>${a.titel}</b></button></div>`)}
    ${mehr > 0 && html`<button class="verweis" onClick=${() => k.gehe('todo.listen')}>und ${mehr} weitere</button>`}
  <//>`;
}

function SammelZettel({ k, s, quelle }) {
  const gruppen = S.suchen(quelle, s.frage, { ohne: s.aus || [] });
  // Reihum aus jedem Modul das Beste
  const beste = gruppen.flatMap((g) => g.treffer.map((t, i) => ({ i, modul: g.modul, t }))).sort((a, b) => a.i - b.i).slice(0, 3);
  const eigen = !s.besitzer || s.besitzer === k.ich;
  return html`<${Zettel} k=${k} klasse="sammel" name=${s.name} oeffnen=${() => k.oeffnen('sammlung', s.id)} abnehmen=${eigen && (() => k.tun(() => pinnwand.sammlungAbnehmen(k.daten, s.id)))}>
    <span class="punkte">${gruppen.map((g) => html`<i class="pu" style=${farbe(g.modul)}></i>`)}</span>
    <b>${s.name}${s.geteilt && html`<${Geteilt} />`}</b><small>${S.sammelText(S.anzahl(gruppen))}</small>
    ${beste.map(({ modul, t }) => html`<span class="beste"><${Symbol} n=${modul} />${t.titel}</span>`)}
  <//>`;
}

export function PinnwandLinks({ k }) {
  const { stand } = k;
  const quelle = useQuelle(k);
  const alle = S.zettel(quelle);
  const tage = alle.filter((z) => z.tage !== undefined).sort((a, b) => a.tage - b.tage);
  const uebrige = alle.filter((z) => z.tage === undefined);
  const sammlungen = S.sammlungen(stand);
  const griff = (z) => ({ modul: z.modul, name: z.titel, oeffnen: () => k.oeffnen(z.modul, z.id), abnehmen: () => k.tun(() => pinnwand.setzen(k.daten, z.modul, z.eintrag, false)) });
  return html`<${Kopf} titel="Pinnwand" unter="Was länger gilt als heute" />
    <div class="pins">
      ${tage.map((z) => html`<${Zettel} key=${z.eintrag} k=${k} ...${griff(z)}><strong>${z.tage || '!'}</strong>${S.tageText(z.tage)}<b>${z.titel}</b><//>`)}
      <${Irgendwann} k=${k} />
      ${sammlungen.map((s) => html`<${SammelZettel} key=${s.id} k=${k} s=${s} quelle=${quelle} />`)}
      ${uebrige.map((z) => html`<${Zettel} key=${`${z.modul}/${z.eintrag}`} k=${k} ...${griff(z)}><b>${z.titel}${z.geteilt && html`<${Geteilt} />`}</b>${z.text && html`<p>${z.text}</p>`}<//>`)}
    </div>
    ${k.geladen && alle.length + sammlungen.length < 3 && html`<${Leer}>Häng auf, was du nicht vergessen willst: Oben an jedem Eintrag ist eine Nadel. Ein Termin zählt hier die Tage. Suchst du etwas, kannst du auch die Suche aufhängen.<//>`}`;
}

/** Ein Modul mit seinen Treffern, zuerst fünf. Mit `herausnehmen` steht neben jedem ein Kreuz. */
function Gruppe({ g, oeffnen, herausnehmen }) {
  const [alle, setAlle] = useState(false);
  return html`<h3>${NAMEN[g.modul]}</h3>
    ${(alle ? g.treffer : g.treffer.slice(0, AM_ANFANG)).map((t) => html`<div class="z" key=${t.id} style=${farbe(g.modul)}>
      <span class="bo"><${Symbol} n=${g.modul} /></span>
      <button class="t" onClick=${() => oeffnen(g.modul, t.id)}><b>${t.titel}${t.geteilt && html`<${Geteilt} />`}</b>${t.text && html`<small>${t.text}</small>`}</button>
      ${herausnehmen && html`<button class="rund" aria-label=${`${t.titel} aus der Sammlung nehmen`} title="Aus der Sammlung nehmen" onClick=${() => herausnehmen(g.modul, t)}><${Symbol} n="zu" /></button>`}
    </div>`)}
    ${!alle && g.treffer.length > AM_ANFANG && html`<button class="verweis" onClick=${() => setAlle(true)}>Alle ${g.treffer.length} zeigen</button>`}`;
}

export function SammlungSeite({ k, id }) {
  const s = k.daten.satz('sammlungen', id);
  const quelle = useQuelle(k);
  const kopf = html`<${EintragKopf} modul="wand" name="Sammlung" schliessen=${k.schliessen} />`;
  if (!s) return html`${kopf}<${Leer}>${k.geladen ? 'Diese Sammlung gibt es nicht mehr.' : 'Einen Moment …'}<//>`;
  const aus = s.aus || [];
  const gruppen = S.suchen(quelle, s.frage, { ohne: aus });
  const eigen = !s.besitzer || s.besitzer === k.ich;
  const aendern = (felder, text) => k.tun(() => pinnwand.aendern(k.daten, id, felder, text));
  const weg = async () => (await k.tun(() => pinnwand.sammlungAbnehmen(k.daten, id))) && k.schliessen();
  return html`${kopf}
    <${Textfeld} key=${`${id}/name`} id=${`${id}/name`} name="Name der Sammlung" klasse="titel" einzeilig pflicht wert=${s.name} offline=${k.daten.offline} speichern=${(name) => aendern({ name: name.trim().slice(0, 100) })} />
    <p class="leise">${eigen ? '' : `Von ${k.partner}. `}${gruppen.length ? `Alles mit „${s.frage}“. Neues kommt von selbst dazu.` : `Gerade passt nichts zu „${s.frage}“.`}</p>
    ${gruppen.map((g) => html`<${Gruppe} key=${g.modul} g=${g} oeffnen=${k.oeffnen} herausnehmen=${!k.daten.offline && ((modul, t) => aendern({ aus: [...aus, S.sammelSchluessel(modul, t.eintrag)] }, `„${t.titel}“ ist nicht mehr in der Sammlung`))} />`)}
    ${eigen && !k.daten.offline && html`<div class="kasten">
      <label class="schalter"><input type="checkbox" checked=${s.geteilt} onChange=${(v) => aendern({ geteilt: v.target.checked })} />Auch für ${k.partner}</label>
      <p class="leise">${k.partner} sieht darin nur, was ${k.partner} auch sonst sieht.</p></div>
      <div class="knr"><button class="kn" onClick=${weg}>Von der Pinnwand nehmen</button></div>`}`;
}

/** Die Suche hinter „Suchen“ und der Taste /: alle Module auf einmal. */
export function SuchBlatt({ k, schliessen }) {
  const [text, setText] = useState('');
  const [alles, setAlles] = useState(false);
  const quelle = useQuelle(k, k.kalender.verbunden);
  const frage = text.trim();
  const gruppen = S.suchen(quelle, frage, { alles });
  const da = S.vorhanden(k.stand.sammlungen, frage);
  const oeffnen = (modul, id) => {
    schliessen();
    k.oeffnen(modul, id);
  };
  const aufhaengen = () => k.tun(async () => {
    const s = await pinnwand.sammeln(k.daten, frage);
    oeffnen('sammlung', s.id);
  });
  const erster = (v) => {
    v.preventDefault();
    if (gruppen.length) oeffnen(gruppen[0].modul, gruppen[0].treffer[0].id);
  };
  return html`<${Blatt} titel="Suchen" schliessen=${schliessen}>
    <form onSubmit=${erster}><div class="feld"><${Symbol} n="lupe" /><input autofocus type="search" value=${text} onInput=${(v) => setText(v.target.value)} placeholder="In allen Modulen suchen" aria-label="In allen Modulen suchen" autocomplete="off" /></div></form>
    ${!frage && html`<${Leer}>Sucht in To-do, Kalender, Notizen und Bibliothek gleichzeitig.<//>`}
    ${frage && !gruppen.length && html`<${Leer}>Nichts gefunden. Versuch ein kürzeres Wort.<//>`}
    ${k.kalender.jahrHolt && frage && html`<p class="leise" role="status">Termine werden noch geladen …</p>`}
    ${frage && html`<div class="knr">
      ${frage.length > 1 && (da || (S.anzahl(gruppen) > 1 && !k.daten.offline)) && html`<button class="kn" onClick=${da ? () => oeffnen('sammlung', da.id) : aufhaengen}><${Symbol} n="wand" />${da ? `Sammlung „${da.name}“ öffnen` : 'Als Sammlung an die Pinnwand'}</button>`}
      <label class="schalter"><input type="checkbox" checked=${alles} onChange=${(v) => setAlles(v.target.checked)} />Auch Erledigtes und Archiv</label></div>`}
    ${gruppen.map((g) => html`<${Gruppe} key=${`${g.modul} ${frage}`} g=${g} oeffnen=${oeffnen} />`)}
  <//>`;
}
