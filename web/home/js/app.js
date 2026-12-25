// Der Rahmen: Anmelden, Heft mit Laschen, linke und rechte Seite, Hinweise.
import { html, render, useEffect, useLayoutEffect, useRef, useState } from './ansicht.js';
import * as aufgaben from './aufgaben.js';
import * as aussehen from './aussehen.js';
import { Daten } from './daten.js';
import { Heimserver, PROFILE } from './heimserver.js';
import { Kalender } from './kalender.js';
import { kiste } from './kiste.js';
import { tagVon } from './logik/datum.js';
import { tagesblatt } from './logik/kalender.js';
import { haengt } from './logik/suche.js';
import * as pinnwand from './pinnwand.js';
import { Schreiber } from './schreiber.js';
import { Anmelden } from './seiten/anmelden.js';
import { AufgabeSeite } from './seiten/aufgabe.js';
import { BibliothekLinks, BibliothekRechts, EintragSeite } from './seiten/bibliothek.js';
import { EinstellungenLinks, EinstellungenRechts } from './seiten/einstellungen.js';
import { HeuteLinks, HeuteRechts } from './seiten/heute.js';
import { KalenderLinks, MELDUNGEN, TerminSeite, useTermine } from './seiten/kalender.js';
import { NeuBlatt } from './seiten/neu.js';
import { NotizSeite } from './seiten/notiz.js';
import { NotizenLinks, NotizenRechts } from './seiten/notizen.js';
import { PinnwandLinks, SammlungSeite, SuchBlatt } from './seiten/pinnwand.js';
import { TodoLinks, TodoRechts, offenHeute } from './seiten/todo.js';
import { Symbol, farbe } from './teile.js';
import { entwuerfeLeeren } from './textfeld.js';
import * as weg from './weg.js';

const MODULE = [{ id: 'heute', name: 'Heute' }, { id: 'wand', name: 'Pinnwand' }, { id: 'todo', name: 'To-do' }, { id: 'kalender', name: 'Kalender' }, { id: 'notizen', name: 'Notizen' }, { id: 'bib', name: 'Bibliothek' }];
const HINWEIS_MS = 6000;
const VERSTECKT_MS = 60000;

const wurzel = document.getElementById('app');
const server = new Heimserver();
const daten = new Daten(server, kiste);
const schreiber = new Schreiber(daten);
const kalender = new Kalender(daten, kiste);
const uhr = new Intl.DateTimeFormat('de-AT', { hour: 'numeric', minute: '2-digit' });
const tagUhr = new Intl.DateTimeFormat('de-AT', { day: 'numeric', month: 'long', hour: 'numeric', minute: '2-digit' });

function standText(geladenAm, heute) {
  if (!geladenAm) return 'Offline. Sobald der Heimserver erreichbar ist, geht es weiter.';
  const zeit = new Date(geladenAm);
  return `Offline. Du siehst den Stand von ${(tagVon(zeit) === heute ? uhr : tagUhr).format(zeit)}, eintragen geht wieder mit Verbindung.`;
}

/** Zeichnet neu, sobald sich der Stand ändert, und um Mitternacht. */
function useStand() {
  const [, neu] = useState(0);
  const [heute, setHeute] = useState(() => tagVon(new Date()));
  useEffect(() => daten.abonnieren(() => neu((n) => n + 1)), []);
  useEffect(() => {
    const pruefen = () => setHeute(tagVon(new Date()));
    const t = setInterval(pruefen, 30000);
    document.addEventListener('visibilitychange', pruefen);
    return () => {
      clearInterval(t);
      document.removeEventListener('visibilitychange', pruefen);
    };
  }, []);
  return heute;
}

function Hinweis({ hinweis, schliessen }) {
  useEffect(() => {
    const t = setTimeout(schliessen, HINWEIS_MS);
    return () => clearTimeout(t);
  }, [hinweis]);
  const zurueck = () => {
    schliessen();
    hinweis.rueckgaengig();
  };
  return html`<div class="toast" role="status"><span>${hinweis.text}</span>
    ${hinweis.rueckgaengig ? html`<button onClick=${zurueck}>Rückgängig</button>` : html`<button onClick=${schliessen}>OK</button>`}
  </div>`;
}

function Heft({ profil, look, setLook, abmelden }) {
  const heute = useStand();
  const [ort, setOrt] = useState(weg.lesen);
  const [hinweis, setHinweis] = useState(null);
  const [klebt, setKlebt] = useState(null);
  /** Was der Dialog „Neu“ vorschlägt, null = zu */
  const [neu, setNeu] = useState(null);
  const [suche, setSuche] = useState(false);
  const rechts = useRef(null);
  const neuRef = useRef(null);
  const { stand } = daten;
  // Die Lasche zeigt überall, wie viele Termine heute noch kommen
  const termine = useTermine({ daten, kalender }, heute, heute);

  useEffect(() => weg.starten(setOrt), []);
  // Zurück von der Anmeldung bei Google
  useEffect(() => {
    if (ort.seite !== 'kalender' || !MELDUNGEN[ort.sicht]) return;
    setHinweis({ text: MELDUNGEN[ort.sicht] });
    weg.umleiten('kalender');
  }, []);
  useEffect(() => {
    const taste = (v) => {
      if (v.ctrlKey || v.metaKey || v.altKey || v.target.closest('dialog')) return;
      if (v.target.closest('input, textarea, select, [contenteditable]')) {
        if (v.key === 'Escape') v.target.blur();
        return;
      }
      if (v.key === 'Escape') weg.schliessen();
      if (v.key.toLowerCase() === 'n') {
        v.preventDefault();
        neuRef.current();
      }
      if (v.key === '/') {
        v.preventDefault();
        setSuche(true);
      }
      const m = MODULE[Number(v.key) - 1];
      if (m) weg.gehe(m.id);
    };
    addEventListener('keydown', taste);
    return () => removeEventListener('keydown', taste);
  }, []);
  const schluessel = ort.eintrag && `${ort.eintrag.modul}/${ort.eintrag.id}`;
  useEffect(() => {
    if (rechts.current) rechts.current.scrollTop = 0;
  }, [schluessel]);

  /** Führt eine Änderung aus und zeigt danach „Rückgängig“ oder was schiefging. Gibt zurück, ob es geklappt hat. */
  async function tun(f) {
    try {
      const r = await f();
      if (r) setHinweis({ text: r.text, rueckgaengig: r.rueckgaengig && (() => tun(async () => { await r.rueckgaengig(); })) });
      return true;
    } catch (fehler) {
      setHinweis({ text: fehler.status === 0 ? fehler.message : `Das hat nicht geklappt. ${fehler.message}` });
      return false;
    }
  }
  const umschalten = (id) => {
    setKlebt(id);
    tun(() => aufgaben.umschalten(daten, id, new Date(), heute));
  };
  const liste = (a) => stand.todo_listen.find((l) => l.id === a?.liste);
  const zeile = (a) => ({
    aufgabe: a,
    geteilt: liste(a)?.geteilt,
    an: ort.eintrag?.id === a.id,
    klebt: klebt === a.id,
    oeffnen: (id) => weg.oeffnen('todo', id),
    umschalten,
  });

  // Was jede Seite braucht
  const k = {
    daten, stand, heute, profil, liste, zeile, tun, umschalten, klebt,
    ich: server.nutzer?.id,
    partner: PROFILE.find((p) => p.name !== profil)?.name,
    geladen: !!daten.geladenAm || daten.offline,
    schreiber,
    kalender,
    klassen: aussehen.klassen(look),
    offen: ort.eintrag,
    gehe: weg.gehe,
    sagen: (text) => setHinweis({ text }),
    oeffnen: weg.oeffnen,
    ersetzen: weg.ersetzen,
    neueNotiz: (felder) => weg.oeffnen('notizen', schreiber.neu(felder).id),
    /** Der Schalter „An die Pinnwand“ oben an einem Eintrag. */
    nadel: (modul, eintrag) => {
      const an = haengt(stand.pinnwand, modul, eintrag).length > 0;
      return daten.offline ? null : { an, umschalten: () => tun(() => pinnwand.setzen(daten, modul, eintrag, !an)) };
    },
    neuerTermin: (tag, stunde) => setNeu({ art: 'kalender', tag, stunde }),
    schliessen: weg.schliessen,
  };
  const seite = [...MODULE.map((m) => m.id), 'einstellungen'].includes(ort.seite) ? ort.seite : 'heute';
  const links = {
    heute: () => html`<${HeuteLinks} k=${k} />`,
    wand: () => html`<${PinnwandLinks} k=${k} />`,
    todo: () => html`<${TodoLinks} k=${k} ort=${ort} />`,
    kalender: () => html`<${KalenderLinks} k=${k} ort=${ort} />`,
    notizen: () => html`<${NotizenLinks} k=${k} ort=${ort} />`,
    bib: () => html`<${BibliothekLinks} k=${k} ort=${ort} />`,
    einstellungen: () => html`<${EinstellungenLinks} profil=${profil} k=${k} aussehen=${look} aendern=${(a) => setLook({ ...look, ...a })} abmelden=${abmelden} />`,
  }[seite]();
  const Eintrag = { todo: AufgabeSeite, kalender: TerminSeite, notizen: NotizSeite, bib: EintragSeite, sammlung: SammlungSeite }[ort.eintrag?.modul];
  const rechteSeite = Eintrag ? html`<${Eintrag} key=${ort.eintrag.id} k=${k} id=${ort.eintrag.id} />` : {
    kalender: () => null,
    wand: () => null,
    heute: () => html`<${HeuteRechts} k=${k} />`,
    todo: () => html`<${TodoRechts} k=${k} ort=${ort} />`,
    notizen: () => html`<${NotizenRechts} />`,
    bib: () => html`<${BibliothekRechts} />`,
    einstellungen: () => html`<${EinstellungenRechts} module=${MODULE} />`,
  }[seite]();
  // „Neu“ meint auf der Seite der Notizen gleich eine Notiz
  neuRef.current = () => {
    if (daten.offline) return;
    if (seite === 'notizen') k.neueNotiz({ nachschlagen: ort.sicht === 'nachschlagen', geteilt: ort.sicht === 'geteilt' });
    else setNeu({ art: ['bib', 'kalender'].includes(seite) ? seite : 'todo', tag: seite === 'kalender' ? ort.teil : '' });
  };
  const zahlen = { todo: offenHeute(stand, heute), kalender: tagesblatt(termine, heute, Date.now()).kommt.length };
  // Woche, Monat und Pinnwand brauchen beide Seiten, bis man etwas öffnet
  const eins = ['kalender', 'wand'].includes(seite) && !Eintrag;

  return html`<div class="heft">
    <main class=${`blatt${eins ? ' eins' : ''}${ort.eintrag ? ' auf' : ''}`}>
      <section class="seite li" key=${ort.ganz}>
        ${daten.offline && html`<p class="off" role="status">${standText(daten.geladenAm, heute)}</p>`}
        ${links}
      </section>
      ${!eins && html`<section class=${`seite re${ort.eintrag?.modul === 'notizen' ? ' schreiben' : ''}`} ref=${rechts}>${rechteSeite}</section>`}
    </main>
    <nav class="rand" aria-label="Suche, Einstellungen und Module">
      <div class="oben">
        <button aria-label="Suchen" title="Suchen" onClick=${() => setSuche(true)}><${Symbol} n="lupe" /><span>Suchen</span><kbd>/</kbd></button>
        <button aria-label="Einstellungen" title="Einstellungen" aria-current=${seite === 'einstellungen' ? 'page' : null} onClick=${() => weg.gehe('einstellungen')}><${Symbol} n="regler" /><span>Einstellungen</span></button>
      </div>
      <div class="laschen">
        ${MODULE.map((m) => html`<button class=${`lasche${m.id === 'wand' ? ' wa' : ''}`} key=${m.id} style=${farbe(m.id)} aria-label=${zahlen[m.id] ? `${m.name}, ${zahlen[m.id]} ${m.id === 'kalender' ? 'heute' : 'offen'}` : m.name} title=${m.name} aria-current=${m.id === seite ? 'page' : null} onClick=${() => weg.gehe(m.id)}><${Symbol} n=${m.id} /><span>${m.name}</span>${zahlen[m.id] > 0 && html`<em>${zahlen[m.id]}</em>`}</button>`)}
      </div>
      <button class="klapp" aria-label=${look.eng ? 'Namen zeigen' : 'Nur Symbole'} onClick=${() => setLook({ ...look, eng: !look.eng })}><${Symbol} n="weit" /><span>Schmaler</span></button>
    </nav>
    ${seite !== 'einstellungen' && !daten.offline && html`<button class="neu" style=${farbe(['notizen', 'bib', 'kalender'].includes(seite) ? seite : 'todo')} aria-label="Neu" onClick=${() => neuRef.current()}><${Symbol} n="plus" /><span>Neu</span></button>`}
    ${suche && html`<${SuchBlatt} k=${k} schliessen=${() => setSuche(false)} />`}
    ${neu && html`<${NeuBlatt} k=${k} ...${neu} schliessen=${() => setNeu(null)} />`}
    ${hinweis && html`<${Hinweis} hinweis=${hinweis} schliessen=${() => setHinweis(null)} />`}
  </div>`;
}

function App() {
  const [profil, setProfil] = useState(server.angemeldet ? server.profil : null);
  const [look, setLookRoh] = useState(() => aussehen.lesen(server.profil));
  const [, geraetNeu] = useState(0);
  const setLook = (a) => {
    aussehen.merken(profil, a);
    setLookRoh(a);
  };
  const angemeldet = () => {
    setLookRoh(aussehen.lesen(server.profil));
    setProfil(server.profil);
    daten.starten();
  };

  useLayoutEffect(() => {
    wurzel.className = aussehen.klassen(look);
  });
  useEffect(() => {
    aussehen.beiWechsel(() => geraetNeu((n) => n + 1));
    // Beim Abmelden verschwindet auch der gemerkte Stand aus diesem Browser
    server.aufAbgemeldet = () => {
      daten.zuruecksetzen();
      schreiber.zuruecksetzen();
      kalender.zuruecksetzen();
      kiste.leeren();
      entwuerfeLeeren();
      setProfil(null);
    };
    if (server.angemeldet) {
      schreiber.starten();
      daten.starten();
    }
    // Ein vergessener Tab im Hintergrund soll den Heimserver nicht beschäftigen
    let schlaf;
    document.addEventListener('visibilitychange', () => {
      clearTimeout(schlaf);
      if (document.hidden) schlaf = setTimeout(() => daten.trennen(), VERSTECKT_MS);
      else if (server.angemeldet && !daten.stoppen) server.erneuern().catch(() => {}).then(() => server.angemeldet && daten.verbinden());
    });
    addEventListener('online', () => server.angemeldet && daten.verbinden());
    // Abmelden oder Anmelden in einem anderen Tab gilt auch hier
    addEventListener('storage', (v) => v.key === 'sbhome_anmeldung' && location.reload());
  }, []);

  if (!profil) return html`<${Anmelden} server=${server} fertig=${angemeldet} />`;
  return html`<${Heft} key=${profil} profil=${profil} look=${look} setLook=${setLook} abmelden=${() => schreiber.alles().then(() => server.abmelden())} />`;
}

wurzel.className = aussehen.klassen(aussehen.lesen(server.profil));
render(html`<${App} />`, wurzel);
if ('serviceWorker' in navigator && isSecureContext) navigator.serviceWorker.register('sw.js').catch(() => {});
