import assert from 'node:assert/strict';
import test from 'node:test';
import { Kalender } from '../js/kalender.js';
import * as L from '../js/logik/kalender.js';

const T = '2026-12-25';
const t = (id, von, bis, mehr) => L.einordnen({ id, titel: id, ganztags: false, beginn: new Date(`${T}T${von}`).toISOString(), ende: new Date(bis.includes('T') ? bis : `${T}T${bis}`).toISOString(), ...mehr }, 'k');
const ganz = (id, beginn, ende) => L.einordnen({ id, titel: id, ganztags: true, beginn, ende }, 'k');
const jetzt = (zeit) => new Date(`${T}T${zeit}`).getTime();

test('ganztägig bis zum letzten Tag, Ende um Mitternacht zählt nicht zum Folgetag', () => {
  assert.equal(ganz('a', T, '2026-12-28').tagBis, '2026-12-27');
  assert.equal(ganz('a', T, T).tagBis, T);
  assert.equal(t('a', '20:00', '2026-12-26T00:00').tagBis, T);
  assert.equal(t('a', '20:00', '2026-12-26T00:01').tagBis, '2026-12-26');
  assert.equal(t('a', '20:00', '20:00').tagBis, T);
});

test('überschneidende Termine bekommen Spalten, getrennte die volle Breite', () => {
  const p = L.platzieren([t('a', '10:00', '12:00'), t('b', '10:30', '11:00'), t('c', '11:00', '11:30'), t('d', '13:00', '13:05'), ganz('g', T, '2026-12-26')], T);
  assert.deepEqual(p.map((x) => [x.termin.id, x.spalte, x.spalten]), [['a', 0, 2], ['b', 1, 2], ['c', 1, 2], ['d', 0, 1]]);
  assert.equal(p[3].bis - p[3].von, 20);
});

test('die Woche zeigt frühe und späte Stunden nur bei Bedarf', () => {
  assert.deepEqual(L.stunden([t('a', '10:00', '11:00')], [T]), { von: 7, bis: 22 });
  assert.deepEqual(L.stunden([t('a', '05:30', '06:00'), t('b', '23:00', '23:30')], [T]), { von: 5, bis: 24 });
  assert.deepEqual(L.stunden([t('a', '22:30', '2026-12-26T01:00')], [T, '2026-12-26']), { von: 7, bis: 24 });
});

test('Kalenderwoche, Woche und Monatsraster', () => {
  assert.deepEqual(['2026-12-25', '2027-01-03', '2027-01-04', '2024-12-30', '2026-01-01'].map(L.kw), [52, 53, 1, 1, 1]);
  assert.equal(L.wochenTitel(T), 'Woche 52, 21. bis 27. Dezember');
  assert.equal(L.wochenTitel('2026-12-31'), 'Woche 53, 28. Dezember bis 3. Januar');
  const m = L.monatsTage('2026-12-25');
  assert.deepEqual([m[0], m.at(-1), m.length], ['2026-11-30', '2027-01-03', 35]);
  assert.equal(L.monatsTage('2027-02-10').length, 28);
  assert.deepEqual(L.monateVon('2026-11-30', '2027-01-03'), ['2026-11', '2026-12', '2027-01']);
});

test('Zeitangaben', () => {
  assert.equal(L.zeitspanne(t('a', '18:00', '19:30')), '18:00 bis 19:30');
  assert.equal(L.zeitspanne(t('a', '22:00', '2026-12-26T01:00')), '22:00 bis Sa, 26.12., 01:00');
  assert.equal(L.zeitspanne(ganz('a', T, '2026-12-26')), 'ganztägig');
  assert.equal(L.zeitspanne(ganz('a', T, '2026-12-28')), 'ganztägig bis So, 27.12.');
  const nacht = t('a', '22:00', '2026-12-26T01:00');
  assert.deepEqual([L.zeitAm(nacht, T), L.zeitAm(nacht, '2026-12-26')], ['22:00', 'bis 01:00']);
  assert.deepEqual([0, 1, 30, 60, 120, 1440, 2880].map(L.erinnerungText), ['Zum Beginn', '1 Minute vorher', '30 Minuten vorher', '1 Stunde vorher', '2 Stunden vorher', '1 Tag vorher', '2 Tage vorher']);
});

test('Stand des Tages', () => {
  const alle = [t('Zahnarzt', '14:30', '15:30'), ganz('Fest', T, '2026-12-26')];
  const kurz = (z, l = alle) => { const s = L.stand(l, T, jetzt(z)); return [s.gross, s.klein]; };
  assert.deepEqual(kurz('10:20'), ['Frei bis 14:30', 'noch 4 Stunden']);
  assert.deepEqual(kurz('14:00'), ['Frei bis 14:30', 'noch 30 Minuten']);
  assert.deepEqual(kurz('15:00'), ['Zahnarzt', 'bis 15:30']);
  assert.deepEqual(kurz('16:00'), ['Ab jetzt frei', 'keine Termine mehr']);
  assert.deepEqual(kurz('16:00', [ganz('Fest', T, '2026-12-26')]), ['Heute frei', 'keine Termine']);
});

test('Beschreibungen aus Google werden Text', () => {
  assert.equal(L.reinText('Karte <b>mit</b><br>a &lt;b&gt; &amp;lt; &#39;x&#39;<ul><li>eins</li><li>zwei</li></ul>'), "Karte mit\na <b> &lt; 'x'• eins\n• zwei");
  assert.equal(L.reinText('Frau M&uuml;ller &Ouml;l'), 'Frau Müller Öl');
  assert.equal(L.reinText(' 3 < 4 & 5 > 2 '), '3 < 4 & 5 > 2');
});

test('Schrift auf Terminfarben ist lesbar', () => {
  assert.equal(L.schriftAuf('#0b8043'), '#fff');
  assert.equal(L.schriftAuf('#f6bf26'), '#231a45');
  assert.equal(L.schriftAuf('url(x)'), null);
});

function aufbau(antwort) {
  const wege = [];
  const speicher = { d: {}, getItem(k) { return this.d[k] ?? null; }, setItem(k, v) { this.d[k] = v; } };
  const liste = { eingerichtet: true, bekannt: true, verbunden: true, kalender: [{ id: 'a', farbe: '#111111', sichtbar: true }, { id: 'b', farbe: '#222222', sichtbar: false }] };
  const daten = { offline: false, melden() {}, pruefen() { this.geprueft = true; }, server: { nutzer: { id: 'ich' }, anfrage: async (pfad) => {
    wege.push(pfad);
    if (antwort) { const r = await antwort(pfad); if (r) return r; }
    return pfad.endsWith('liste') ? liste : { termine: [{ id: 'x', titel: 'X', ganztags: true, beginn: '2026-12-31', ende: '2027-01-02', farbe: '' }] };
  } } };
  return { wege, daten, liste, k: new Kalender(daten, { lesen: async () => null, schreiben: async () => {} }, speicher) };
}

test('lädt nur gezeigte Kalender, nichts doppelt, und jeden Termin einmal', async () => {
  const { k, wege } = aufbau();
  await Promise.all([k.brauchen('2026-12-31', '2027-01-01'), k.brauchen('2026-12-31', '2027-01-01')]);
  assert.equal(wege.length, 3);
  assert.deepEqual(k.termine().map((x) => [x.id, x.farbe]), [['x', '#111111']]);
  await k.brauchen('2026-12-31', '2027-01-01');
  assert.equal(wege.length, 3);
  k.sichtbarSetzen('b', true);
  assert.equal(k.da('2026-12-31', '2026-12-31'), false);
  await k.brauchen('2026-12-31', '2026-12-31');
  assert.equal(k.termine().length, 2);
});

test('hat Google die Anmeldung beendet, verschwinden die Termine', async () => {
  let ende = false;
  const { k, liste } = aufbau((pfad) => {
    if (!ende) return null;
    if (pfad.endsWith('liste')) return { ...liste, verbunden: false, kalender: [] };
    throw Object.assign(new Error('weg'), { status: 428 });
  });
  await k.brauchen(T, T);
  ende = true;
  await k.brauchen('2026-11-01', '2026-11-01');
  assert.deepEqual([k.verbunden, k.termine().length], [false, 0]);
});

test('ist Google weg, bleibt der letzte Stand; ist der Heimserver weg, prüft er die Verbindung', async () => {
  let status = null;
  const { k, daten } = aufbau(() => { if (status !== null) throw Object.assign(new Error('nicht da'), { status }); });
  await k.brauchen(T, T);
  status = 424;
  await k.brauchen('2026-11-01', '2026-11-01');
  assert.deepEqual([k.fehler, k.termine().length], ['nicht da', 1]);
  status = 0;
  await k.brauchen('2026-10-01', '2026-10-01');
  assert.equal(daten.geprueft, true);
});
