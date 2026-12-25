import assert from 'node:assert/strict';
import test from 'node:test';
import { einordnen } from '../js/logik/kalender.js';
import * as S from '../js/logik/suche.js';

const heute = '2026-12-25';
const jetzt = Date.parse('2026-12-25T12:00:00Z');
const leer = { todo_listen: [], todo_aufgaben: [], todo_mein_tag: [], notizen: [], labels: [], lese_eintraege: [], lese_notizen: [], pinnwand: [], sammlungen: [] };
const quelle = (teil, termine = []) => ({ stand: { ...leer, ...teil }, termine, heute, jetzt });
const treffer = (q, frage, modul, wie) => S.suchen(q, frage, wie).find((g) => g.modul === modul)?.treffer || [];

const listen = [{ id: 'h', name: 'Haushalt', geteilt: true, reihenfolge: 1 }, { id: 'e', name: 'Einkauf', reihenfolge: 2 }, { id: 'a', name: 'Aufgaben', reihenfolge: 0 }];
const aufgabe = (id, liste, titel, schritte = [], beschreibung = '', erledigt = false) => ({ id, liste, titel, beschreibung, erledigt, schritte: schritte.map((text) => ({ text })), erstellt_am: `2026-12-01T10:0${id}:00Z` });
const todo = quelle({ todo_listen: listen, todo_aufgaben: [
  aufgabe('0', 'h', 'Fahrradreifen flicken', ['Flickzeug kaufen']),
  aufgabe('1', 'a', 'Auto zum Service', ['Winterreifen wechseln lassen', 'Pickerl']),
  aufgabe('2', 'e', 'Schlauch 28 Zoll', [], 'Für den Reifen hinten, Ventil Presta', true),
  aufgabe('3', 'h', 'Müll rausstellen', ['Restmüll', 'Papier']),
] });

test('Aufgaben: Titel, Schritte und Beschreibung, eigene Listen zuerst, Erledigtes nur auf Wunsch', () => {
  assert.deepEqual(treffer(todo, '  REIFEN ', 'todo').map((t) => [t.id, t.text]), [['1', 'Schritt: Winterreifen wechseln lassen'], ['0', 'Haushalt']]);
  assert.equal(treffer(todo, 'reifen', 'todo', { alles: true }).find((t) => t.id === '2').text, 'Erledigt, Beschreibung: Für den Reifen hinten, Ventil Presta');
  assert.equal(treffer(todo, 'müll papier', 'todo')[0].text, 'Schritt: Papier');
  assert.deepEqual(S.suchen(todo, 'müll pickerl'), []);
  assert.deepEqual(S.suchen(todo, '   '), []);
});

test('Notizen: Titel zuerst, dann Text, Label und Quelle, nie Gelöschtes', () => {
  const am = '2026-12-25T11:00:00Z';
  const n = (id, f) => ({ id, titel: '', text: '', labels: [], geaendert_am: '2026-12-01T10:00:00Z', ...f });
  const q = quelle({ labels: [{ id: 'l1', name: 'Kleidung' }], notizen: [
    n('a', { titel: 'Größen', text: '| Marke | Größe |\n|---|---|\n| **Boss** | 33/32 |', labels: ['l1', 'fremd'] }),
    n('b', { titel: 'Boss anrufen', geaendert_am: am }), n('c', { text: 'Boss im Archiv', archiviert_am: am }), n('d', { titel: 'Boss', geloescht_am: am }),
    n('e', { titel: 'Artikel', quelle_url: 'https://boss.example/x', geaendert_am: '2026-11-01T10:00:00Z' }),
  ] });
  assert.deepEqual(treffer(q, 'boss', 'notizen').map((t) => [t.id, t.text]), [['b', ''], ['a', 'Boss, 33/32'], ['e', 'Quelle: https://boss.example/x']]);
  assert.equal(treffer(q, 'archiv', 'notizen', { alles: true })[0].id, 'c');
  assert.equal(treffer(q, 'größen kleid', 'notizen')[0].text, 'Label: Kleidung');
});

test('Ausschnitt rund um das Wort', () => {
  const a = S.ausschnitt(`${'x'.repeat(200)} ziel ${'y'.repeat(200)}`, 'ziel');
  assert.ok(a.includes('ziel') && a.startsWith('… ') && a.endsWith(' …') && a.length < 110);
  assert.equal(S.ausschnitt('kurz und\nknapp', 'knapp'), 'kurz und knapp');
});

const termin = (id, tag, titel = 'Turnen', serie = '') => einordnen({ id, serie, titel, ort: 'Turnsaal', beschreibung: '', ganztags: false, beginn: new Date(`${tag}T18:00`).toISOString(), ende: new Date(`${tag}T19:00`).toISOString(), erinnerungen: [] }, 'k');
const termine = [termin('t_1', '2026-12-18', 'Turnen', 't'), termin('t_3', '2027-01-08', 'Turnen', 't'), termin('t_2', '2027-01-01', 'Turnen', 't'), termin('alt', '2026-12-22', 'Zahnarzt'), termin('heute', heute, 'Oma')];

test('Termine: Serien nur einmal, Kommendes zuerst, sucht auch im Ort', () => {
  assert.deepEqual(S.jeTermin(termine, heute).map((t) => t.id), ['heute', 't_2', 'alt']);
  const t = treffer(quelle({}, termine), 'turnsaal turnen', 'kalender');
  assert.deepEqual(t.map((x) => [x.eintrag, x.text]), [['s:t', 'Freitag, 1. Januar 2027, 18:00']]);
  assert.equal(treffer(quelle({}, termine), 'oma', 'kalender')[0].text, 'Heute, 18:00');
});

test('Pinnwand: Neuestes zuerst, nichts doppelt, Unsichtbares und Erledigtes fehlt', () => {
  const pin = (modul, eintrag, angelegt) => ({ modul, eintrag, angelegt });
  const q = quelle({ ...todo.stand, notizen: [{ id: 'n', titel: 'WLAN', text: 'Router im Flur' }], lese_eintraege: [{ id: 'b', titel: 'Brot', url: 'https://x.example' }], pinnwand: [
    pin('notizen', 'n', '1'), pin('todo', '0', '3'), pin('todo', '2', '4'), pin('notizen', 'n', '2'), pin('notizen', 'privat von Juliane', '5'),
    pin('kalender', 's:t', '6'), pin('kalender', 's:alt', '7'), pin('kalender', 'l:nur am Handy', '8'), pin('leseliste', 'b', '0'), pin('fotos', 'x', '9'),
  ] }, termine);
  assert.deepEqual(S.zettel(q).map((z) => [z.modul, z.titel, z.tage]), [['kalender', 'Turnen', 7], ['todo', 'Fahrradreifen flicken', undefined], ['notizen', 'WLAN', undefined], ['bib', 'Brot', undefined]]);
  assert.deepEqual([0, 1, 2].map(S.tageText), ['Heute ist es so weit', 'Tag bis', 'Tage bis']);
});

test('Irgendwann: offen, ohne Tag, nicht in Mein Tag, Wichtiges zuerst', () => {
  const a = (id, f) => ({ id, erstellt_am: `2026-12-0${id}`, ...f });
  const stand = { ...leer, todo_aufgaben: [a('1'), a('2'), a('3', { faellig: heute }), a('4', { erledigt: true }), a('5'), a('6', { wichtig: true, erstellt_am: '2025' })], todo_mein_tag: [{ aufgabe: '5', tag: heute }, { aufgabe: '2', tag: '2026-12-24' }] };
  assert.deepEqual(S.irgendwann(stand, heute).map((x) => x.id), ['6', '2', '1']);
});

test('Sammlung: dieselbe Frage ist dieselbe Sammlung, Herausgenommenes fehlt', () => {
  const s = S.neueSammlung('  kekse  Backen ', jetzt);
  assert.deepEqual([s.name, s.frage, s.geteilt, s.aus], ['Kekse  Backen', 'kekse backen', false, []]);
  assert.equal(S.vorhanden([s], ' KEKSE backen'), s);
  assert.equal(S.vorhanden([s], 'kekse'), undefined);
  assert.deepEqual(treffer(todo, 'reifen', 'todo', { ohne: ['todo/1'] }).map((t) => t.id), ['0']);
  assert.deepEqual([0, 1, 4].map(S.sammelText), ['Gerade passt nichts', '1 Eintrag', '4 Einträge']);
});
