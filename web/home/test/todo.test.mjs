import assert from 'node:assert/strict';
import test from 'node:test';
import { lesen, plusMonate, plusTage, wochentag } from '../js/logik/datum.js';
import { faelligLang, faelligText, heuteAufgaben, meinTag, offen, tage, uebersicht, vorschlaege } from '../js/logik/todo.js';

const heute = '2026-12-15';
const auf = (id, mehr = {}) => ({ id, liste: 'l1', titel: id, erledigt: false, faellig: '', erstellt_am: `2026-12-01T00:00:0${id.length}Z`, ...mehr });
const tag = (aufgabe, t = heute, um = '08:00') => ({ id: `e-${aufgabe}-${t}`, aufgabe, tag: t, hinzugefuegt: `${t}T${um}:00Z` });
const stand = (todo_aufgaben, todo_mein_tag = []) => ({ todo_aufgaben, todo_mein_tag, todo_listen: [{ id: 'l1', name: 'Haushalt' }] });

test('Tage lesen und rechnen', () => {
  assert.equal(lesen('2026-02-30'), null);
  assert.equal(lesen(''), null);
  assert.equal(lesen('2026-12-15 00:00:00Z'), '2026-12-15');
  assert.equal(plusTage('2026-12-31', 1), '2027-01-01');
  assert.equal(plusMonate('2026-12-31', 2), '2027-02-28');
  assert.equal(wochentag('2026-12-20'), 7);
});

test('Texte zur Fälligkeit wie in der App', () => {
  assert.equal(faelligText('2026-12-16', heute), 'Morgen');
  assert.equal(faelligText('2026-12-14', heute), 'Gestern');
  assert.equal(faelligText('2026-12-12', heute), 'Seit 3 Tagen');
  assert.equal(faelligLang('2026-12-15', heute), 'Heute, Di., 15.12.');
  assert.equal(faelligLang('2026-12-21', heute), 'Mo., 21.12.');
});

test('offene Aufgaben: mit Datum zuerst', () => {
  const l = offen([auf('a'), auf('bb', { faellig: '2026-12-20' }), auf('ccc', { faellig: '2026-12-16' }), auf('d', { erledigt: true }), auf('e', { liste: 'l2' })], 'l1');
  assert.deepEqual(l.map((a) => a.id), ['ccc', 'bb', 'a']);
});

test('Listen nach Reihenfolge, eigene und geteilte getrennt', () => {
  const u = uebersicht([{ id: 1, name: 'b', reihenfolge: 1 }, { id: 2, name: 'Z', reihenfolge: 0 }, { id: 3, name: 'a', reihenfolge: 1 }, { id: 4, name: 'g', geteilt: true }]);
  assert.deepEqual(u.meine.map((l) => l.id), [2, 3, 1]);
  assert.deepEqual(u.geteilt.map((l) => l.id), [4]);
});

test('Mein Tag gilt nur heute und nennt jede Aufgabe einmal', () => {
  const z = meinTag([tag('b', heute, '09:00'), tag('a'), tag('a', heute, '10:00'), tag('c', '2026-12-14'), tag('weg')], [auf('a'), auf('b'), auf('c')], heute);
  assert.deepEqual(z.map((x) => x.aufgabe.id), ['a', 'b']);
});

test('Vorschläge in der Reihenfolge der Gründe', () => {
  const v = vorschlaege([tag('gestern', '2026-12-14'), tag('drin')], [
    auf('gestern'), auf('meins', { zustaendig: 'Lukas' }), auf('heute', { faellig: heute }), auf('alt', { faellig: '2026-12-01' }),
    auf('drin', { faellig: heute }), auf('fremd', { zustaendig: 'Juliane' }), auf('fertig', { faellig: heute, erledigt: true }),
  ], heute, 'Lukas');
  assert.deepEqual(v.map((x) => [x.aufgabe.id, x.grund]), [['alt', 'Überfällig'], ['heute', 'Heute fällig'], ['meins', 'Dir zugewiesen'], ['gestern', 'Von gestern übrig']]);
});

test('Heute zeigt Mein Tag, sonst Vorschläge, sonst nichts', () => {
  const a = heuteAufgaben(stand([auf('a', { erledigt: true }), auf('b'), auf('alt', { faellig: '2026-12-01' })], [tag('a'), tag('b')]), heute, 'Lukas');
  assert.deepEqual([a.titel, a.stand, a.hinweis, a.zeilen.length], ['Wann es passt', '1 von 2', '„alt“ ist überfällig', 2]);
  const v = heuteAufgaben(stand([auf('alt', { faellig: '2026-12-01' })]), heute, 'Lukas');
  assert.deepEqual([v.titel, v.zeilen[0].unter], ['Passt heute etwas davon?', 'Überfällig · Haushalt']);
  assert.equal(heuteAufgaben(stand([auf('a')]), heute, 'Lukas'), null);
});

test('die nächsten Tage', () => {
  const t = tage([auf('a', { faellig: '2026-12-17' }), auf('b', { faellig: '2026-12-17', erledigt: true })], '2026-12-16', 3);
  assert.deepEqual(t.map((x) => [x.tag, x.aufgaben.length]), [['2026-12-16', 0], ['2026-12-17', 1], ['2026-12-18', 0]]);
});
