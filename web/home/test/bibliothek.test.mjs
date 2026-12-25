import { test } from 'node:test';
import assert from 'node:assert/strict';
import * as L from '../js/logik/bibliothek.js';

const e = (felder) => ({ id: 'x', url: 'https://a.de/1', titel: '', seite: 'a.de', art: 'Artikel', kategorie: '', status: 'Neu', wiedervorlage: '', gespeichert: '', ...felder });

test('Videos erkennen an der Adresse', () => {
  assert.ok(L.istVideo('https://www.youtube.com/watch?v=4BOTvaRaDjI'));
  assert.ok(L.istVideo('https://youtu.be/4BOTvaRaDjI'));
  assert.ok(L.istVideo('https://www.ted.com/talks/brene_brown'));
  assert.ok(L.istVideo('https://www.instagram.com/reel/abc/'));
  assert.ok(!L.istVideo('https://www.instagram.com/p/abc/'));
  assert.ok(!L.istVideo('https://www.ted.com/about'));
  assert.ok(!L.istVideo('https://www.heise.de/artikel'));
});

test('Status wird je Bereich umgerechnet', () => {
  assert.equal(L.anzeigeStatus(e({ art: 'Video', status: 'Gelesen' })), 'Gesehen');
  assert.equal(L.anzeigeStatus(e({ art: 'Video', status: 'Wiedervorlage' })), 'Neu');
  assert.equal(L.anzeigeStatus(e({ status: 'Angefangen' })), 'Neu');
  assert.equal(L.anzeigeStatus(e({ status: 'Gesehen' })), 'Gelesen');
  assert.equal(L.anzeigeStatus(e({ status: 'Weiterverwenden' })), 'Weiterverwenden');
});

test('Verschieben ändert Art und Status', () => {
  assert.deepEqual(L.verschieben(e({ status: 'Gelesen' }), 'Videos'), { art: 'Video', status: 'Gesehen', wiedervorlage: '' });
  assert.deepEqual(L.verschieben(e({ art: 'Video', status: 'Angefangen' }), 'Lesen'), { art: 'Artikel', status: 'Neu', wiedervorlage: '' });
  assert.deepEqual(L.verschieben(e({}), 'Lesen'), {});
});

test('Öffnen macht neue Videos zu Angefangen', () => {
  assert.deepEqual(L.beimOeffnen(e({ art: 'Video' })), { status: 'Angefangen' });
  assert.equal(L.beimOeffnen(e({ art: 'Video', status: 'Gesehen' })), null);
  assert.equal(L.beimOeffnen(e({})), null);
});

test('Wiedervorlage bekommt einen Tag, andere Status nicht', () => {
  assert.equal(L.wiedervorlageAm(new Date(2026, 11, 30), 7), '2027-01-06');
  assert.deepEqual(L.statusFelder('Wiedervorlage', '2026-12-26'), { status: 'Wiedervorlage', wiedervorlage: '2026-12-26 00:00:00.000Z' });
  assert.deepEqual(L.statusFelder('Gelesen', '2026-12-26'), { status: 'Gelesen', wiedervorlage: '' });
});

test('Neuer Eintrag: Bereich und Kategorie aus der Adresse, Titel leer', () => {
  const n = L.neuerEintrag('https://www.chefkoch.de/rezepte/brot', 'u1', new Date('2026-12-19T10:00:00Z'));
  assert.equal(n.art, 'Artikel');
  assert.equal(n.kategorie, 'Kochen & Brot');
  assert.equal(n.seite, 'chefkoch.de');
  assert.equal(n.titel, '');
  assert.equal(n.besitzer, 'u1');
  assert.equal(n.gespeichert, '2026-12-19 10:00:00.000Z');
  assert.match(n.id, /^[a-z0-9]{15}$/);
  assert.equal(L.neuerEintrag('https://youtu.be/4BOTvaRaDjI', 'u1').art, 'Video');
});

test('Adresse aus eingefügtem Text', () => {
  assert.equal(L.urlAusText('Schau mal https://a.de/x). danke'), 'https://a.de/x');
  assert.equal(L.urlAusText('kein link'), null);
});

test('Filtern nach Bereich, Reiter und Kategorie, neueste zuerst', () => {
  const liste = [
    e({ id: '1', gespeichert: '2026-01-01', kategorie: 'Kochen & Brot' }),
    e({ id: '2', gespeichert: '2026-03-01' }),
    e({ id: '3', art: 'Video' }),
    e({ id: '4', status: 'Gelesen' }),
  ];
  assert.deepEqual(L.filtern(liste, { bereich: 'Lesen', status: 'Neu' }).map((x) => x.id), ['2', '1']);
  assert.deepEqual(L.filtern(liste, { bereich: 'Lesen', status: 'Neu', kategorie: 'Kochen & Brot' }).map((x) => x.id), ['1']);
  assert.deepEqual(L.anzahlJeStatus(liste, 'Lesen'), { Neu: 2, Wiedervorlage: 0, Weiterverwenden: 0, Gelesen: 1 });
  assert.deepEqual(L.anzahlJeStatus(liste, 'Videos').Neu, 1);
});

test('Alphabetisch sortiert deutsch', () => {
  const liste = [e({ id: 'b', titel: 'Zwiebel' }), e({ id: 'a', titel: 'Äpfel' }), e({ id: 'c', titel: 'Birne' })];
  assert.deepEqual(L.sortieren(liste, 'Alphabet').map((x) => x.id), ['a', 'c', 'b']);
});

test('Suche findet auch in Notizen und zeigt den Ausschnitt', () => {
  const liste = [e({ id: '1', titel: 'Sauerteig' }), e({ id: '2', titel: 'Kaffee' }), e({ id: '3', titel: 'Video', art: 'Video' })];
  const notizen = { 2: { zitate: [], gedanke: 'Mit Sauerteig probieren' } };
  const t = L.suchen(liste, notizen, 'sauerteig', { bereich: 'Lesen' });
  assert.deepEqual(t.map((x) => x.eintrag.id).sort(), ['1', '2']);
  assert.equal(t.find((x) => x.eintrag.id === '1').ausschnitt, null);
  assert.equal(t.find((x) => x.eintrag.id === '2').ausschnitt, 'Mit Sauerteig probieren');
  assert.deepEqual(L.suchen(liste, notizen, '  '), []);
  assert.deepEqual(L.suchen(liste, notizen, 'video', { bereich: 'Lesen' }), []);
});

test('Kategorien: feste zuerst, dann benutzte', () => {
  const k = L.kategorien([e({ kategorie: 'Finanzen' }), e({ kategorie: 'Kochen & Brot' })]);
  assert.equal(k.length, 9);
  assert.equal(k[8], 'Finanzen');
});

test('Notizenübersicht über beide Bereiche', () => {
  const liste = [e({ id: '1', titel: 'B' }), e({ id: '2', titel: 'A', art: 'Video' }), e({ id: '3', titel: 'C' })];
  const notizen = { 1: { zitate: ['z'], gedanke: '' }, 2: { zitate: [], gedanke: 'g\nzwei' }, 3: { zitate: [], gedanke: '  ' } };
  assert.deepEqual(L.mitNotizen(liste, notizen).map((x) => x.id), ['2', '1']);
  assert.equal(L.notizAuszug(notizen[1]), '„z“');
  assert.equal(L.notizAuszug(notizen[2]), 'g');
});

test('Video-Quellen und Links ab einer Stelle', () => {
  assert.deepEqual(L.quelle('https://www.youtube.com/shorts/4BOTvaRaDjI'), { art: 'YouTube', id: '4BOTvaRaDjI' });
  assert.deepEqual(L.quelle('https://vimeo.com/123456'), { art: 'Vimeo', id: '123456' });
  assert.equal(L.quelle('https://www.tiktok.com/@a/video/1').art, 'Extern');
  assert.equal(L.linkAb('https://youtu.be/4BOTvaRaDjI', 270), 'https://www.youtube.com/watch?v=4BOTvaRaDjI&t=270s');
  assert.equal(L.linkAb('https://www.ted.com/talks/x', 270), 'https://www.ted.com/talks/x');
});

test('Zeitmarken und Markdown mit Links', () => {
  const z = L.zeitmarken('4:30 Hüfte, 1:02:03 Ende, nicht 12:345 oder 10:61');
  assert.deepEqual(z.map((m) => m.sekunden), [270, 3723]);
  const v = e({ art: 'Video', titel: 'Stretch', url: 'https://youtu.be/4BOTvaRaDjI' });
  const md = L.alsMarkdown(v, { zitate: [], gedanke: '4:30 Hüfte' });
  assert.equal(md, '## Stretch\n\nhttps://youtu.be/4BOTvaRaDjI\n\n[4:30](https://www.youtube.com/watch?v=4BOTvaRaDjI&t=270s) Hüfte\n');
  const a = e({ titel: 'Brot' });
  assert.equal(L.alsMarkdown(a, { zitate: ['Zitat\nzwei'], gedanke: 'Idee' }), '## Brot\n\nhttps://a.de/1\n\n> Zitat zwei\n\nIdee\n');
});

test('Unterzeile zeigt Wiedervorlage statt Speicherdatum', () => {
  assert.equal(L.unterzeile(e({ kategorie: 'K', gespeichert: '2026-12-01 00:00:00.000Z' })), 'a.de, K, gespeichert 01.12.2026');
  assert.equal(L.unterzeile(e({ status: 'Wiedervorlage', wiedervorlage: '2026-12-26 00:00:00.000Z' }), true), 'a.de, wieder am 26.12.2026, mit Notiz');
});

test('Fällige Wiedervorlagen und Angefangenes', () => {
  const liste = [
    e({ id: 'a', status: 'Wiedervorlage', wiedervorlage: '2026-12-24 00:00:00.000Z' }),
    e({ id: 'b', status: 'Wiedervorlage', wiedervorlage: '2026-12-26 00:00:00.000Z' }),
    e({ id: 'c', status: 'Neu', wiedervorlage: '2026-12-24 00:00:00.000Z' }),
    e({ id: 'd', art: 'Video', status: 'Angefangen', gespeichert: '2026-12-01' }),
    e({ id: 'f', art: 'Video', status: 'Angefangen', gespeichert: '2026-12-02' }),
  ];
  assert.deepEqual(L.faellig(liste, '2026-12-25').map((x) => x.id), ['a']);
  assert.equal(L.angefangen(liste).id, 'f');
  assert.equal(L.angefangen([]), null);
});
