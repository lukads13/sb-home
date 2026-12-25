// Dieselben Fälle wie NeuLogikTest.kt der App.
import assert from 'node:assert/strict';
import test from 'node:test';
import { verstehen } from '../js/logik/neu.js';

const heute = '2026-12-25';
for (const [text, titel, tag, zeit = null] of [
  ['Milch kaufen', 'Milch kaufen', null],
  ['morgen Milch kaufen', 'Milch kaufen', '2026-12-26'],
  ['Paket abholen heute', 'Paket abholen', heute],
  ['Zahnarzt am Montag', 'Zahnarzt', '2026-12-28'],
  ['Freitag Oma anrufen', 'Oma anrufen', '2027-01-01'],
  ['Raclette am 31.12.', 'Raclette', '2026-12-31'],
  ['Steuer 15.2.', 'Steuer', '2027-02-15'],
  ['Hochzeit 5.6.2027 in Graz', 'Hochzeit in Graz', '2027-06-05'],
  ['Zahnarzt morgen um 15 Uhr', 'Zahnarzt', '2026-12-26', '15:00'],
  ['Elternabend 18:30', 'Elternabend', null, '18:30'],
  ['Zahnarzt Mittwoch, 8.15 Uhr', 'Zahnarzt', '2026-12-30', '08:15'],
  ['Karte „Guten Morgen“ schreiben', 'Karte „Guten Morgen“ schreiben', null],
  ['Montagsmaler spielen', 'Montagsmaler spielen', null],
  ['Version 1.12.3 testen', 'Version 1.12.3 testen', null],
  ['99.99. kaufen', '99.99. kaufen', null],
  ['2.5 kg Mehl', '2.5 kg Mehl', null],
  ['Freitag', 'Freitag', '2027-01-01'],
]) {
  test(`versteht „${text}“`, () => {
    const n = verstehen(text, heute);
    assert.deepEqual([n.titel, n.tag, n.zeit], [titel, tag, zeit]);
  });
}
test('Uhrzeit bleibt bei Aufgaben im Titel, Links bleiben ganz', () => {
  assert.equal(verstehen('morgen anrufen um 15 Uhr', heute).titelMitZeit, 'Anrufen um 15 Uhr');
  assert.equal(verstehen('schau https://beispiel.at/a.', heute).url, 'https://beispiel.at/a');
});
