import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import test from 'node:test';
import { umschalten } from '../js/aufgaben.js';
import { Daten, neueId } from '../js/daten.js';
import { HeimserverFehler } from '../js/heimserver.js';

const S = 'todo_aufgaben';
const keineKiste = { lesen: async () => null, schreiben: async () => {}, leeren: async () => {} };

function aufbau(antworten = {}) {
  const gesendet = [];
  const server = {
    nutzer: { id: 'ich' },
    anfrage: async () => ({}),
    anlegen: async (s, felder) => (gesendet.push(['anlegen', felder]), { ...felder, collectionName: s }),
    aendern: async (s, id, felder) => (gesendet.push(['aendern', id, felder]), { ...d.satz(s, id), ...felder, collectionName: s }),
    loeschen: async (s, id) => { gesendet.push(['loeschen', id]); },
    ...antworten,
  };
  const d = new Daten(server, keineKiste);
  d.stand[S] = [{ id: 'a', titel: 'Alt', wichtig: false, faellig: '' }];
  return { d, gesendet };
}

test('Ids passen zu PocketBase', () => {
  for (let i = 0; i < 50; i++) assert.match(neueId(), /^[a-z0-9]{15}$/);
});

test('schickt nur geänderte Felder und zeigt sie sofort', async () => {
  const { d, gesendet } = aufbau();
  const p = d.aendern(S, 'a', { titel: 'Neu', wichtig: false });
  assert.equal(d.satz(S, 'a').titel, 'Neu');
  await p;
  assert.deepEqual(gesendet, [['aendern', 'a', { titel: 'Neu' }]]);
  assert.equal(d.unterwegs.size, 0);
});

test('lehnt der Heimserver ab, kommt nur das eigene Feld zurück', async () => {
  let nein;
  const { d } = aufbau({ aendern: () => new Promise((_, n) => { nein = n; }) });
  const p = d.aendern(S, 'a', { titel: 'Neu' });
  d.setzen(S, { ...d.satz(S, 'a'), wichtig: true });
  nein(new HeimserverFehler('nein', 400));
  await assert.rejects(p);
  assert.deepEqual([d.satz(S, 'a').titel, d.satz(S, 'a').wichtig], ['Alt', true]);
});

test('offline ändert nichts', async () => {
  const { d, gesendet } = aufbau();
  d.offline = true;
  await assert.rejects(d.loeschen(S, 'a'), { status: 0 });
  await assert.rejects(d.anlegen(S, { titel: 'x' }));
  assert.equal(d.stand[S].length, 1);
  assert.equal(gesendet.length, 0);
});

test('fremde Meldung überschreibt keine Änderung, die noch unterwegs ist', async () => {
  let ja;
  const { d } = aufbau({ aendern: () => new Promise((j) => { ja = j; }) });
  const p = d.aendern(S, 'a', { titel: 'Neu' });
  d.empfangen(S, 'update', { id: 'a', titel: 'Fremd' });
  assert.equal(d.satz(S, 'a').titel, 'Neu');
  ja({ id: 'a', titel: 'Neu', collectionName: S });
  await p;
  d.empfangen(S, 'update', { id: 'a', titel: 'Fremd' });
  assert.equal(d.satz(S, 'a').titel, 'Fremd');
  d.empfangen(S, 'delete', { id: 'a' });
  assert.equal(d.satz(S, 'a'), null);
  d.zuruecksetzen();
});

test('Änderungen am selben Eintrag gehen nacheinander hinaus', async () => {
  const offen = [];
  const { d } = aufbau({ aendern: (s, id, felder) => new Promise((j) => offen.push(() => j({ ...d.satz(s, id), ...felder, collectionName: s }))) });
  const alle = [d.aendern(S, 'a', { titel: 'Neu' }), d.aendern(S, 'a', { wichtig: true })];
  assert.equal(offen.length, 1);
  assert.equal(d.satz(S, 'a').wichtig, true);
  offen[0]();
  await alle[0];
  assert.equal(offen.length, 2);
  offen[1]();
  await alle[1];
  assert.deepEqual([d.satz(S, 'a').titel, d.satz(S, 'a').wichtig, d.schlange.size], ['Neu', true, 0]);
});

test('schon gelöscht ist auch gelöscht', async () => {
  const { d } = aufbau({ loeschen: async () => { throw new HeimserverFehler('weg', 404); } });
  await d.loeschen(S, 'a');
  assert.equal(d.satz(S, 'a'), null);
});

test('wiederkehrende Aufgabe abhaken und ganz zurücknehmen', async () => {
  const { d } = aufbau();
  d.stand[S] = [{ id: 'm', titel: 'Müll', faellig: '2026-12-15', erinnerung: '', schritte: [], erledigt: false, erledigt_am: '', wiederholung: { art: 'woche', tage: [2] } }];
  const r = await umschalten(d, 'm', new Date('2026-12-15T10:00:00Z'), '2026-12-15');
  assert.equal(r.text, 'Erledigt, wieder am Di., 22.12.');
  assert.equal(d.stand[S].length, 2);
  assert.equal(d.satz(S, 'm').faellig, '2026-12-22');
  await r.rueckgaengig();
  assert.equal(d.stand[S].length, 1);
  assert.equal(d.satz(S, 'm').faellig, '2026-12-15');
  d.zuruecksetzen();
});

test('der Vorrat für offline nennt jede Datei der Seite', () => {
  const wurzel = new URL('../', import.meta.url);
  const dateien = (ordner) => readdirSync(new URL(ordner, wurzel), { withFileTypes: true })
    .flatMap((e) => (e.isDirectory() ? dateien(`${ordner}${e.name}/`) : [`${ordner}${e.name}`]));
  const da = [...dateien('js/'), ...dateien('editor/'), ...dateien('schrift/'), 'style.css', 'icon.svg', 'manifest.webmanifest'].filter((d) => !d.includes('LICENSE'));
  const genannt = [...readFileSync(new URL('sw.js', wurzel), 'utf8').matchAll(/^ {2}'([^']+)',$/gm)].map((m) => m[1]).filter((d) => d !== './');
  assert.deepEqual(genannt.sort(), da.sort());
});

test('eine noch nicht eingerichtete Sammlung hält die übrigen nicht auf', async () => {
  const { d } = aufbau({ alle: async (s) => { if (s === 'pinnwand') throw new HeimserverFehler('fehlt', 404); return [{ id: s }]; } });
  await d.laden();
  assert.deepEqual([d.stand.pinnwand, d.stand.notizen[0].id, d.offline], [[], 'notizen', false]);
});
