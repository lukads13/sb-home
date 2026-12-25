// Der Rahmen: Anmelden, Heft mit Laschen, linke und rechte Seite, Hinweise.
import { html, render, useEffect, useLayoutEffect, useRef, useState } from './ansicht.js';
import * as aufgaben from './aufgaben.js';
import * as aussehen from './aussehen.js';
import { Daten } from './daten.js';
import { Heimserver } from './heimserver.js';
import { kiste } from './kiste.js';
import { tagVon } from './logik/datum.js';
import { Anmelden } from './seiten/anmelden.js';
import { AufgabeSeite } from './seiten/aufgabe.js';
import { EinstellungenLinks, EinstellungenRechts } from './seiten/einstellungen.js';
import { HeuteLinks, HeuteRechts } from './seiten/heute.js';
import { Symbol, farbe } from './teile.js';
import * as weg from './weg.js';

const MODULE = [{ id: 'heute', name: 'Heute' }];
const HINWEIS_MS = 6000;
const VERSTECKT_MS = 60000;

const wurzel = document.getElementById('app');
const server = new Heimserver();
const daten = new Daten(server, kiste);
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
  const rechts = useRef(null);
  const { stand } = daten;

  useEffect(() => weg.starten(setOrt), []);
  useEffect(() => {
    const taste = (v) => {
      if (v.ctrlKey || v.metaKey || v.altKey || v.target.closest('input, textarea, select, [contenteditable]')) return;
      if (v.key === 'Escape') weg.schliessen();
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

  /** Führt eine Änderung aus und zeigt danach „Rückgängig“ oder was schiefging. */
  async function tun(f) {
    try {
      const r = await f();
      if (r) setHinweis({ text: r.text, rueckgaengig: r.rueckgaengig && (() => tun(async () => { await r.rueckgaengig(); })) });
    } catch (fehler) {
      setHinweis({ text: fehler.status === 0 ? fehler.message : `Das hat nicht geklappt. ${fehler.message}` });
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

  const seite = ort.seite === 'einstellungen' ? 'einstellungen' : 'heute';
  let rechteSeite;
  if (ort.eintrag?.modul === 'todo') {
    const a = daten.satz('todo_aufgaben', ort.eintrag.id);
    rechteSeite = html`<${AufgabeSeite} aufgabe=${a} liste=${liste(a)} heute=${heute} klebt=${klebt === a?.id} umschalten=${umschalten} schliessen=${weg.schliessen} />`;
  } else if (seite === 'heute') {
    rechteSeite = html`<${HeuteRechts} stand=${stand} heute=${heute} zeile=${zeile} />`;
  } else {
    rechteSeite = html`<${EinstellungenRechts} module=${MODULE} />`;
  }

  return html`<div class="heft">
    <main class=${`blatt${ort.eintrag ? ' auf' : ''}`}>
      <section class="seite li" key=${seite}>
        ${daten.offline && html`<p class="off" role="status">${standText(daten.geladenAm, heute)}</p>`}
        ${seite === 'heute'
          ? html`<${HeuteLinks} stand=${stand} geladen=${!!daten.geladenAm || daten.offline} heute=${heute} profil=${profil} zeile=${zeile} />`
          : html`<${EinstellungenLinks} profil=${profil} aussehen=${look} aendern=${(a) => setLook({ ...look, ...a })} abmelden=${abmelden} />`}
      </section>
      <section class="seite re" ref=${rechts}>${rechteSeite}</section>
    </main>
    <nav class="rand" aria-label="Einstellungen und Module">
      <div class="oben">
        <button aria-label="Einstellungen" title="Einstellungen" aria-current=${seite === 'einstellungen' ? 'page' : null} onClick=${() => weg.gehe('einstellungen')}><${Symbol} n="regler" /><span>Einstellungen</span></button>
      </div>
      <div class="laschen">
        ${MODULE.map((m) => html`<button class="lasche" key=${m.id} style=${farbe(m.id)} aria-label=${m.name} title=${m.name} aria-current=${m.id === seite ? 'page' : null} onClick=${() => weg.gehe(m.id)}><${Symbol} n=${m.id} /><span>${m.name}</span></button>`)}
      </div>
      <button class="klapp" aria-label=${look.eng ? 'Namen zeigen' : 'Nur Symbole'} onClick=${() => setLook({ ...look, eng: !look.eng })}><${Symbol} n="weit" /><span>Schmaler</span></button>
    </nav>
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
      kiste.leeren();
      setProfil(null);
    };
    if (server.angemeldet) daten.starten();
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
  return html`<${Heft} key=${profil} profil=${profil} look=${look} setLook=${setLook} abmelden=${() => server.abmelden()} />`;
}

wurzel.className = aussehen.klassen(aussehen.lesen(server.profil));
render(html`<${App} />`, wurzel);
if ('serviceWorker' in navigator && isSecureContext) navigator.serviceWorker.register('sw.js').catch(() => {});
