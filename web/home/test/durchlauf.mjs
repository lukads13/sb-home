// Klickt die Web-App im Browser durch, mit einer echten, leeren PocketBase und den Migrationen und
// Hooks aus server/pocketbase. Braucht Playwright und den Pfad zum Programm pocketbase (0.40.x):
//   POCKETBASE=/pfad/pocketbase node test/durchlauf.mjs [Ordner für Bilder]
import assert from 'node:assert/strict';
import { execFileSync, spawn } from 'node:child_process';
import { cpSync, mkdirSync, mkdtempSync, rmSync } from 'node:fs';
import { createRequire } from 'node:module';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { plusTage, tagVon } from '../js/logik/datum.js';
import { starten } from './server.mjs';

const { chromium } = createRequire(import.meta.url)('playwright');
const pocketbase = process.env.POCKETBASE || 'pocketbase';
const bilder = process.argv[2];
const PORT = Number(process.env.PORT || 18080);
const PB = `http://127.0.0.1:${PORT + 10}`;
const SEITE = `http://localhost:${PORT}/home/`;
const PASSWORT = 'nur-zum-testen-1';
const ordner = mkdtempSync(join(tmpdir(), 'sbhome-'));
cpSync(fileURLToPath(new URL('../../../server/pocketbase', import.meta.url)), ordner, { recursive: true });
if (bilder) mkdirSync(bilder, { recursive: true });

const args = [`--dir=${ordner}/pb_data`, `--migrationsDir=${ordner}/pb_migrations`, `--hooksDir=${ordner}/pb_hooks`];
execFileSync(pocketbase, ['superuser', 'upsert', 'test@test.lan', PASSWORT, ...args], { stdio: 'ignore' });
let pb;
async function pbStarten() {
  pb = spawn(pocketbase, ['serve', `--http=127.0.0.1:${PORT + 10}`, ...args], { stdio: 'ignore' });
  for (let i = 0; i < 50; i++) {
    if (await fetch(`${PB}/api/health`).then((r) => r.ok, () => false)) return;
    await new Promise((r) => setTimeout(r, 100));
  }
  throw new Error('PocketBase startet nicht');
}
async function api(pfad, felder, token, methode = 'POST') {
  const r = await fetch(PB + pfad, { method: methode, headers: { 'Content-Type': 'application/json', Authorization: token || '' }, body: felder && JSON.stringify(felder) });
  const d = await r.json().catch(() => null);
  assert.ok(r.ok, `${pfad}: ${JSON.stringify(d)}`);
  return d;
}

await pbStarten();
const web = await starten(PORT, PB);
const browser = await chromium.launch();
const heute = tagVon(new Date());
const fehler = [];

try {
  const chef = (await api('/api/collections/_superusers/auth-with-password', { identity: 'test@test.lan', password: PASSWORT })).token;
  const token = {};
  const ids = {};
  for (const n of ['lukas', 'juliane']) {
    const konto = `${n}@heimserver.lan`;
    ids[n] = (await api('/api/collections/users/records', { email: konto, password: PASSWORT, passwordConfirm: PASSWORT, verified: true }, chef)).id;
    token[n] = (await api('/api/collections/users/auth-with-password', { identity: konto, password: PASSWORT })).token;
  }
  // Die Sammlungen der Bibliothek entstanden am Pi von Hand, darum hier ein Nachbau
  const nurEigene = 'besitzer = @request.auth.id';
  const regeln = Object.fromEntries(['listRule', 'viewRule', 'updateRule', 'deleteRule', 'createRule'].map((n) => [n, nurEigene]));
  const users = await api('/api/collections/users', undefined, chef, 'GET');
  const besitzer = { type: 'relation', name: 'besitzer', collectionId: users.id, maxSelect: 1 };
  const wahl = (name, values) => ({ type: 'select', name, maxSelect: 1, values });
  const eintraege = await api('/api/collections', { type: 'base', name: 'lese_eintraege', ...regeln, fields: [
    { type: 'url', name: 'url' }, ...['titel', 'seite', 'kategorie'].map((name) => ({ type: 'text', name })), wahl('art', ['Artikel', 'Rezept', 'Video']),
    wahl('status', ['Neu', 'Wiedervorlage', 'Angefangen', 'Weiterverwenden', 'Gelesen', 'Gesehen']), { type: 'date', name: 'wiedervorlage' }, { type: 'date', name: 'gespeichert' }, besitzer] }, chef);
  await api('/api/collections', { type: 'base', name: 'lese_notizen', ...regeln, fields: [
    { type: 'relation', name: 'eintrag', collectionId: eintraege.id, maxSelect: 1, cascadeDelete: true }, { type: 'json', name: 'zitate' }, { type: 'text', name: 'gedanke' }, besitzer] }, chef);
  const satz = (wer, s, felder) => api(`/api/collections/${s}/records`, felder, token[wer]);
  const jetzt = new Date().toISOString();
  const eigen = await satz('lukas', 'todo_listen', { name: 'Lukas', geteilt: false, reihenfolge: 0 });
  const haushalt = await satz('juliane', 'todo_listen', { name: 'Haushalt', geteilt: true, reihenfolge: 1 });
  const geheim = await satz('juliane', 'todo_listen', { name: 'Geheim', geteilt: false, reihenfolge: 2 });
  await satz('juliane', 'todo_aufgaben', { liste: geheim.id, titel: 'Geschenk für Lukas', faellig: heute, erstellt_am: jetzt });
  const paket = await satz('lukas', 'todo_aufgaben', { liste: haushalt.id, titel: 'Paket abholen', faellig: heute, erstellt_am: jetzt, beschreibung: 'Abholschein <b>mitnehmen</b>', schritte: [{ text: 'Ausweis', erledigt: true }, { text: 'Schein', erledigt: false }] });
  const muell = await satz('lukas', 'todo_aufgaben', { liste: haushalt.id, titel: 'Müll rausstellen', faellig: heute, erstellt_am: jetzt, wiederholung: { art: 'tag', abstand: 1, modus: 'plan' } });
  await satz('lukas', 'todo_aufgaben', { liste: eigen.id, titel: 'Reifendruck prüfen', faellig: plusTage(heute, 3), erstellt_am: jetzt });

  const kontext = await browser.newContext({ viewport: { width: 1366, height: 850 }, locale: 'de-AT', deviceScaleFactor: 1 });
  const p = await kontext.newPage();
  p.setDefaultTimeout(8000);
  p.on('pageerror', (f) => fehler.push(f.message));
  p.on('console', (m) => m.type() === 'error' && !/Failed to load resource|ERR_/.test(m.text()) && fehler.push(m.text()));
  const bild = (n) => bilder && p.screenshot({ path: join(bilder, `${n}.png`) });
  const zeile = (t) => p.locator('.z', { hasText: t });
  const schritt = (t) => console.log(`ok  ${t}`);

  await p.goto(SEITE);
  await p.getByLabel('Passwort').fill('falsch');
  await p.getByRole('button', { name: 'Aufschlagen' }).click();
  await p.getByText('Das Passwort passt nicht').waitFor();
  await bild('anmelden');
  await p.getByLabel('Passwort').fill(PASSWORT);
  await p.keyboard.press('Enter');
  await zeile('Paket abholen').waitFor();
  assert.equal(await p.getByText('Geschenk für Lukas').count(), 0);
  schritt('Anmelden, falsches Passwort, Privates von Juliane bleibt unsichtbar');

  await zeile('Paket abholen').locator('.t').click();
  await p.getByLabel('Titel').waitFor();
  assert.equal(await p.getByLabel('Beschreibung').inputValue(), 'Abholschein <b>mitnehmen</b>');
  await bild('eintrag');
  await p.goBack();
  await p.getByText('Die nächsten Tage').waitFor();
  await p.goForward();
  await p.getByLabel('Titel').waitFor();
  await p.keyboard.press('Escape');
  await p.getByText('Die nächsten Tage').waitFor();
  assert.equal(await p.locator('.tagb .z', { hasText: 'Reifendruck' }).count(), 1);
  schritt('Eintrag öffnen, Zurück, Vor, Esc');

  const lesen = (id) => api(`/api/collections/todo_aufgaben/records/${id}`, undefined, token.juliane, 'GET');
  const bis = async (f) => {
    for (let i = 0; i < 40; i++) {
      if (await f()) return;
      await new Promise((r) => setTimeout(r, 100));
    }
    assert.fail(`nicht eingetreten: ${f}`);
  };
  await satz('lukas', 'todo_mein_tag', { aufgabe: paket.id, tag: heute, hinzugefuegt: jetzt });
  await p.getByText('Wann es passt').waitFor();
  await p.getByRole('button', { name: 'Paket abholen abhaken' }).click();
  await p.getByText('„Paket abholen“ erledigt').waitFor();
  await bild('heute');
  await bis(async () => (await lesen(paket.id)).erledigt);
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => !(await lesen(paket.id)).erledigt);
  schritt('Abhaken und Rückgängig kommen am Heimserver an');

  await satz('lukas', 'todo_mein_tag', { aufgabe: muell.id, tag: heute, hinzugefuegt: jetzt });
  await p.getByRole('button', { name: 'Müll rausstellen abhaken' }).first().click();
  await p.getByText('Erledigt, wieder am').waitFor();
  await bis(async () => (await lesen(muell.id)).faellig === plusTage(heute, 1));
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => (await lesen(muell.id)).faellig === heute);
  await bis(async () => (await api('/api/collections/todo_aufgaben/records', undefined, token.lukas, 'GET')).items.every((a) => !a.kopie_von));
  schritt('Wiederkehrende Aufgabe rückt weiter und wieder zurück');

  await api(`/api/collections/todo_aufgaben/records/${paket.id}`, { titel: 'Paket holen' }, token.juliane, 'PATCH');
  await zeile('Paket holen').first().waitFor();
  await api(`/api/collections/todo_listen/records/${geheim.id}`, { geteilt: true }, token.juliane, 'PATCH');
  await bis(async () => (await p.evaluate(async () => (await new Promise((ja) => { const a = indexedDB.open('sbhome'); a.onsuccess = () => { const l = a.result.transaction('stand').objectStore('stand').getAll(); l.onsuccess = () => ja(l.result); }; })).some((x) => x.stand.todo_aufgaben.some((a) => a.titel === 'Geschenk für Lukas')))));
  schritt('Änderungen von Juliane erscheinen von selbst, auch neu Geteiltes');

  // --- To-do ---
  const holen = async (wer = 'lukas') => (await api('/api/collections/todo_aufgaben/records?perPage=200', undefined, token[wer], 'GET')).items;
  const finde = async (titel, wer) => (await holen(wer)).find((a) => a.titel === titel);
  await p.getByRole('button', { name: /^To-do/ }).first().click();
  await p.locator('.li h1', { hasText: 'To-do' }).waitFor();
  await p.getByLabel('Neue Aufgabe').fill('Brot kaufen');
  await p.getByText('Nur du siehst sie').waitFor();
  await p.keyboard.press('Enter');
  await zeile('Brot kaufen').waitFor();
  await bis(async () => (await finde('Brot kaufen'))?.liste === eigen.id);
  const brot = await finde('Brot kaufen');
  await bis(async () => (await api('/api/collections/todo_mein_tag/records', undefined, token.lukas, 'GET')).items.some((e) => e.aufgabe === brot.id));
  await p.getByLabel('Neue Aufgabe').fill('Zahnarzt anrufen übermorgen');
  await p.getByLabel('Wann').waitFor();
  await bild('todo-neu');
  await p.keyboard.press('Enter');
  await bis(async () => (await finde('Zahnarzt anrufen'))?.faellig === plusTage(heute, 2));
  schritt('Eintragen mit Vorschlag und erkanntem Tag');

  await zeile('Brot kaufen').locator('.t').click();
  await p.getByLabel('Titel').fill('Vollkornbrot kaufen');
  await p.keyboard.press('Enter');
  await p.getByLabel('Beschreibung').fill('Beim Bäcker\nzwei Stück');
  await p.getByLabel('Schritt hinzufügen').fill('Sackerl mitnehmen');
  await p.keyboard.press('Enter');
  await p.locator('.re').getByText('Sackerl mitnehmen').waitFor();
  await p.locator('.re').getByText('Sackerl mitnehmen').click();
  await p.getByRole('button', { name: 'Wichtig', exact: true }).click();
  await p.getByLabel('Wiederholen').selectOption('woche');
  await p.getByRole('button', { name: 'Donnerstag' }).click();
  await p.getByLabel('Alle').fill('2');
  await p.keyboard.press('Tab');
  await p.getByLabel('Erinnern').selectOption(await p.getByLabel('Erinnern').locator('option', { hasText: /^Morgen/ }).getAttribute('value'));
  await bis(async () => {
    const a = await finde('Vollkornbrot kaufen');
    return a && a.beschreibung === 'Beim Bäcker\nzwei Stück' && a.wichtig && a.schritte[0]?.erledigt && a.wiederholung?.abstand === 2 && a.wiederholung.tage.includes(4) && a.faellig && a.erinnerung;
  });
  await bild('todo-aufgabe');
  await api(`/api/collections/todo_aufgaben/records/${brot.id}`, { beschreibung: 'Vom Handy' }, token.lukas, 'PATCH');
  await p.waitForFunction(() => document.querySelector('[aria-label="Beschreibung"]').value === 'Vom Handy');
  schritt('Aufgabe bearbeiten, Änderung vom Handy erscheint im offenen Eintrag');

  await p.keyboard.press('Escape');
  await p.keyboard.press('Escape');
  await p.getByRole('navigation', { name: 'Ansichten' }).getByText('Listen').click();
  await p.locator('.ziel', { hasText: 'Haushalt' }).waitFor();
  await zeile('Vollkornbrot').dragTo(p.locator('.ziel', { hasText: 'Haushalt' }));
  await bis(async () => (await finde('Vollkornbrot kaufen')).liste === haushalt.id);
  await bild('todo-listen');
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => (await finde('Vollkornbrot kaufen')).liste === eigen.id);
  schritt('Auf eine Liste ziehen und zurücknehmen');

  await p.getByRole('button', { name: 'Neue Liste' }).click();
  await p.getByLabel('Name der Liste').fill('Garten');
  await p.getByLabel('Mit Juliane teilen').check();
  await p.getByRole('button', { name: 'Anlegen' }).click();
  await p.getByText('Liste einrichten').waitFor();
  await p.getByLabel('Neue Aufgabe').fill('Rasen mähen');
  await p.getByText('Juliane sieht sie auch').waitFor();
  await p.keyboard.press('Enter');
  await bis(async () => finde('Rasen mähen', 'juliane'));
  await p.getByText('Liste einrichten').click();
  await bild('todo-liste');
  await p.getByRole('button', { name: 'Liste löschen' }).click();
  await p.getByRole('button', { name: 'Endgültig löschen' }).click();
  await bis(async () => !(await finde('Rasen mähen', 'juliane')));
  await p.locator('.li h2', { hasText: 'Haushalt' }).waitFor();
  schritt('Liste anlegen, teilen und löschen');

  await p.getByRole('navigation', { name: 'Ansichten' }).getByText('Geplant').click();
  await zeile('Zahnarzt anrufen').waitFor();
  await bild('todo-geplant');
  await zeile('Zahnarzt anrufen').locator('.t').click();
  await p.getByRole('button', { name: 'Aufgabe löschen' }).click();
  await p.getByRole('button', { name: 'Endgültig löschen' }).click();
  await bis(async () => !(await finde('Zahnarzt anrufen')));
  await p.locator('.re h1', { hasText: 'Listen' }).waitFor();
  await p.keyboard.press('1');
  await p.keyboard.press('n');
  await p.locator('dialog input').fill('Kerzen besorgen');
  await bild('neu');
  await p.keyboard.press('Enter');
  await zeile('Kerzen besorgen').waitFor();
  await p.locator('dialog').waitFor({ state: 'detached' });
  schritt('Geplant, Löschen mit Rückfrage, Neu mit der Taste N');

  // --- Notizen ---
  const notizen = async (wer = 'lukas') => (await api('/api/collections/notizen/records?perPage=200', undefined, token[wer], 'GET')).items;
  const notiz = async (titel, wer) => (await notizen(wer)).find((n) => n.titel === titel);
  await satz('juliane', 'notizen', { titel: 'Nur für mich', text: 'Geschenkidee', erstellt_am: jetzt, geaendert_am: jetzt });
  const liste = await satz('juliane', 'notizen', { titel: 'Einkauf Silvester', text: '- [x] Sekt\n- [ ] **Raclettekäse**', geteilt: true, erstellt_am: jetzt, geaendert_am: jetzt });
  await p.keyboard.press('3');
  await zeile('Einkauf Silvester').waitFor();
  assert.equal(await p.getByText('Nur für mich').count(), 0);
  await p.keyboard.press('n');
  const ed = p.frameLocator('iframe.editor');
  await ed.locator('.ProseMirror').waitFor();
  await p.locator('iframe.editor.da').waitFor();
  await ed.getByLabel('Titel').fill('Vanillekipferl');
  await p.keyboard.press('Enter');
  await ed.locator('.ProseMirror:focus').waitFor();
  await p.keyboard.type('Teig **kalt** stellen');
  await p.keyboard.press('Enter');
  await p.keyboard.type('- 170 Grad');
  await bis(async () => /Teig \*\*kalt\*\* stellen[^]*- 170 Grad/.test((await notiz('Vanillekipferl'))?.text));
  await zeile('Vanillekipferl').getByText('Teig kalt stellen').waitFor();
  assert.equal(await notiz('Vanillekipferl', 'juliane'), undefined);
  await bild('notiz');
  schritt('Neue Notiz schreiben, privat und von selbst gespeichert');

  const menue = async (name) => {
    await p.getByLabel('Was mit der Notiz geschehen soll').click();
    await p.locator('.menue button', { hasText: name }).click();
  };
  await menue('Mit Juliane teilen');
  await bis(() => notiz('Vanillekipferl', 'juliane'));
  await menue('Labels');
  await p.locator('dialog').getByLabel('Neues Label').fill('Rezepte');
  await p.keyboard.press('Enter');
  await p.locator('dialog').getByLabel('Rezepte').waitFor();
  await p.keyboard.press('Escape');
  await p.getByRole('button', { name: 'Rezepte', exact: true }).click();
  assert.equal(await zeile('Einkauf Silvester').count(), 0);
  await bild('notizen-label');
  await p.getByRole('button', { name: 'Rezepte', exact: true }).click();
  await menue('Merker');
  await zeile('Vanillekipferl').getByText('noch 7 Tage').waitFor();
  await menue('Archivieren');
  await p.getByText('Wähl links eine Notiz').waitFor();
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await zeile('Vanillekipferl').waitFor();
  schritt('Teilen, Label, Merker, Archivieren mit Rückgängig');

  await zeile('Einkauf Silvester').locator('.t').click();
  await ed.locator('.ProseMirror', { hasText: 'Raclettekäse' }).waitFor();
  await ed.locator('input[type=checkbox]').nth(1).click();
  await bis(async () => /\[x\] \*\*Raclettekäse/.test((await notiz('Einkauf Silvester', 'juliane')).text));
  await api(`/api/collections/notizen/records/${liste.id}`, { text: '- [x] Sekt\n- [ ] Brot', basis: 2, geraet: 'handy' }, token.juliane, 'PATCH');
  await ed.locator('.ProseMirror', { hasText: 'Brot' }).waitFor();
  await p.waitForTimeout(300);
  // Beide schreiben gleichzeitig: Julianes Text kommt, während hier noch getippt wird
  await ed.locator('.ProseMirror').click();
  await p.keyboard.press('Control+End');
  await p.keyboard.type(' vom PC');
  await api(`/api/collections/notizen/records/${liste.id}`, { text: 'Text vom Handy', basis: 3, geraet: 'handy' }, token.juliane, 'PATCH');
  await bis(async () => /vom PC/.test((await notiz('Einkauf Silvester')).text) && (await notiz('Einkauf Silvester (andere Fassung)'))?.text === 'Text vom Handy');
  await zeile('(andere Fassung)').waitFor();
  schritt('Gemeinsame Liste: abhaken, Änderung vom Handy, gleichzeitiges Schreiben behält beide Texte');

  await zeile('(andere Fassung)').locator('.t').click();
  assert.equal(await p.locator('.menue button', { hasText: 'Papierkorb' }).count(), 0);
  // Schnell durchklicken, noch bevor der Editor geladen hat, darf keinen Text kosten
  const vorher = JSON.stringify(await notizen());
  for (let i = 0; i < 12; i++) {
    await zeile('Vanillekipferl').locator('.t').click();
    await p.waitForTimeout(i * 12);
    await zeile('(andere Fassung)').locator('.t').click();
    await p.waitForTimeout(i * 12);
  }
  await p.waitForTimeout(1000);
  assert.equal(JSON.stringify(await notizen()), vorher);
  await zeile('Vanillekipferl').locator('.t').click();
  await menue('In den Papierkorb');
  await p.getByRole('button', { name: /^Papierkorb/ }).click();
  await zeile('Vanillekipferl').locator('.t').click();
  await p.locator('.gelesen', { hasText: 'Teig kalt stellen' }).waitFor();
  await bild('notizen-papierkorb');
  await p.locator('.re').getByRole('button', { name: 'Zurückholen' }).click();
  await ed.locator('.ProseMirror', { hasText: '170 Grad' }).waitFor();
  schritt('Papierkorb und Zurückholen, Fremdes lässt sich nicht löschen');

  // --- Bibliothek ---
  const buch = async () => (await api('/api/collections/lese_eintraege/records?perPage=200', undefined, token.lukas, 'GET')).items;
  const buchVon = async (titel) => (await buch()).find((e) => e.titel === titel);
  const dazu = (felder) => satz('lukas', 'lese_eintraege', { besitzer: ids.lukas, status: 'Neu', gespeichert: jetzt, ...felder });
  await dazu({ url: 'https://example.com/brot', titel: 'Sauerteig für Anfänger', seite: 'example.com', art: 'Artikel', kategorie: 'Kochen & Brot' });
  await dazu({ url: 'https://example.com/reise', titel: 'Wandern im Winter', seite: 'example.com', art: 'Artikel', kategorie: 'Reisen & Draußen', status: 'Gelesen' });
  const film = await dazu({ url: 'https://www.youtube.com/watch?v=4BOTvaRaDjI', titel: 'Vanillekipferl Schritt für Schritt', seite: 'youtube.com', art: 'Video' });
  await satz('juliane', 'lese_eintraege', { url: 'https://example.com/j', titel: 'Nur Juliane', art: 'Artikel', status: 'Neu', besitzer: ids.juliane });
  await p.keyboard.press('4');
  await zeile('Sauerteig').waitFor();
  assert.equal(await zeile('Nur Juliane').count() + await zeile('Wandern im Winter').count(), 0);
  await p.getByLabel('In der Bibliothek suchen').fill('winter');
  await zeile('Wandern im Winter').waitFor();
  await p.getByLabel('In der Bibliothek suchen').fill('');
  await zeile('Sauerteig').locator('.t').click();
  await p.getByLabel('Notiz zum Eintrag').fill('Mit Roggen probieren');
  await p.locator('.re').getByRole('button', { name: 'Wiedervorlage' }).click();
  await p.getByRole('button', { name: 'In 1 Woche' }).click();
  await bis(async () => (await buchVon('Sauerteig für Anfänger')).wiedervorlage.slice(0, 10) === plusTage(heute, 7));
  await bis(async () => (await api('/api/collections/lese_notizen/records', undefined, token.lukas, 'GET')).items[0]?.gedanke === 'Mit Roggen probieren');
  await bild('bibliothek');
  schritt('Bibliothek: suchen, Notiz, Wiedervorlage, Fremdes bleibt unsichtbar');

  await p.getByRole('navigation', { name: 'Ansichten' }).getByText('Videos').click();
  await zeile('Vanillekipferl Schritt').locator('.t').click();
  await kontext.route(/youtube\.com/, (r) => r.fulfill({ contentType: 'text/html', body: 'Video' }));
  const [neuerTab] = await Promise.all([kontext.waitForEvent('page'), p.getByText('Im Original ansehen').click()]);
  await neuerTab.close();
  await bis(async () => (await buchVon(film.titel)).status === 'Angefangen');
  await p.getByLabel('Notiz zum Eintrag').fill('Teig ab 4:30');
  assert.match(await p.getByRole('link', { name: '4:30' }).getAttribute('href'), /t=270s/);
  await bild('bibliothek-video');
  await p.getByRole('button', { name: 'Zu Lesen verschieben' }).click();
  await bis(async () => (await buchVon(film.titel)).art === 'Artikel');
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => (await buchVon(film.titel)).art === 'Video' && (await buchVon(film.titel)).status === 'Angefangen');
  await p.getByRole('button', { name: 'Eintrag löschen' }).click();
  await p.getByRole('button', { name: 'Endgültig löschen' }).click();
  await bis(async () => !(await buchVon(film.titel)));
  schritt('Video: öffnen heißt angefangen, Sprungmarken, verschieben, löschen');

  await p.keyboard.press('1');
  await p.keyboard.press('n');
  await p.locator('dialog input').fill('https://www.example.com/rezept-kuchen');
  await p.getByRole('button', { name: 'Lieber in die Bibliothek' }).click();
  await p.getByText('Kategorie Kochen & Brot').waitFor();
  await bild('neu-link');
  await p.keyboard.press('Enter');
  await p.locator('.re h1', { hasText: 'example.com' }).waitFor();
  const neuer = (await buch()).find((e) => e.url.endsWith('kuchen'));
  await api(`/api/collections/lese_eintraege/records/${neuer.id}`, { titel: 'Kuchen ohne Backen', status: 'Wiedervorlage', wiedervorlage: `${heute} 00:00:00.000Z` }, token.lukas, 'PATCH');
  await p.locator('.re h1', { hasText: 'Kuchen ohne Backen' }).waitFor();
  await p.keyboard.press('1');
  await p.getByText('Wieder ansehen').waitFor();
  await zeile('Kuchen ohne Backen').waitFor();
  schritt('Link hinzufügen, Titel kommt nach, fällige Wiedervorlage steht auf Heute');

  await p.keyboard.press('1');
  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Dunkel' }).click();
  await p.keyboard.press('3');
  await zeile('Einkauf Silvester').first().locator('.t').click();
  await p.locator('iframe.editor.da').waitFor();
  await p.waitForTimeout(200);
  await bild('notiz-dunkel');
  await p.goBack();
  await p.goBack();
  await p.locator('.li h1', { hasText: 'Einstellungen' }).waitFor();
  await p.getByRole('button', { name: 'Meer' }).click();
  await bild('einstellungen');
  await p.reload();
  await p.locator('#app.dunkel.u-meer').waitFor();
  await p.keyboard.press('1');
  await bild('heute-dunkel');
  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Schwarz-Weiß' }).click();
  await p.locator('#app.grau').waitFor();
  await p.keyboard.press('1');
  await bild('heute-grau');
  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Hell' }).click();
  await p.keyboard.press('1');
  schritt('Aussehen bleibt nach Neuladen');

  await p.setViewportSize({ width: 390, height: 780 });
  await p.getByRole('button', { name: 'Nur Symbole' }).waitFor({ state: 'hidden' });
  await bild('schmal');
  await zeile('Paket holen').first().locator('.t').click();
  await p.getByLabel('Titel').waitFor();
  assert.equal(await p.locator('.li').isVisible(), false);
  await bild('schmal-eintrag');
  await p.goBack();
  await p.setViewportSize({ width: 1366, height: 850 });
  schritt('Schmales Fenster zeigt ein Blatt');

  pb.kill();
  await p.locator('.off').waitFor({ timeout: 15000 });
  await zeile('Paket holen').first().getByRole('button', { name: /abhaken/ }).click();
  await p.getByText('Geht wieder, sobald').waitFor();
  await bild('offline');
  await zeile('Paket holen').first().locator('.t').click();
  await p.getByLabel('Beschreibung').fill('offline getippt');
  await p.getByText('Noch nicht gespeichert').waitFor();
  await p.waitForFunction(() => navigator.serviceWorker.controller);
  web.closeAllConnections();
  await new Promise((r) => web.close(r));
  await p.reload();
  await zeile('Paket holen').first().waitFor();
  await p.locator('.off').waitFor({ timeout: 15000 });
  assert.equal(await p.getByLabel('Beschreibung').inputValue(), 'offline getippt');
  schritt('Ohne Heimserver: letzter Stand zum Ansehen, auch nach Neuladen');

  await pbStarten();
  const web2 = await starten(PORT, PB);
  await p.locator('.off').waitFor({ state: 'detached', timeout: 40000 });
  await bis(async () => (await lesen(paket.id)).beschreibung === 'offline getippt');
  schritt('Verbindung kommt von selbst wieder, angefangener Text wird gespeichert');

  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Abmelden' }).click();
  await p.getByText('Wer schaut ins Heft?').waitFor();
  await bis(() => p.evaluate(() => new Promise((ja) => { const a = indexedDB.open('sbhome'); a.onsuccess = () => { const l = a.result.transaction('stand').objectStore('stand').count(); l.onsuccess = () => ja(l.result === 0); }; })));
  assert.equal(await p.evaluate(() => localStorage.getItem('sbhome_anmeldung')), null);
  schritt('Abmelden leert den Browser');
  web2.closeAllConnections();
  web2.close();
  assert.deepEqual(fehler, []);
  console.log('Durchlauf bestanden');
} catch (f) {
  console.error('Seitenfehler:', fehler);
  throw f;
} finally {
  await browser.close();
  pb.kill();
  web.closeAllConnections();
  web.close();
  rmSync(ordner, { recursive: true, force: true });
}
