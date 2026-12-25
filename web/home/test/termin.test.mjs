import assert from 'node:assert/strict';
import test from 'node:test';
import { einordnen } from '../js/logik/kalender.js';
import * as T from '../js/logik/termin.js';

const T1 = '2026-12-25';
const iso = (s) => new Date(s).toISOString();
const roh = { id: 'a', titel: 'Zahnarzt', ganztags: false, beginn: iso(`${T1}T10:00`), ende: iso(`${T1}T11:30`), ort: 'Hauptplatz', beschreibung: 'a<br>b', erinnerungen: [30], eigeneErinnerung: false };
const t = einordnen(roh, 'k');

test('Vorschlag: gewählte Stunde, sonst nächste volle, sonst 9 Uhr', () => {
  const jetzt = new Date(`${T1}T14:20`);
  const kurz = (...a) => { const e = T.neu(...a); return [e.beginn, e.ende]; };
  assert.deepEqual(kurz(T1, T1, jetzt), [`${T1}T15:00`, `${T1}T16:00`]);
  assert.deepEqual(kurz('2026-12-26', T1, jetzt), ['2026-12-26T09:00', '2026-12-26T10:00']);
  assert.deepEqual(kurz(T1, T1, jetzt, 23), [`${T1}T23:00`, '2026-12-26T00:00']);
  assert.equal(kurz(T1, T1, new Date(`${T1}T23:10`))[0], `${T1}T09:00`);
});

test('das Ende rückt mit, auch über Tage', () => {
  const e = T.aus(t);
  assert.deepEqual([e.beginn, e.ende], [`${T1}T10:00`, `${T1}T11:30`]);
  assert.equal(T.mitBeginn(e, `${T1}T23:00`).ende, '2026-12-26T00:30');
  const g = { ...e, ganztags: true, beginn: `${T1}T00:00`, ende: '2026-12-27T00:00' };
  assert.equal(T.mitBeginn(g, '2027-01-01').ende, '2027-01-03T00:00');
});

test('Erkanntes aus dem Titel', () => {
  const e = T.neu(T1, T1, new Date(`${T1}T14:20`));
  assert.equal(T.mitErkanntem(e, { tag: '2026-12-28', zeit: '15:00' }).beginn, '2026-12-28T15:00');
  assert.equal(T.mitErkanntem(e, { tag: '2026-12-28', zeit: null }).ende, '2026-12-28T16:00');
});

test('Ganztägig hin und zurück', () => {
  const e = T.mitGanztags(T.aus(t), true);
  assert.deepEqual(T.felder(e, T.aus(t)), { ganztags: true, beginn: T1, ende: '2026-12-26' });
  assert.equal(T.mitGanztags(e, false).beginn, `${T1}T09:00`);
});

test('schickt nur Geändertes, Rückgängig bringt genau das zurück', () => {
  const alt = T.aus(t);
  assert.deepEqual(T.felder(alt, alt), {});
  const neu = T.felder({ ...alt, titel: ' Kontrolle ', beschreibung: 'c', erinnerung: 60 }, alt);
  assert.deepEqual(neu, { titel: 'Kontrolle', beschreibung: 'c', erinnerung: 60 });
  assert.deepEqual(T.zurueck(t, neu), { titel: 'Zahnarzt', beschreibung: 'a<br>b', erinnerung: 'ueblich' });
  const zeit = T.zurueck(t, T.felder(T.mitGanztags(alt, true), alt));
  assert.deepEqual([zeit.ganztags, zeit.beginn, zeit.ende, 'titel' in zeit], [false, roh.beginn, roh.ende, false]);
});

test('Erinnerungen: übliche, keine, eigene, mehrere', () => {
  const e = (erinnerungen, eigeneErinnerung) => T.aus({ ...t, erinnerungen, eigeneErinnerung }).erinnerung;
  assert.deepEqual([e([30], false), e([], true), e([45], true), e([10, 60], true)], ['ueblich', 'keine', 45, 'bleibt']);
});

test('Fehler im Formular', () => {
  const e = T.aus(t);
  assert.match(T.fehler({ ...e, titel: ' ' }), /Titel/);
  assert.match(T.fehler({ ...e, ende: e.beginn }), /Ende/);
  assert.match(T.fehler({ ...e, ganztags: true, ende: '2026-12-24T00:00' }), /letzte Tag/);
  assert.equal(T.fehler(e), null);
});
