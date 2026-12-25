import { html, useEffect, useRef, useState } from '../ansicht.js';
import { TAGE_KURZ, lesen, plusMonate, plusTage, tagImMonat, tagVon, wochentag } from '../logik/datum.js';
import * as L from '../logik/kalender.js';
import { terminPin } from '../logik/suche.js';
import * as T from '../logik/termin.js';
import { verstehen } from '../logik/neu.js';
import { Blatt, EintragKopf, Kopf, Leer, Reiter, Symbol, farbe } from '../teile.js';

const SICHTEN = [['', 'Woche'], ['monat', 'Monat']];
const STUNDE_PX = 44;
const NACHSEHEN_MS = 60000;
const HILFE = 'https://support.google.com/cloud/answer/15549945';

/** Was nach der Rückkehr von Google dasteht (Adresse #/kalender.<grund>). */
export const MELDUNGEN = {
  verbunden: 'Google Kalender ist verbunden.',
  abgelehnt: 'Google Kalender ist nicht verbunden, du hast abgelehnt.',
  abgelaufen: 'Die Anmeldung bei Google hat zu lange gedauert. Bitte noch einmal.',
  rechte: 'Google hat nicht alles erlaubt. Bitte bei Google beide Häkchen setzen.',
  fehler: 'Google hat die Anmeldung nicht angenommen. Stimmen Client-ID und Secret?',
};

/** Hält die Termine dieses Zeitraums frisch, solange die Seite zu sehen ist. */
export function useTermine({ daten, kalender }, von, bis) {
  const wahl = kalender.sichtbare().map((k) => k.id).join();
  useEffect(() => {
    const nachsehen = () => !document.hidden && kalender.brauchen(von, bis);
    nachsehen();
    const t = setInterval(nachsehen, NACHSEHEN_MS);
    document.addEventListener('visibilitychange', nachsehen);
    return () => {
      clearInterval(t);
      document.removeEventListener('visibilitychange', nachsehen);
    };
  }, [von, bis, wahl, daten.offline]);
  return kalender.termine();
}

/** Die Uhrzeit, jede Minute neu. */
export function useJetzt() {
  const [jetzt, setJetzt] = useState(Date.now);
  useEffect(() => {
    const t = setInterval(() => setJetzt(Date.now()), 30000);
    return () => clearInterval(t);
  }, []);
  return jetzt;
}

const terminFarbe = (t) => {
  const schrift = L.schriftAuf(t.farbe);
  return schrift ? { '--t': t.farbe, '--ts': schrift } : {};
};
const titel = (t) => html`<span class=${t.abgesagt ? 'durch' : ''}>${t.titel}</span>`;

export const TerminZeile = ({ k, t, tag, vorbei }) => html`
  <div class=${`z termin${vorbei ? ' vorbei' : ''}${k.offen?.id === L.schluessel(t) ? ' an' : ''}`} style=${farbe('kalender')}>
    <time>${L.zeitAm(t, tag)}</time>
    <button class="t" onClick=${() => k.oeffnen('kalender', L.schluessel(t))}><b>${titel(t)}</b>${(t.ort || t.ganztags) && html`<small>${[t.ganztags && L.zeitspanne(t), t.ort].filter(Boolean).join(', ')}</small>`}</button>
    <i class="pu tf" style=${terminFarbe(t)}></i>
  </div>`;

function Woche({ k, tage, termine, jetzt, aufgaben, eintragen }) {
  const { von, bis } = L.stunden(termine, tage);
  const y = (min) => ((min - von * 60) / 60) * STUNDE_PX;
  const hoehe = { height: `${(bis - von) * STUNDE_PX}px` };
  const klasse = (tag) => (tag === k.heute ? ' h' : '');
  // Ein Klick in eine freie Stunde trägt dort ein; mit der Tastatur geht das über „Neu“
  const frei = (tag) => (v) => v.target === v.currentTarget && eintragen?.(tag, Math.min(23, von + Math.floor(v.offsetY / STUNDE_PX)));
  const uhren = Array.from({ length: bis - von }, (_, i) => von + i).filter((h) => h % 2 === 0 && h > von);
  return html`<div class="wk">
    <i></i>${tage.map((tag) => html`<div class=${`kt${klasse(tag)}`} key=${`t${tag}`} aria-current=${tag === k.heute ? 'date' : null}>${TAGE_KURZ[wochentag(tag) - 1]}<b>${tagImMonat(tag)}</b></div>`)}
    <i></i>${tage.map((tag) => html`<div class="kd" key=${`d${tag}`}>
      ${L.termineAm(termine, tag).filter((t) => t.ganztags).map((t) => html`<button class="tf" key=${L.schluessel(t)} style=${terminFarbe(t)} title=${t.titel} onClick=${() => k.oeffnen('kalender', L.schluessel(t))}>${titel(t)}</button>`)}
      ${aufgaben(tag).map((a) => html`<button class="td" key=${a.id} title=${a.titel} aria-label=${`Aufgabe ${a.titel}`} onClick=${() => k.oeffnen('todo', a.id)}>${a.titel}</button>`)}
    </div>`)}
    <div class="uhrz" style=${hoehe}>${uhren.map((h) => html`<span key=${h} style=${{ top: `${y(h * 60)}px` }}>${h}</span>`)}</div>
    ${tage.map((tag) => html`<div class=${`std${klasse(tag)}`} key=${`s${tag}`} style=${hoehe} onClick=${frei(tag)}>
      ${tag === k.heute && L.minutenAm(tag, jetzt) >= von * 60 && L.minutenAm(tag, jetzt) <= bis * 60 && html`<i class="linie" style=${{ top: `${y(L.minutenAm(tag, jetzt))}px` }}></i>`}
      ${L.platzieren(termine, tag).filter((p) => p.bis > von * 60).map((p) => ({ ...p, von: Math.max(p.von, von * 60) })).map((p) => html`<button class=${`ter tf${k.offen?.id === L.schluessel(p.termin) ? ' an' : ''}`} key=${L.schluessel(p.termin)} title=${`${p.termin.titel}, ${L.zeitspanne(p.termin)}`}
        style=${{ ...terminFarbe(p.termin), top: `${y(p.von) + 1}px`, height: `${y(p.bis) - y(p.von) - 3}px`, left: `calc(${(p.spalte / p.spalten) * 100}% + 3px)`, width: `calc(${100 / p.spalten}% - 5px)` }}
        onClick=${() => k.oeffnen('kalender', L.schluessel(p.termin))}>${titel(p.termin)}<small>${L.zeitAm(p.termin, tag)}</small></button>`)}
    </div>`)}
  </div>`;
}

const Monat = ({ k, mitte, termine, aufgaben }) => html`<div class="mon">
  ${TAGE_KURZ.map((t) => html`<div class="k" key=${t}>${t}</div>`)}
  ${L.monatsTage(mitte).map((tag) => html`<div key=${tag} class=${`${tag === k.heute ? 'h' : ''}${tag.slice(0, 7) === mitte.slice(0, 7) ? '' : ' fern'}`}>
    <button class="tagz" aria-label=${`Woche mit dem ${tagImMonat(tag)}. öffnen`} aria-current=${tag === k.heute ? 'date' : null} onClick=${() => k.gehe(`kalender..${tag}`)}>${tagImMonat(tag)}</button>
    ${L.termineAm(termine, tag).map((t) => html`<button class="tf" key=${L.schluessel(t)} style=${terminFarbe(t)} title=${`${t.titel}, ${L.zeitspanne(t)}`} onClick=${() => k.oeffnen('kalender', L.schluessel(t))}>${titel(t)}</button>`)}
    ${aufgaben(tag).map((a) => html`<button class="td" key=${a.id} title=${a.titel} aria-label=${`Aufgabe ${a.titel}`} onClick=${() => k.oeffnen('todo', a.id)}>${a.titel}</button>`)}
  </div>`)}
</div>`;

/** Einmal einrichten: Jede Person hat bei Google ihr eigenes Projekt, die Zugangsdaten kennt nur der Heimserver. */
function Verbinden({ k }) {
  const { stand } = k.kalender;
  const [id, setId] = useState('');
  const [geheimnis, setGeheimnis] = useState('');
  const [neu, setNeu] = useState(!stand.bekannt);
  const los = async (v) => {
    v?.preventDefault();
    await k.tun(async () => {
      location.href = await k.kalender.verbinden(neu ? { client_id: id, client_geheimnis: geheimnis } : {});
    });
  };
  if (!stand.eingerichtet) return html`<${Leer}>Der Kalender ist am Heimserver noch nicht eingerichtet.<//>`;
  if (k.daten.offline) return html`<${Leer}>Verbinden geht, sobald der Heimserver erreichbar ist.<//>`;
  return html`<div class="einrichten">
    <h2>${stand.bekannt ? 'Google hat die Anmeldung beendet' : 'Mit deinem Google Kalender verbinden'}</h2>
    ${neu ? html`
      <p>Das ist einmal nötig, danach stehen deine Termine hier. Der Zugang bleibt am Heimserver, verschlüsselt.</p>
      <ol>
        <li>In der <a href="https://console.cloud.google.com/" target="_blank" rel="noreferrer">Google Cloud Console</a> mit deinem Konto ein Projekt anlegen und den <a href=${HILFE} target="_blank" rel="noreferrer">persönlichen Modus</a> wählen.</li>
        <li>Dort die „Google Calendar API“ einschalten.</li>
        <li>Einen Client vom Typ „Webanwendung“ anlegen, mit dieser Weiterleitungsadresse:<code>${stand.rueckadresse}</code></li>
        <li>Client-ID und Client-Secret hier eintragen.</li>
      </ol>
      <form onSubmit=${los}>
        <label class="feld"><input aria-label="Client-ID" placeholder="Client-ID" autocomplete="off" required value=${id} onInput=${(v) => setId(v.target.value)} /></label>
        <label class="feld"><input type="password" aria-label="Client-Secret" placeholder="Client-Secret" autocomplete="off" required value=${geheimnis} onInput=${(v) => setGeheimnis(v.target.value)} /></label>
        <button class="kn s">Weiter zu Google</button>
      </form>` : html`
      <p>Einmal neu zustimmen genügt.</p>
      <div class="knr"><button class="kn s" onClick=${los}>Neu verbinden</button><button class="kn" onClick=${() => setNeu(true)}>Andere Zugangsdaten</button></div>`}
  </div>`;
}

export function KalenderWahl({ k, schliessen }) {
  const { kalender } = k;
  const [sicher, setSicher] = useState(false);
  const trennen = () => k.tun(async () => {
    await kalender.trennen();
    schliessen();
    return { text: 'Google Kalender ist getrennt. Deine Termine bleiben bei Google.' };
  });
  return html`<${Blatt} titel="Deine Kalender" schliessen=${schliessen}>
    ${kalender.stand.kalender.map((x) => html`<label class="schalter" key=${x.id}>
      <input type="checkbox" checked=${kalender.istSichtbar(x)} onChange=${(v) => kalender.sichtbarSetzen(x.id, v.target.checked)} /><i class="pu tf" style=${terminFarbe(x)}></i>${x.name}</label>`)}
    <p class="leise">Die Auswahl gilt in diesem Browser.</p>
    <div class="knr">${sicher
      ? html`<button class="kn gefahr" onClick=${trennen}>Ja, trennen</button><button class="kn" onClick=${() => setSicher(false)}>Verbunden lassen</button>`
      : html`<button class="kn" onClick=${() => setSicher(true)}>Von Google trennen</button>`}</div>
  <//>`;
}

export function KalenderLinks({ k, ort }) {
  const { kalender, heute, stand } = k;
  const sicht = ort.sicht === 'monat' ? 'monat' : '';
  const mitte = lesen(ort.teil) || heute;
  const tage = sicht ? L.monatsTage(mitte) : L.wochenTage(mitte);
  const [von, bis] = [tage[0], tage[tage.length - 1]];
  const termine = useTermine(k, von, bis);
  const jetzt = useJetzt();
  const [wahl, setWahl] = useState(false);
  const zu = (tag) => k.gehe(tag === heute ? `kalender${sicht && `.${sicht}`}` : `kalender.${sicht}.${tag}`);
  const blaettern = (n) => zu(sicht ? plusMonate(`${mitte.slice(0, 7)}-01`, n) : plusTage(mitte, 7 * n));
  const aufgaben = (tag) => stand.todo_aufgaben.filter((a) => a.faellig === tag && !a.erledigt);

  if (kalender.stand && !kalender.verbunden) return html`<${Kopf} titel="Kalender" /><${Verbinden} key=${String(kalender.stand.bekannt)} k=${k} />`;
  return html`
    <${Kopf} titel="Kalender" unter=${sicht ? L.monatsTitel(mitte) : L.wochenTitel(mitte)}>
      <div class="blaettern">
        <button class="rund" aria-label=${sicht ? 'Voriger Monat' : 'Vorige Woche'} onClick=${() => blaettern(-1)}><${Symbol} n="weit" klasse="i links" /></button>
        <button class="kn" onClick=${() => zu(heute)}>Heute</button>
        <button class="rund" aria-label=${sicht ? 'Nächster Monat' : 'Nächste Woche'} onClick=${() => blaettern(1)}><${Symbol} n="weit" /></button>
        ${kalender.verbunden && html`<button class="rund" aria-label="Kalender auswählen" title="Kalender auswählen" onClick=${() => setWahl(true)}><${Symbol} n="regler" /></button>`}
      </div>
    <//>
    <${Reiter} modul="kalender" sichten=${SICHTEN} aktiv=${sicht} waehlen=${(id) => k.gehe(`kalender${id || ort.teil ? `.${id}` : ''}${ort.teil && `.${ort.teil}`}`)} />
    ${kalender.fehler && html`<p class="fehler" role="status">${kalender.fehler}</p>`}
    ${kalender.verbunden && !kalender.da(von, bis) && !kalender.fehler && html`<p class="leise" role="status">${k.daten.offline ? 'Dieser Zeitraum ist ohne Verbindung nicht da.' : 'Termine werden geladen …'}</p>`}
    ${sicht ? html`<${Monat} k=${k} mitte=${mitte} termine=${termine} aufgaben=${aufgaben} />` : html`<${Woche} k=${k} tage=${tage} termine=${termine} jetzt=${jetzt} aufgaben=${aufgaben} eintragen=${!k.daten.offline && kalender.schreibbare().length ? (tag, stunde) => k.neuerTermin(tag, stunde) : null} />`}
    ${wahl && html`<${KalenderWahl} k=${k} schliessen=${() => setWahl(false)} />`}`;
}

const ERINNERUNGEN = [0, 10, 30, 60, 120, 1440, 2880];

/** Neuer Termin oder ein bestehender zum Ändern. Google bekommt nur, was sich geändert hat. */
export function TerminFormular({ k, termin, tag, stunde, text = '', fertig, abbrechen }) {
  const { kalender } = k;
  const vorher = useRef(null);
  vorher.current ||= termin ? T.aus(termin) : T.neu(tag || k.heute, k.heute, new Date(), stunde);
  const [e, setE] = useState({ ...vorher.current, titel: termin ? vorher.current.titel : text });
  const [selbst, setSelbst] = useState(!!termin);
  const [ziel, setZiel] = useState(termin?.kalender || kalender.schreibbare()[0]?.id);
  const [laeuft, setLaeuft] = useState(false);
  const [gezeigt, setGezeigt] = useState('');
  const feld = useRef(null);
  useEffect(() => {
    feld.current?.focus();
  }, []);

  // Tag und Uhrzeit aus dem Titel gelten, bis man den Beginn selbst wählt
  const n = selbst ? null : verstehen(e.titel, k.heute);
  const w = n && (n.tag || n.zeit) ? T.mitErkanntem({ ...e, titel: n.titel }, n) : e;
  const aendern = (felder) => setE({ ...e, ...felder });
  const beginn = (wert) => {
    if (!wert) return;
    setSelbst(true);
    setE(T.mitBeginn({ ...w, titel: e.titel }, wert));
  };
  const name = kalender.stand.kalender.find((x) => x.id === ziel)?.name;

  async function speichern(v) {
    v.preventDefault();
    const fehler = T.fehler(w);
    setGezeigt(fehler || '');
    if (fehler || laeuft) return;
    setLaeuft(true);
    const ok = await k.tun(async () => {
      if (!termin) {
        const t = await kalender.anlegen(ziel, T.felder(w));
        return { text: `Steht in „${name}“: ${L.wann(t)}`, rueckgaengig: () => kalender.loeschen(t) };
      }
      const neu = T.felder(w, vorher.current);
      if (!Object.keys(neu).length) return null;
      const t = await kalender.aendern(termin, neu);
      return { text: 'Termin geändert', rueckgaengig: () => kalender.aendern(t, T.zurueck(termin, neu)) };
    });
    setLaeuft(false);
    if (ok) fertig();
  }

  const art = e.ganztags ? 'date' : 'datetime-local';
  const wert = (x) => (w.ganztags ? x.slice(0, 10) : x);
  return html`<form class="terminform" style=${farbe('kalender')} onSubmit=${speichern} noValidate>
    <div class="feld"><${Symbol} n="kalender" /><input ref=${feld} aria-label="Titel des Termins" placeholder=${termin ? 'Titel' : 'Zum Beispiel: Friseur Montag 15 Uhr'} maxlength="300" autocomplete="off" value=${e.titel} onInput=${(v) => aendern({ titel: v.target.value })} /></div>
    <label class="schalter"><input type="checkbox" checked=${w.ganztags} onChange=${(v) => { setSelbst(true); setE(T.mitGanztags({ ...w, titel: e.titel }, v.target.checked)); }} />Ganztägig</label>
    <label class="zeilenfeld"><span>Beginn</span><input type=${art} key=${`b${art}`} value=${wert(w.beginn)} onChange=${(v) => beginn(v.target.value)} /></label>
    <label class="zeilenfeld"><span>${w.ganztags ? 'Letzter Tag' : 'Ende'}</span><input type=${art} key=${`e${art}`} value=${wert(w.ende)} onChange=${(v) => { if (v.target.value) { setSelbst(true); setE({ ...w, titel: n?.titel ?? e.titel, ende: T.voll(v.target.value) }); } }} /></label>
    ${!termin && html`<label class="zeilenfeld"><span>Kalender</span><select aria-label="Kalender" value=${ziel} onChange=${(v) => setZiel(v.target.value)}>${kalender.schreibbare().map((x) => html`<option value=${x.id} selected=${x.id === ziel}>${x.name}</option>`)}</select></label>`}
    <label class="zeilenfeld"><span>Wo</span><input maxlength="300" autocomplete="off" value=${e.ort} onInput=${(v) => aendern({ ort: v.target.value })} /></label>
    <label class="zeilenfeld"><span>Erinnerung</span><select aria-label="Erinnerung" onChange=${(v) => aendern({ erinnerung: T.erinnerungLesen(v.target.value) })}>
      ${[['ueblich', 'Wie im Kalender üblich'], ['keine', 'Keine'], ...(e.erinnerung === 'bleibt' || vorher.current.erinnerung === 'bleibt' ? [['bleibt', 'Mehrere, wie bisher']] : []),
        ...[...new Set([...ERINNERUNGEN, vorher.current.erinnerung].filter(Number.isInteger))].sort((a, b) => a - b).map((m) => [m, L.erinnerungText(m)])]
        .map(([id, t]) => html`<option value=${id} selected=${id === e.erinnerung}>${t}</option>`)}</select></label>
    <label class="zeilenfeld oben"><span>Notiz</span><textarea rows="3" maxlength="8000" value=${e.beschreibung} onInput=${(v) => aendern({ beschreibung: v.target.value })}></textarea></label>
    ${gezeigt && html`<p class="fehler" role="alert">${gezeigt}</p>`}
    ${!termin && html`<p class="leise">Kommt in deinen Google Kalender „${name}“.</p>`}
    <div class="knr"><button class="kn s" disabled=${laeuft}>${termin ? 'Speichern' : 'Eintragen'}</button>${abbrechen && html`<button type="button" class="kn" onClick=${abbrechen}>Abbrechen</button>`}</div>
  </form>`;
}

export function TerminSeite({ k, id }) {
  const { kalender } = k;
  const [modus, setModus] = useState('');
  // Aus Suche oder Pinnwand kann ein Termin weit weg liegen: Das Jahr weiß seinen Tag, der Monat den Rest
  const fern = kalender.jahrTermine().find((x) => L.schluessel(x) === id);
  const t = useTermine(k, fern?.tagVon || k.heute, fern?.tagVon || k.heute).find((x) => L.schluessel(x) === id);
  useEffect(() => {
    if (!t) kalender.jahrBrauchen();
  }, [id, !t, kalender.verbunden]);
  const kopf = html`<${EintragKopf} modul="kalender" name="Kalender" schliessen=${k.schliessen} nadel=${t && k.nadel('kalender', terminPin(t))} />`;
  if (!t) return html`${kopf}<${Leer}>${kalender.unterwegs.size || kalender.jahrHolt || !kalender.stand || (fern && !k.daten.offline) ? 'Der Termin wird geladen …' : 'Diesen Termin gibt es nicht mehr.'}<//>`;
  if (modus === 'aendern') return html`${kopf}<h1>Termin bearbeiten</h1><${TerminFormular} k=${k} termin=${t} fertig=${() => setModus('')} abbrechen=${() => setModus('')} />`;
  const loeschen = () => k.tun(async () => {
    await kalender.loeschen(t);
    k.schliessen();
    return { text: `„${t.titel}“ ist gelöscht` };
  });
  const darf = t.aenderbar && !k.daten.offline;
  const text = L.reinText(t.beschreibung);
  const zeilen = [
    ['Wann', L.wann(t)],
    t.ort && ['Wo', html`${t.ort}<br /><a class="verweis" href=${`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(t.ort)}`} target="_blank" rel="noreferrer">In Maps öffnen</a>`],
    ['Kalender', html`<i class="pu tf mitte" style=${terminFarbe(t)}></i> ${kalender.kalenderVon(t)?.name}`],
    t.erinnerungen.length > 0 && ['Erinnerung', t.erinnerungen.map(L.erinnerungText).join(', ')],
    t.serie && ['Wiederholt', 'Teil einer Serie, ändern in Google Kalender'],
    t.gaeste && ['Gäste', 'Einladung, ändern in Google Kalender'],
    t.abgesagt && ['Antwort', 'Du hast abgesagt'],
    text && ['Notiz', html`<span class="mehrzeilig">${text}</span>`],
  ].filter(Boolean);
  return html`${kopf}
    <h1>${titel(t)}</h1>
    <dl class="an0">${zeilen.map(([name, wert]) => html`<dt>${name}</dt><dd>${wert}</dd>`)}</dl>
    ${modus === 'loeschen' ? html`<p>Auch aus Google Kalender löschen? Das lässt sich hier nicht zurücknehmen.</p>
      <div class="knr"><button class="kn gefahr" onClick=${loeschen}>Ja, löschen</button><button class="kn" onClick=${() => setModus('')}>Behalten</button></div>`
      : darf && html`<div class="knr"><button class="kn" onClick=${() => setModus('aendern')}>Bearbeiten</button><button class="kn" onClick=${() => setModus('loeschen')}>Termin löschen</button></div>`}
    ${/^https:\/\//.test(t.link) && html`<div class="knr"><a class="kn" href=${t.link} target="_blank" rel="noreferrer"><${Symbol} n="raus" />In Google Kalender öffnen</a></div>`}`;
}
