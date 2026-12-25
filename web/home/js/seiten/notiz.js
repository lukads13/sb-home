import { html, useEffect, useLayoutEffect, useRef, useState } from '../ansicht.js';
import * as logik from '../logik/notizen.js';
import * as notizen from '../notizen.js';
import { Blatt, EintragKopf, Leer, Symbol } from '../teile.js';
import { NeuesLabel } from './notizen.js';

/** Eine offene Notiz. Gespeichert wird beim Tippen von selbst. */
export function NotizSeite({ k, id }) {
  const n = k.daten.satz('notizen', id);
  const entwurf = n?.geloescht_am ? null : k.schreiber.holen(id);
  if (!entwurf) {
    return html`<${EintragKopf} modul="notizen" name="Notiz" schliessen=${k.schliessen} />
      ${n ? html`<${Geloescht} k=${k} n=${n} />` : html`<${Leer}>${k.geladen ? 'Diese Notiz gibt es nicht mehr.' : 'Einen Moment …'}</${Leer}>`}`;
  }
  return html`<${Offen} key=${id} k=${k} n=${n} e=${entwurf} />`;
}

function Offen({ k, n, e }) {
  const [labels, setLabels] = useState(false);
  const jetzt = Date.now();
  const v = n || e.vorlage;
  const lage = logik.ort(v, jetzt) === 'archiv' ? 'Archiviert' : v.merker_bis ? `Merker, ${logik.merkerText(v.merker_bis, jetzt)}` : v.nachschlagen ? 'Nachschlagen' : null;
  const zeile = [logik.teilText(v, k.ich, k.partner) || 'Nur du siehst sie', lage, ...logik.labelsVon(v, k.stand.labels).map((l) => l.name)].filter(Boolean).join(' · ');
  return html`
    <${EintragKopf} modul="notizen" name="Notiz" schliessen=${k.schliessen} nadel=${n && k.nadel('notizen', n.id)}>${n && !k.daten.offline && html`<${Menue} k=${k} n=${n} jetzt=${jetzt} labels=${() => setLabels(true)} />`}</${EintragKopf}>
    <p class="leise">${zeile}</p>
    ${(v.quelle_url || v.quelle_titel) && html`<p class="leise">Quelle: ${/^https?:/i.test(v.quelle_url) ? html`<a href=${v.quelle_url} target="_blank" rel="noopener noreferrer">${v.quelle_titel || v.quelle_url}</a>` : v.quelle_titel || v.quelle_url}</p>`}
    ${e.wartet && k.daten.offline && html`<p class="off" role="status">Noch nicht gespeichert. Das passiert, sobald der Heimserver wieder da ist.</p>`}
    ${e.wartet && e.gescheitert && !k.daten.offline && html`<p class="off" role="alert">Noch nicht gespeichert. ${e.gescheitert.fehler.message}</p>`}
    <${Editor} k=${k} e=${e} />
    ${labels && n && html`<${Blatt} titel="Labels" schliessen=${() => setLabels(false)}><${LabelWahl} k=${k} n=${n} /></${Blatt}>`}`;
}

function Menue({ k, n, jetzt, labels }) {
  const klappe = useRef(null);
  useEffect(() => {
    const zu = (v) => {
      if (klappe.current?.open && (v.key === 'Escape' || (v.type !== 'keydown' && !klappe.current.contains(v.target)))) {
        klappe.current.open = false;
        if (v.key) {
          v.stopPropagation();
          klappe.current.firstElementChild.focus();
        }
      }
    };
    // Ein Klick in den Editor kommt hier nur als verlorener Fokus an
    const weg = () => klappe.current && (klappe.current.open = false);
    addEventListener('pointerdown', zu);
    addEventListener('keydown', zu, true);
    addEventListener('blur', weg);
    return () => {
      removeEventListener('pointerdown', zu);
      removeEventListener('keydown', zu, true);
      removeEventListener('blur', weg);
    };
  }, []);
  const setzen = (felder, text) => k.tun(() => notizen.aendern(k.daten, n.id, felder, text));
  const weg = async (felder, text) => (await setzen(felder, text)) && k.schliessen();
  const eigene = logik.istEigene(n, k.ich);
  const archiviert = logik.ort(n, jetzt) === 'archiv';
  const zeilen = [
    ...(archiviert ? [['Hervorholen', () => setzen(logik.hervorholen(), 'Wieder in den Notizen')]] : [
      ['Oben in der Liste halten', () => setzen(logik.anheften(!n.angeheftet)), n.angeheftet],
      ['Nachschlagen', () => setzen(logik.nachschlagen(!n.nachschlagen), n.nachschlagen ? 'Liegt jetzt bei den Notizen' : 'Liegt jetzt unter Nachschlagen'), n.nachschlagen],
      [`Merker (${logik.MERKER_TAGE} Tage)`, () => setzen(logik.merker(!n.merker_bis, jetzt), n.merker_bis ? 'Bleibt jetzt stehen' : `Archiviert sich in ${logik.MERKER_TAGE} Tagen`), !!n.merker_bis],
      ['Archivieren', () => weg(logik.archivieren(jetzt), 'Archiviert')],
    ]),
    ['Labels', labels],
    ...(eigene ? [
      [`Mit ${k.partner} teilen`, () => setzen({ geteilt: !n.geteilt }, n.geteilt ? `${k.partner} sieht die Notiz nicht mehr` : `Mit ${k.partner} geteilt`), n.geteilt],
      ['In den Papierkorb', () => weg(logik.loeschen(jetzt), 'Im Papierkorb')],
    ] : []),
  ];
  return html`<details class="menue" ref=${klappe}><summary class="rund" aria-label="Was mit der Notiz geschehen soll"><${Symbol} n="mehr" /></summary>
    <div>${zeilen.map(([name, tun, an]) => html`<button key=${name} aria-pressed=${an === undefined ? null : String(!!an)} onClick=${() => { klappe.current.open = false; tun(); }}><span>${name}</span>${an && html`<b aria-hidden="true">✓</b>`}</button>`)}</div></details>`;
}

const LabelWahl = ({ k, n }) => {
  const um = (id) => notizen.aendern(k.daten, n.id, { labels: logik.umgeschaltet(k.daten.satz('notizen', n.id), id) });
  return html`${logik.sortiert(k.stand.labels).map((l) => html`<label class="schalter" key=${l.id}><input type="checkbox" checked=${logik.hatLabel(n, l.id)} onChange=${() => k.tun(() => um(l.id))} />${l.name}</label>`)}
    <${NeuesLabel} k=${k} fertig=${(l) => !logik.hatLabel(k.daten.satz('notizen', n.id), l.id) && um(l.id)} />`;
};

function Geloescht({ k, n }) {
  const [fragt, setFragt] = useState(false);
  const jetzt = Date.now();
  const weg = async () => (await k.tun(() => notizen.endgueltigLoeschen(k.daten, [n.id]))) && k.schliessen();
  return html`<h1>${logik.anzeigeTitel(n)}</h1><p class="leise">Im Papierkorb, ${logik.papierkorbText(n.geloescht_am, jetzt)}</p>
    <div class="gelesen">${logik.zeilen(n.text).map((z) => html`<p>${z}</p>`)}</div>
    ${logik.istEigene(n, k.ich) && (fragt
      ? html`<div class="knr"><p>Die Notiz lässt sich danach nicht mehr zurückholen.</p><button class="kn gefahr" onClick=${weg}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`
      : html`<div class="knr"><button class="kn s" onClick=${() => k.tun(() => notizen.aendern(k.daten, n.id, logik.wiederherstellen(), 'Wiederhergestellt'))}>Zurückholen</button><button class="kn" onClick=${() => setFragt(true)}>Endgültig löschen</button></div>`)}`;
}

/** Derselbe Editor wie in der App (web/notiz-editor), in einem Rahmen mit eigener Seite. */
function Editor({ k, e }) {
  const rahmen = useRef(null);
  const [bereit, setBereit] = useState(false);
  const geladen = useRef(false);
  const notiz = () => rahmen.current?.contentWindow?.notiz;

  useLayoutEffect(() => {
    e.offen = true;
    // Der Rahmen lädt erst nach diesem Aufruf und findet die Brücke dann vor
    rahmen.current.notizApp = {
      // Vor dem Laden ist der Editor leer. Das darf nie als Text der Notiz gelten.
      geaendert: (titel, text) => geladen.current && k.schreiber.getippt(e, titel, text),
      linkOeffnen: (url) => /^(https?|mailto|tel):/i.test(url) && open(url, '_blank', 'noopener,noreferrer'),
      bereit: () => setBereit(true),
      raus: () => rahmen.current?.closest('.blatt').querySelector('.re .rund:last-child')?.focus(),
    };
    e.aufLadung = () => geladen.current && notiz()?.laden(e.titel, e.text, false);
    e.aufUmzug = (id) => k.ersetzen('notizen', id);
    return () => {
      // Lange Notizen meldet der Editor verzögert, darum noch einmal nachfragen
      notiz()?.jetzt();
      k.schreiber.schliessen(e);
    };
  }, []);
  useEffect(() => {
    if (!bereit) return;
    geladen.current = true;
    notiz().laden(e.titel, e.text, e.neu && !e.text);
  }, [bereit]);
  useEffect(() => {
    if (!bereit) return;
    const stil = getComputedStyle(document.getElementById('app'));
    const f = (name) => stil.getPropertyValue(`--${name}`).trim();
    const dunkel = stil.colorScheme === 'dark';
    notiz().farben({ blatt: f('bg'), tinte: f('ink'), leise: f('mut'), linie: f('line'), nebel: f('flat'), auswahl: f('sel'), modul: f('notiztext') }, dunkel);
  }, [bereit, k.klassen]);
  return html`<iframe class=${`editor${bereit ? ' da' : ''}`} ref=${rahmen} title="Text der Notiz" src="editor/index.html"></iframe>`;
}
