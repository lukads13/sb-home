import { html, useState } from '../ansicht.js';
import * as aufgaben from '../aufgaben.js';
import { PROFILE } from '../heimserver.js';
import { TAGE_KURZ, TAGE_LANG, datumKurz, lesen, plusTage, tagImMonat, tagVon } from '../logik/datum.js';
import * as erinnern from '../logik/erinnern.js';
import { erstelltText, faelligLang, schnellwahl } from '../logik/todo.js';
import * as wdh from '../logik/wiederholung.js';
import { EintragKopf, Haken, Leer } from '../teile.js';
import { Textfeld } from '../textfeld.js';
import { ListenWahl } from './neu.js';

/** Eine Aufgabe auf der rechten Seite. Jede Änderung ist gleich gespeichert. */
export function AufgabeSeite({ k, id }) {
  const a = k.daten.satz('todo_aufgaben', id);
  if (!a) {
    return html`<${EintragKopf} modul="todo" name="To-do" schliessen=${k.schliessen} />
      <${Leer}>${k.geladen ? 'Diese Aufgabe gibt es nicht mehr.' : 'Einen Moment …'}</${Leer}>`;
  }
  const { heute } = k;
  const liste = k.liste(a);
  const faellig = lesen(a.faellig);
  const heuteDrin = k.stand.todo_mein_tag.some((e) => e.aufgabe === id && e.tag === heute);
  const setzen = (felder, text) => k.tun(() => aufgaben.aendern(k.daten, id, felder, text));
  const still = (felder) => setzen(felder);
  const erstellt = new Date(a.erstellt_am || NaN);
  const faelligSetzen = (tag) => tag !== (faellig || '') && setzen({ faellig: tag }, tag ? `Fällig: ${faelligLang(tag, heute)}` : 'Ohne Datum');

  return html`
    <${EintragKopf} modul="todo" name="To-do" schliessen=${k.schliessen}>
      <button class="rund stern" aria-label="Wichtig" aria-pressed=${String(!!a.wichtig)} onClick=${() => still({ wichtig: !a.wichtig })}>${a.wichtig ? '★' : '☆'}</button>
    </${EintragKopf}>
    <div class="titelzeile"><${Haken} aufgabe=${a} klebt=${k.klebt === id} umschalten=${k.umschalten} />
      <${Textfeld} key=${`${id}/titel`} id=${`${id}/titel`} name="Titel" klasse=${`titel${a.erledigt ? ' weg' : ''}`} einzeilig pflicht wert=${a.titel} offline=${k.daten.offline} speichern=${(t) => still({ titel: t.trim().slice(0, 500) })} /></div>
    <div class="knr"><button class="kn" aria-pressed=${String(heuteDrin)} style=${{ '--c': 'var(--todo)' }}
      onClick=${() => k.tun(() => (heuteDrin ? aufgaben.ausMeinTag(k.daten, id, heute) : aufgaben.zuMeinTag(k.daten, id, new Date(), heute)))}>${heuteDrin ? 'In Mein Tag' : 'Zu Mein Tag'}</button></div>

    <dl class="an0">
      <dt>Liste</dt><dd><${ListenWahl} stand=${k.stand} wert=${a.liste} waehlen=${(l) => k.tun(() => aufgaben.verschieben(k.daten, id, l))} />
        <small class="leise">${liste?.geteilt ? `${k.partner} sieht sie auch` : 'Nur du siehst sie'}</small></dd>
      <dt>Fällig</dt><dd>
        <input type="date" aria-label="Fällig am" value=${faellig || ''} onChange=${(v) => (v.target.value ? lesen(v.target.value) && faelligSetzen(v.target.value) : faelligSetzen(''))} />
        <div class="kurzwahl">${schnellwahl(heute).map((w) => html`<button class="kn" aria-pressed=${String(faellig === w.tag)} title=${datumKurz(w.tag)} onClick=${() => faelligSetzen(w.tag)}>${w.name}</button>`)}
          ${faellig && html`<button class="kn" onClick=${() => faelligSetzen('')}>Ohne Datum</button>`}</div></dd>
      <dt>Wiederholen</dt><dd><${Wiederholen} a=${a} faellig=${faellig} heute=${heute} setzen=${still} /></dd>
      <dt>Erinnern</dt><dd><${Erinnern} a=${a} faellig=${faellig} heute=${heute} setzen=${still} /></dd>
      ${liste?.geteilt && html`<dt>Zuständig</dt><dd><select aria-label="Zuständig" onChange=${(v) => still({ zustaendig: v.target.value })}>
        ${['', ...PROFILE.map((p) => p.name)].map((n) => html`<option value=${n} selected=${n === (a.zustaendig || '')}>${n || 'Niemand'}</option>`)}</select></dd>`}
    </dl>

    <${Schritte} key=${id} a=${a} k=${k} setzen=${setzen} />
    <h2>Beschreibung</h2>
    <${Textfeld} key=${`${id}/beschreibung`} id=${`${id}/beschreibung`} name="Beschreibung" klasse="gross" platzhalter="Notizen, Links, Mengen …" wert=${a.beschreibung || ''} offline=${k.daten.offline} speichern=${(t) => still({ beschreibung: t.slice(0, 10000) })} />
    <${Loeschen} key=${`${id}/weg`} k=${k} a=${a} />
    ${!Number.isNaN(erstellt.getTime()) && html`<p class="leise">${erstelltText(tagVon(erstellt), heute)}</p>`}`;
}

function Wiederholen({ a, faellig, heute, setzen }) {
  const w = wdh.regel(a.wiederholung);
  // Ohne Datum bekommt die Aufgabe den ersten passenden Termin, wie in der App
  const speichern = (neu) => setzen({ wiederholung: neu && wdh.alsJson(neu), ...(neu && !faellig ? { faellig: wdh.startTermin(neu, heute) } : {}) });
  const art = (wert) => speichern(wert ? { ...wdh.vorlage(wert, faellig || heute), abstand: w?.abstand || 1, abErledigen: !!w?.abErledigen } : null);
  const tag = (t) => speichern({ ...w, tage: w.tage.includes(t) ? w.tage.filter((x) => x !== t) : [...w.tage, t].sort() });
  return html`<select aria-label="Wiederholen" onChange=${(v) => art(v.target.value)}>
      <option value="" selected=${!w}>Nicht wiederholen</option>
      ${Object.entries(wdh.ARTEN).map(([id, x]) => html`<option value=${id} selected=${w?.art === id}>${x.text}</option>`)}
    </select>
    ${w && html`<div class="regel">
      <label>Alle <input type="number" min="1" max="99" value=${w.abstand} onChange=${(v) => { const n = Math.round(Number(v.target.value)); if (n >= 1 && n <= 99) speichern({ ...w, abstand: n }); else v.target.value = w.abstand; }} /> ${w.abstand > 1 ? wdh.ARTEN[w.art].mehrzahl : wdh.ARTEN[w.art].einzahl}</label>
      ${w.art === 'woche' && !w.abErledigen && html`<div class="tage" role="group" aria-label="An diesen Tagen">${TAGE_KURZ.map((t, i) => html`<button aria-label=${TAGE_LANG[i]} aria-pressed=${String(w.tage.includes(i + 1))} onClick=${() => tag(i + 1)}>${t}</button>`)}</div>`}
      <label class="schalter"><input type="checkbox" checked=${w.abErledigen} onChange=${(v) => speichern({ ...w, abErledigen: v.target.checked })} />erst ab dem Abhaken zählen</label>
      <small class="leise">${wdh.text(w)}</small>
    </div>`}`;
}

function Erinnern({ a, faellig, heute, setzen }) {
  const zeit = new Date(a.erinnerung || NaN);
  const da = !Number.isNaN(zeit.getTime());
  const [frei, setFrei] = useState(false);
  const jetzt = new Date();
  const wahl = (wert) => {
    setFrei(wert === 'frei');
    if (wert !== 'frei') setzen({ erinnerung: wert });
  };
  const lokal = (d) => `${tagVon(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
  // Handys holen im Hintergrund nur alle paar Stunden, darum gleich dazusagen
  const knapp = da && zeit > jetzt && zeit - jetzt < 6 * 3600000;
  return html`<select aria-label="Erinnern" onChange=${(v) => wahl(v.target.value)}>
      <option value="" selected=${!da && !frei}>Nicht erinnern</option>
      ${da && html`<option value=${a.erinnerung} selected=${!frei}>${erinnern.text(zeit, heute)}</option>`}
      ${erinnern.optionen(jetzt, faellig).map((o) => html`<option value=${o.zeit.toISOString()}>${o.name} (${erinnern.text(o.zeit, heute).replace(/^(Heute|Morgen), /, '')})</option>`)}
      <option value="frei" selected=${frei}>Datum und Uhrzeit wählen</option>
    </select>
    ${frei && html`<input type="datetime-local" aria-label="Erinnern am" min=${lokal(jetzt)} value=${lokal(da ? zeit : new Date(`${plusTage(heute, 1)}T09:00`))}
      onChange=${(v) => { const d = new Date(v.target.value); if (!Number.isNaN(d.getTime())) setzen({ erinnerung: d.toISOString() }); }} />`}
    ${da && zeit <= jetzt && html`<small class="leise">Schon vorbei</small>`}
    ${knapp && html`<small class="leise">Kommt am Handy. Öffne dort kurz SB Home, sonst kann sie zu spät sein.</small>`}`;
}

function Schritte({ a, k, setzen }) {
  const [neu, setNeu] = useState('');
  const schritte = Array.isArray(a.schritte) ? a.schritte : [];
  const speichern = (l, text) => setzen({ schritte: l }, text);
  async function dazu(v) {
    v.preventDefault();
    const text = neu.trim();
    if (!text) return;
    // Ausgehend vom neuesten Stand, falls am Handy inzwischen einer dazukam
    const jetzt = k.daten.satz('todo_aufgaben', a.id)?.schritte || [];
    if (await speichern([...jetzt, { text, erledigt: false }])) setNeu('');
  }
  return html`<h2>Schritte${schritte.length > 0 && html`<small>${schritte.filter((s) => s.erledigt).length} von ${schritte.length}</small>`}</h2>
    <ul class="schritte">${schritte.map((s, i) => html`<li key=${i}>
      <label class="schalter"><input type="checkbox" checked=${!!s.erledigt} onChange=${() => speichern(schritte.map((x, j) => (j === i ? { ...x, erledigt: !x.erledigt } : x)))} /><span class=${s.erledigt ? 'weg' : ''}>${s.text}</span></label>
      <button class="rund" aria-label=${`Schritt ${s.text} entfernen`} onClick=${() => speichern(schritte.filter((_, j) => j !== i), 'Schritt entfernt')}>×</button></li>`)}</ul>
    <form onSubmit=${dazu}><div class="feld"><input value=${neu} onInput=${(v) => setNeu(v.target.value)} placeholder="Schritt hinzufügen" aria-label="Schritt hinzufügen" autocomplete="off" /></div></form>`;
}

function Loeschen({ k, a }) {
  const [fragt, setFragt] = useState(false);
  const weg = async () => {
    if (await k.tun(() => aufgaben.loeschen(k.daten, a.id))) k.schliessen();
  };
  if (!fragt) return html`<div class="knr"><button class="kn" onClick=${() => setFragt(true)}>Aufgabe löschen</button></div>`;
  return html`<div class="knr"><p>„${a.titel}“ verschwindet aus der Liste.</p><button class="kn gefahr" onClick=${weg}>Endgültig löschen</button><button class="kn" onClick=${() => setFragt(false)}>Behalten</button></div>`;
}
