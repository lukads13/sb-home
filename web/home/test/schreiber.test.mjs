import assert from 'node:assert/strict';
import test from 'node:test';
import { Daten } from '../js/daten.js';
import { HeimserverFehler } from '../js/heimserver.js';
import { Schreiber } from '../js/schreiber.js';

const S = 'notizen';
const keineKiste = { lesen: async () => null, schreiben: async () => {}, leeren: async () => {} };

/** Wie localStorage: Schlüssel sind Eigenschaften, die Methoden nicht aufzählbar. */
function speicher() {
  const s = {};
  for (const [n, f] of Object.entries({ getItem: (k) => s[k] ?? null, setItem: (k, v) => { s[k] = v; }, removeItem: (k) => { delete s[k]; } })) Object.defineProperty(s, n, { value: f });
  return s;
}

function aufbau(antworten = {}, ablage = speicher()) {
  const gesendet = [];
  const server = {
    nutzer: { id: 'ich' },
    anfrage: async () => ({}),
    alle: async () => [],
    anlegen: async (s, f) => (gesendet.push(['anlegen', f]), { ...f, fassung: 1, collectionName: s }),
    aendern: async (s, id, f) => (gesendet.push(['aendern', id, f]), { ...d.satz(s, id), ...f, fassung: d.satz(s, id).fassung + 1, collectionName: s }),
    loeschen: async (s, id) => { gesendet.push(['loeschen', id]); },
    ...antworten,
  };
  const d = new Daten(server, keineKiste);
  d.stand[S] = [{ id: 'a', titel: 'Plan', text: 'alt', fassung: 3, besitzer: 'ich' }];
  d.frisch = true;
  const s = new Schreiber(d, ablage);
  return { d, s, gesendet, ablage };
}
const aufraeumen = ({ d, s }) => { s.zuruecksetzen(); d.zuruecksetzen(); };

test('speichert Titel und Text mit der Fassung, von der sie ausgingen', async () => {
  const x = aufbau();
  const e = x.s.holen('a');
  e.offen = true;
  x.s.getippt(e, 'Plan', 'neu');
  assert.equal(Object.keys(x.ablage).length, 1);
  await x.s.sichern(e);
  const [art, id, f] = x.gesendet[0];
  assert.deepEqual([art, id, f.text, f.basis, f.titel, !!f.geraet], ['aendern', 'a', 'neu', 3, undefined, true]);
  assert.equal(e.basis, 4);
  assert.equal(Object.keys(x.ablage).length, 0);
  aufraeumen(x);
});

test('was beim Speichern weitergetippt wurde, geht danach auch hinaus', async () => {
  const x = aufbau();
  const e = x.s.holen('a');
  e.offen = true;
  x.s.getippt(e, 'Plan', 'eins');
  const p = x.s.sichern(e);
  x.s.getippt(e, 'Plan', 'eins zwei');
  await p;
  assert.equal(e.text, 'eins zwei');
  assert.equal(e.wartet, true);
  await x.s.sichern(e);
  assert.deepEqual(x.gesendet.map((g) => [g[2].text, g[2].basis]), [['eins', 3], ['eins zwei', 4]]);
  aufraeumen(x);
});

test('Text von einem anderen Gerät kommt in den Editor, aber nie über Getipptes', () => {
  const x = aufbau();
  const e = x.s.holen('a');
  let geladen = 0;
  e.aufLadung = () => geladen++;
  x.d.empfangen(S, 'update', { id: 'a', titel: 'Plan', text: 'vom Handy', fassung: 4 });
  assert.deepEqual([e.text, e.basis, geladen], ['vom Handy', 4, 1]);
  x.s.getippt(e, 'Plan', 'hier getippt');
  x.d.empfangen(S, 'update', { id: 'a', titel: 'Plan', text: 'noch einmal', fassung: 5 });
  assert.deepEqual([e.text, e.basis, geladen], ['hier getippt', 4, 1]);
  aufraeumen(x);
});

test('offline bleibt der Text als Entwurf und geht nach dem Neuladen hinaus', async () => {
  const x = aufbau();
  x.d.offline = true;
  const e = x.s.neu({ titel: 'Idee' });
  x.s.getippt(e, 'Idee', 'unterwegs');
  await x.s.sichern(e);
  assert.equal(x.gesendet.length, 0);
  aufraeumen(x);

  const y = aufbau({}, x.ablage);
  y.d.frisch = false;
  y.s.starten();
  assert.equal(y.gesendet.length, 0);
  y.d.frisch = true;
  y.d.melden();
  await new Promise((r) => setTimeout(r));
  assert.deepEqual([y.gesendet.length, y.gesendet[0][0], y.gesendet[0][1].id, y.gesendet[0][1].text], [1, 'anlegen', e.id, 'unterwegs']);
  assert.equal(Object.keys(y.ablage).length, 0);
  aufraeumen(y);
});

test('woanders gelöscht: der eigene Text lebt als eigene private Notiz weiter', async () => {
  const x = aufbau();
  const e = x.s.holen('a');
  let umgezogen = null;
  e.aufUmzug = (id) => { umgezogen = id; };
  x.s.getippt(e, 'Plan', 'wichtig');
  x.d.empfangen(S, 'delete', { id: 'a' });
  await x.s.sichern(e);
  const f = x.gesendet[0][1];
  assert.deepEqual([x.gesendet[0][0], f.titel, f.text, f.geteilt, f.id === umgezogen, f.id !== 'a'], ['anlegen', 'Plan (andere Fassung)', 'wichtig', false, true, true]);
  await new Promise((r) => setTimeout(r));
  assert.deepEqual([e.wartet, x.gesendet.length], [false, 1]);
  aufraeumen(x);
});

test('lehnt der Heimserver ab, bleibt der Text und es gibt keine Endlosschleife', async () => {
  let n = 0;
  const x = aufbau({ aendern: async () => { n++; throw new HeimserverFehler('nein', 400); } });
  const e = x.s.holen('a');
  x.s.getippt(e, 'Plan', 'neu');
  await x.s.sichern(e);
  for (let i = 0; i < 5; i++) x.d.melden();
  await new Promise((r) => setTimeout(r, 5));
  assert.ok(n <= 2, `${n} Versuche`);
  assert.equal(e.text, 'neu');
  assert.equal(Object.keys(x.ablage).length, 1);
  aufraeumen(x);
});

test('neu und wieder geleert hinterlässt nichts', async () => {
  const x = aufbau();
  const e = x.s.neu();
  x.s.getippt(e, '', 'x');
  await x.s.sichern(e);
  x.s.getippt(e, '', '');
  await x.s.schliessen(e);
  assert.deepEqual(x.gesendet.map((g) => g[0]), ['anlegen', 'loeschen']);
  assert.equal(x.s.entwuerfe.size, 0);
  aufraeumen(x);
});
