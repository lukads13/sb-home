import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { abhaken, naechster, regel, startTermin, text } from '../js/logik/wiederholung.js';

const faelle = JSON.parse(readFileSync(new URL('../../../android/feature/todo/src/test/resources/faelle/wiederholung.json', import.meta.url)));

for (const f of faelle.naechster) {
  test(`nächster Termin: ${f.name}`, () => {
    const w = regel(f.regel);
    assert.equal(naechster(w, f.faellig, f.heute), f.erwartet);
    assert.equal(text(w), f.text);
  });
}
for (const f of faelle.start) test(`erster Termin: ${f.name}`, () => assert.equal(startTermin(regel(f.regel), f.heute), f.erwartet));

test('ungültige Regeln zählen nicht', () => {
  for (const r of [...faelle.ungueltig, null, 'x', { art: 'toString' }]) assert.equal(regel(r), null);
});

test('Abhaken legt eine Kopie an und rückt Termin, Schritte und Erinnerung weiter', () => {
  const a = {
    id: 'orig', collectionId: 'c', collectionName: 'todo_aufgaben', liste: 'l', titel: 'Müll', faellig: '2026-12-15',
    erinnerung: '2026-12-14T17:00:00Z', schritte: [{ text: 'Papier', erledigt: true }], wiederholung: { art: 'woche', tage: [2] },
  };
  const { kopie, naechste } = abhaken(a, regel(a.wiederholung), new Date('2026-12-15T18:00:00Z'), '2026-12-15');
  assert.equal(kopie.id, undefined);
  assert.equal(kopie.collectionName, undefined);
  assert.deepEqual([kopie.kopie_von, kopie.erledigt, kopie.wiederholung, kopie.erinnerung, kopie.faellig], ['orig', true, null, '', '2026-12-15']);
  assert.equal(naechste.faellig, '2026-12-22');
  assert.equal(naechste.erinnerung, '2026-12-21T17:00:00.000Z');
  assert.deepEqual(naechste.schritte, [{ text: 'Papier', erledigt: false }]);
});
