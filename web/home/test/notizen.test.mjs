// Dieselben Fälle wie NotizLogikTest.kt der App
import assert from 'node:assert/strict';
import test from 'node:test';
import * as l from '../js/logik/notizen.js';

const jetzt = new Date('2026-12-23T12:00:00').getTime();
const in_ = (tage) => new Date(jetzt + tage * 86400000).toISOString();
const vor = (tage) => in_(-tage);
const ids = (liste) => liste.map((n) => n.id);

test('ein Merker liegt nach Ablauf im Archiv und bleibt, wenn man ihn hervorholt', () => {
  const n = { id: 'a', ...l.merker(true, jetzt) };
  assert.equal(l.ort(n, jetzt + 6 * 86400000), 'uebersicht');
  assert.equal(l.ort(n, jetzt + 7 * 86400000), 'archiv');
  assert.equal(l.ort({ ...n, ...l.hervorholen() }, jetzt + 8 * 86400000), 'uebersicht');
  assert.equal({ ...n, ...l.anheften(true) }.merker_bis, '');
  assert.equal({ ...n, ...l.anheften(false) }.merker_bis, n.merker_bis);
  assert.equal({ ...n, ...l.nachschlagen(true) }.merker_bis, '');
  assert.equal(l.merker(true, jetzt).nachschlagen, false);
});

test('Übersicht trennt Nachschlagen und sortiert', () => {
  const alle = [
    { id: 'alt', geaendert_am: vor(5) },
    { id: 'neu', geaendert_am: vor(1) },
    { id: 'fest', geaendert_am: vor(9), angeheftet: true },
    { id: 'merker2', merker_bis: in_(5) },
    { id: 'merker1', merker_bis: in_(2) },
    { id: 'abgelaufen', merker_bis: vor(1) },
    { id: 'masse', nachschlagen: true },
    { id: 'archiv', archiviert_am: vor(2) },
    { id: 'weg', geloescht_am: vor(1) },
  ];
  assert.deepEqual(ids(l.uebersicht(alle, false, jetzt)), ['merker1', 'merker2', 'fest', 'neu', 'alt']);
  assert.deepEqual(ids(l.uebersicht(alle, true, jetzt)), ['masse']);
  assert.deepEqual(ids(l.archiv(alle, jetzt)), ['abgelaufen', 'archiv']);
});

test('Papierkorb zeigt nur Eigenes, Geteiltes und zuletzt Notiertes stimmen', () => {
  const weg = [{ id: 'a', besitzer: 'ich', geloescht_am: vor(0) }, { id: 'b', besitzer: 'du', geteilt: true, geloescht_am: vor(0) }];
  assert.deepEqual(ids(l.papierkorb(weg, 'ich', jetzt)), ['a']);
  const alle = [
    { id: '1', geteilt: true, geaendert_am: vor(3) },
    { id: '2', geteilt: true, nachschlagen: true, geaendert_am: vor(2) },
    { id: '3', geaendert_am: vor(1) },
    { id: '4', geteilt: true, geaendert_am: vor(0), archiviert_am: vor(0) },
  ];
  assert.deepEqual(ids(l.geteilt(alle, jetzt)), ['1', '2']);
  assert.equal(l.zuletzt(alle, jetzt).id, '3');
  assert.equal(l.zuletzt([], jetzt), null);
});

test('Texte zu Zeiten und zum Teilen', () => {
  assert.equal(l.merkerText(in_(7), jetzt), 'noch 7 Tage');
  assert.equal(l.merkerText(in_(1), jetzt), 'noch bis morgen');
  assert.equal(l.merkerText(new Date(jetzt + 60000), jetzt), 'noch heute');
  assert.equal(l.papierkorbText(vor(0), jetzt), 'verschwindet in 30 Tagen');
  assert.equal(l.papierkorbText(vor(29), jetzt), 'verschwindet morgen');
  assert.equal(l.datumText(vor(0), jetzt), '12:00');
  assert.equal(l.datumText(vor(1), jetzt), 'gestern');
  assert.equal(l.datumText(vor(3), jetzt), '20. Dez.');
  assert.equal(l.datumText('2025-06-01T12:00:00', jetzt), '1. Juni 2025');
  assert.equal(l.datumText('', jetzt), '');
  assert.equal(l.teilText({ besitzer: 'ich' }, 'ich', 'Juliane'), null);
  assert.equal(l.teilText({ besitzer: 'ich', geteilt: true }, 'ich', 'Juliane'), 'Geteilt mit Juliane');
  assert.equal(l.teilText({ besitzer: 'du', geteilt: true }, 'ich', 'Lukas'), 'Von Lukas');
});

test('Titel und Vorschau ohne Markdown', () => {
  const n = { text: '## Einkauf\n\n- [ ] **Milch**\n- [x] ~~Brot~~\n\n&nbsp;\n\n[Seite](https://a.at/b) und <u>mehr</u>' };
  assert.equal(l.anzeigeTitel(n), 'Einkauf');
  assert.equal(l.vorschau(n), 'Milch · Brot · Seite und mehr');
  assert.equal(l.hakenStand(n.text), '1 von 2');
  assert.equal(l.hakenStand('nur Text'), null);
  assert.equal(l.anzeigeTitel({}), 'Leere Notiz');
});

test('Zeilen lesen Tabellen und Sonderzeichen', () => {
  assert.deepEqual(l.zeilen('| Marke | Größe |\n| ----- | :---: |\n| **Boss** | 33/32 |\n\n---'), ['Marke, Größe', 'Boss, 33/32']);
  assert.deepEqual(l.zeilen('snake\\_case a\\*b x &amp; &lt;'), ['snake_case a*b x & <']);
  assert.deepEqual(l.zeilen('C++ und D++, 2 * 3 * 4'), ['C++ und D++, 2 * 3 * 4']);
  assert.deepEqual(l.zeilen('++***alles** auf* einmal++'), ['alles auf einmal']);
  assert.deepEqual(l.zeilen('  1. [x] erledigt'), ['erledigt']);
});

test('Labels', () => {
  const labels = [{ id: 'b', name: 'Zimmer' }, { id: 'a', name: 'Ärzte' }];
  assert.deepEqual(ids(l.sortiert(labels)), ['a', 'b']);
  assert.equal(l.mitName(labels, ' zimmer').id, 'b');
  assert.deepEqual(l.umgeschaltet({ labels: ['a'] }, 'b'), ['a', 'b']);
  assert.deepEqual(l.umgeschaltet({ labels: ['a'] }, 'a'), []);
  assert.deepEqual(ids(l.benutzt(labels, [{ labels: ['b', 'weg'] }, { labels: null }])), ['b']);
});
