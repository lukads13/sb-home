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
import { googleStarten } from './google.mjs';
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
  const env = { ...process.env, SBHOME_SCHLUESSEL: 'nur-zum-testen-0123456789abcdefg', SBHOME_ADRESSE: `http://localhost:${PORT}`, SBHOME_GOOGLE: `http://localhost:${PORT + 20}` };
  pb = spawn(pocketbase, ['serve', `--http=127.0.0.1:${PORT + 10}`, ...args], { stdio: 'ignore', env });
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
const google = await googleStarten(PORT + 20);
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
  await bis(async () => (await p.evaluate(async () => (await new Promise((ja) => { const a = indexedDB.open('sbhome'); a.onsuccess = () => { const l = a.result.transaction('stand').objectStore('stand').getAll(); l.onsuccess = () => ja(l.result); }; })).some((x) => x.stand?.todo_aufgaben.some((a) => a.titel === 'Geschenk für Lukas')))));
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
  await p.keyboard.press('5');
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

  // --- Kalender ---
  const um = (tag, zeit) => new Date(`${tag}T${zeit}:00`).toISOString();
  const morgen = plusTage(heute, 1);
  google.kalender = [
    { id: 'lukas@example.com', summary: 'lukas@example.com', summaryOverride: 'Lukas', backgroundColor: '#9fe1e7', primary: true, selected: true, accessRole: 'owner' },
    { id: 'familie#1@group.calendar.google.com', summary: 'Familie', backgroundColor: '#0b8043', selected: true, accessRole: 'writer' },
    { id: 'feiertage', summary: 'Feiertage', backgroundColor: '#cccccc', accessRole: 'reader' },
  ];
  google.termine = {
    'lukas@example.com': [
      { id: 'zahnarzt', summary: 'Zahnarzt', start: { dateTime: um(morgen, '10:00') }, end: { dateTime: um(morgen, '11:00') }, location: 'Hauptplatz 4', description: 'Karte <b>mitnehmen</b><br>Frau Dr. M&uuml;ller &amp; Co', htmlLink: 'https://www.google.com/calendar/event?eid=1' },
      { id: 'anruf', summary: 'Anruf', colorId: '11', start: { dateTime: um(morgen, '10:30') }, end: { dateTime: um(morgen, '11:30') }, reminders: { useDefault: false, overrides: [{ method: 'popup', minutes: 60 }, { method: 'email', minutes: 5 }] } },
      { id: 'spaet', summary: 'Mitternachtsmette', start: { dateTime: um(heute, '23:58') }, end: { dateTime: um(morgen, '00:30') } },
    ],
    'familie#1@group.calendar.google.com': [{ id: 'oma_20261226', recurringEventId: 'oma', summary: 'Oma zu Besuch', start: { date: heute }, end: { date: plusTage(heute, 3) } }],
    feiertage: [{ id: 'fest', summary: 'Feiertag', start: { date: morgen }, end: { date: plusTage(morgen, 1) } }],
  };
  await p.keyboard.press('1');
  await p.getByText('Google Kalender verbinden').click();
  await p.getByText('Mit deinem Google Kalender verbinden').waitFor();
  await p.getByText(`http://localhost:${PORT}/api/kalender/zurueck`).waitFor();
  await bild('kalender-verbinden');
  await p.getByLabel('Client-ID').fill('lukas-1.apps.googleusercontent.com');
  await p.getByLabel('Client-Secret').fill('falsch');
  await p.getByRole('button', { name: 'Weiter zu Google' }).click();
  await p.getByText('nicht angenommen').waitFor();
  google.ablehnen = true;
  await p.getByLabel('Client-ID').fill('lukas-1.apps.googleusercontent.com');
  await p.getByLabel('Client-Secret').fill(google.geheimnis);
  await p.keyboard.press('Enter');
  await p.getByText('du hast abgelehnt').waitFor();
  google.ablehnen = false;
  await p.getByLabel('Client-ID').fill('lukas-1.apps.googleusercontent.com');
  await p.getByLabel('Client-Secret').fill(google.geheimnis);
  await p.keyboard.press('Enter');
  await p.getByText('Google Kalender ist verbunden').waitFor();
  await p.locator('.ter', { hasText: 'Mitternachtsmette' }).first().waitFor();
  assert.equal(await p.locator('.kd button', { hasText: 'Oma zu Besuch' }).count() > 0, true);
  assert.equal(await p.getByText('Feiertag', { exact: true }).count(), 0);
  const roh = JSON.stringify((await api('/api/collections/google_zugang/records', undefined, chef, 'GET')).items);
  assert.ok(roh.includes('lukas-1') && !roh.includes(google.geheimnis) && !roh.includes('auffrischen-'));
  for (const wer of ['lukas', 'juliane']) {
    const r = await fetch(`${PB}/api/collections/google_zugang/records`, { headers: { Authorization: token[wer] } });
    assert.equal(r.status, 403);
  }
  assert.equal((await api('/api/kalender/liste', undefined, token.juliane, 'GET')).verbunden, false);
  assert.equal((await fetch(`${PB}/api/kalender/liste`)).status, 401);
  // Ein fremder Browser ohne den Keks kommt mit einem gültigen Vorgang nicht weiter
  const vorgang = await api('/api/kalender/verbinden', { client_id: 'j.apps.googleusercontent.com', client_geheimnis: google.geheimnis }, token.juliane);
  const fremd = await fetch(`${PB}/api/kalender/zurueck?code=code&state=${new URL(vorgang.url).searchParams.get('state')}`, { redirect: 'manual' });
  assert.match(fremd.headers.get('location'), /abgelaufen$/);
  schritt('Kalender: mit Google verbinden, Zugang liegt verschlüsselt und nur am Heimserver');

  await p.getByRole('button', { name: 'Kalender auswählen' }).click();
  await p.locator('dialog').getByLabel('Feiertage').check();
  await p.keyboard.press('Escape');
  await p.getByRole('navigation', { name: 'Ansichten' }).getByText('Monat').click();
  await p.locator('.mon button', { hasText: 'Feiertag' }).first().waitFor();
  await bild('kalender-monat');
  await p.locator('.mon button', { hasText: 'Zahnarzt' }).first().click();
  await p.getByText('Karte mitnehmen').waitFor();
  assert.match(await p.locator('.re').innerText(), /10:00 bis 11:00[^]*Hauptplatz 4[^]*Lukas[^]*30 Minuten vorher[^]*& Co/);
  await bild('kalender-termin');
  await p.keyboard.press('Escape');
  await p.getByRole('button', { name: 'Nächster Monat' }).click();
  await p.getByRole('button', { name: 'Voriger Monat' }).click();
  await p.goto(`${SEITE}#/kalender..${morgen}`);
  await p.locator('.ter', { hasText: 'Zahnarzt' }).waitFor();
  const [links, breit] = await Promise.all(['Zahnarzt', 'Anruf'].map((t) => p.locator('.ter', { hasText: t }).boundingBox()));
  assert.ok(links.x + links.width <= breit.x + 1, 'Überschneidende Termine stehen nebeneinander');
  await bild('kalender-woche');
  await p.keyboard.press('1');
  await p.locator('.li .termin', { hasText: 'Oma zu Besuch' }).waitFor();
  await p.locator('.re .termin', { hasText: 'Zahnarzt' }).waitFor();
  await bild('heute-termine');
  schritt('Kalender: Woche, Monat, Termin, Auswahl, Termine auf Heute');

  // --- Termine bearbeiten ---
  const beiGoogle = (t) => Object.values(google.termine).flat().find((x) => x.summary === t);
  await p.keyboard.press('4');
  await p.keyboard.press('n');
  await p.locator('dialog input:focus').waitFor();
  await p.keyboard.type('Friseur morgen 15 Uhr');
  await p.getByLabel('Wo', { exact: true }).fill('Linzer Gasse');
  await p.locator('dialog').getByLabel('Kalender', { exact: true }).selectOption({ label: 'Familie' });
  await p.locator('dialog').getByLabel('Erinnerung', { exact: true }).selectOption({ label: '1 Stunde vorher' });
  assert.equal(await p.getByLabel('Beginn').inputValue(), `${morgen}T15:00`);
  await bild('termin-neu');
  await p.getByRole('button', { name: 'Eintragen', exact: true }).click();
  await p.getByText('Steht in „Familie“').waitFor();
  const friseur = beiGoogle('Friseur');
  assert.deepEqual([Date.parse(friseur.start.dateTime), Date.parse(friseur.end.dateTime), friseur.location, friseur.reminders], [Date.parse(um(morgen, '15:00')), Date.parse(um(morgen, '16:00')), 'Linzer Gasse', { useDefault: false, overrides: [{ method: 'popup', minutes: 60 }] }]);
  await p.goto(`${SEITE}#/kalender..${morgen}`);
  await p.locator('.ter', { hasText: 'Friseur' }).click();
  await p.getByRole('button', { name: 'Bearbeiten' }).click();
  await p.getByLabel('Titel des Termins').fill('Friseurin');
  await p.getByLabel('Beginn').fill(`${morgen}T16:30`);
  await bild('termin-aendern');
  await p.getByRole('button', { name: 'Speichern' }).click();
  await p.getByText('Termin geändert').waitFor();
  assert.equal(Date.parse(beiGoogle('Friseurin').end.dateTime), Date.parse(um(morgen, '17:30')));
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(() => beiGoogle('Friseur') && Date.parse(beiGoogle('Friseur').start.dateTime) === Date.parse(um(morgen, '15:00')));
  await p.locator('.re h1', { hasText: /^Friseur$/ }).waitFor();
  await p.getByRole('button', { name: 'Bearbeiten' }).click();
  await p.getByLabel('Ganztägig').check();
  await p.getByRole('button', { name: 'Speichern' }).click();
  await bis(() => beiGoogle('Friseur').start.date === morgen && beiGoogle('Friseur').end.date === plusTage(morgen, 1));
  await p.locator('.re').getByText('ganztägig').waitFor();
  // Inzwischen am Handy geändert: nichts überschreiben, den neuen Stand zeigen
  Object.assign(beiGoogle('Friseur'), { etag: '"neu"', location: 'Getreidegasse' });
  await p.getByRole('button', { name: 'Bearbeiten' }).click();
  await p.getByLabel('Wo', { exact: true }).fill('Irgendwo');
  await p.getByRole('button', { name: 'Speichern' }).click();
  await p.getByText('inzwischen geändert').waitFor();
  assert.equal(beiGoogle('Friseur').location, 'Getreidegasse');
  await p.getByRole('button', { name: 'Abbrechen' }).click();
  await p.locator('.re').getByText('Getreidegasse').waitFor();
  await p.getByRole('button', { name: 'Termin löschen' }).click();
  await p.getByRole('button', { name: 'Ja, löschen' }).click();
  await p.getByText('„Friseur“ ist gelöscht').waitFor();
  assert.equal(beiGoogle('Friseur'), undefined);
  assert.equal(await p.locator('.kd button', { hasText: 'Friseur' }).count(), 0);
  schritt('Termine: anlegen, ändern, Rückgängig, ganztägig, gleichzeitige Änderung, löschen');

  await p.locator('.std').nth((new Date(`${morgen}T12:00`).getDay() + 6) % 7).click({ position: { x: 40, y: 5 * 44 + 10 } });
  assert.equal(await p.getByLabel('Beginn').inputValue(), `${morgen}T12:00`);
  await p.keyboard.press('Escape');
  await p.locator('.kd button', { hasText: 'Oma zu Besuch' }).first().click();
  await p.getByText('ändern in Google Kalender').waitFor();
  assert.equal(await p.getByRole('button', { name: 'Bearbeiten' }).count(), 0);
  await p.keyboard.press('1');
  await p.keyboard.press('n');
  await p.locator('dialog input').fill('Kaffee mit Eva morgen 14 Uhr');
  await p.getByRole('button', { name: 'Lieber als Termin' }).click();
  await p.getByRole('button', { name: 'Eintragen', exact: true }).click();
  await p.locator('.re .termin', { hasText: 'Kaffee mit Eva' }).waitFor();
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await p.locator('.re .termin', { hasText: 'Kaffee mit Eva' }).waitFor({ state: 'detached' });
  schritt('Termine: Klick in die Woche, aus einer Aufgabe, Serien bleiben Google überlassen');

  google.beendet = true;
  await api('/api/kalender/liste', undefined, token.lukas, 'GET');
  google.tokens.clear();
  assert.deepEqual(await api('/api/kalender/liste', undefined, token.lukas, 'GET').then((s) => [s.bekannt, s.verbunden]), [true, false]);
  google.beendet = false;
  await p.reload();
  await p.getByText('Google Kalender neu verbinden').click();
  await p.getByRole('button', { name: 'Neu verbinden' }).click();
  await p.getByText('Google Kalender ist verbunden').waitFor();
  await p.locator('.ter', { hasText: 'Mitternachtsmette' }).first().waitFor();
  schritt('Kalender: beendet Google die Anmeldung, genügt neu zustimmen');

  // --- Bibliothek ---
  const buch = async () => (await api('/api/collections/lese_eintraege/records?perPage=200', undefined, token.lukas, 'GET')).items;
  const buchVon = async (titel) => (await buch()).find((e) => e.titel === titel);
  const dazu = (felder) => satz('lukas', 'lese_eintraege', { besitzer: ids.lukas, status: 'Neu', gespeichert: jetzt, ...felder });
  await dazu({ url: 'https://example.com/brot', titel: 'Sauerteig für Anfänger', seite: 'example.com', art: 'Artikel', kategorie: 'Kochen & Brot' });
  await dazu({ url: 'https://example.com/reise', titel: 'Wandern im Winter', seite: 'example.com', art: 'Artikel', kategorie: 'Reisen & Draußen', status: 'Gelesen' });
  const film = await dazu({ url: 'https://www.youtube.com/watch?v=4BOTvaRaDjI', titel: 'Vanillekipferl Schritt für Schritt', seite: 'youtube.com', art: 'Video' });
  await satz('juliane', 'lese_eintraege', { url: 'https://example.com/j', titel: 'Nur Juliane', art: 'Artikel', status: 'Neu', besitzer: ids.juliane });
  await p.keyboard.press('6');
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

  // --- Pinnwand und Suche ---
  const pins = async () => (await api('/api/collections/pinnwand/records', undefined, token.juliane, 'GET')).items;
  const sammlung = async (wer) => (await api('/api/collections/sammlungen/records', undefined, token[wer], 'GET')).items[0];
  const nadel = p.getByRole('button', { name: 'An die Pinnwand', exact: true });
  google.termine['lukas@example.com'].push({ id: 'konzert', summary: 'Konzert in Linz', start: { dateTime: um(plusTage(heute, 60), '19:00') }, end: { dateTime: um(plusTage(heute, 60), '21:00') }, location: 'Brucknerhaus' });
  for (const titel of ['Fotos sortieren', 'Keller ausräumen']) await satz('lukas', 'todo_aufgaben', { liste: eigen.id, titel, erstellt_am: jetzt });
  await satz('juliane', 'notizen', { titel: 'Kuchen für Lukas', text: 'Überraschung', erstellt_am: jetzt, geaendert_am: jetzt });
  await satz('juliane', 'notizen', { titel: 'Kuchenform', text: 'Liegt bei Oma', geteilt: true, erstellt_am: jetzt, geaendert_am: jetzt });
  await p.keyboard.press('2');
  const irgendwann = p.locator('.pin', { hasText: 'Irgendwann' });
  await irgendwann.getByRole('button', { name: 'Keller ausräumen abhaken' }).click();
  await bis(async () => (await finde('Keller ausräumen')).erledigt);
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => !(await finde('Keller ausräumen')).erledigt);
  await p.keyboard.press('/');
  await p.keyboard.type('brucknerhaus');
  await p.locator('dialog .t', { hasText: 'Konzert in Linz' }).click();
  await p.locator('.re').getByText('Brucknerhaus').waitFor();
  await nadel.click();
  await p.locator('.pin', { hasText: /60\s*Tage bis\s*Konzert in Linz/ }).waitFor();
  await bis(async () => (await pins()).some((x) => x.modul === 'kalender' && x.eintrag === 's:konzert'));
  schritt('Suche findet Termine weit voraus, angeheftet zählen sie die Tage, Irgendwann lässt sich abhaken');

  await p.keyboard.press('5');
  await zeile('Kuchenform').locator('.t').click();
  await nadel.click();
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => (await pins()).length === 1);
  // Hat Juliane denselben Eintrag eben angeheftet, ist das kein Fehler
  const form = await notiz('Kuchenform');
  await p.route('**/api/realtime', (r) => r.abort());
  await satz('juliane', 'pinnwand', { modul: 'notizen', eintrag: form.id, angelegt: jetzt });
  if (await nadel.getAttribute('aria-pressed') === 'false') await nadel.click();
  await p.locator('.nadel[aria-pressed=true]').waitFor();
  await p.unroute('**/api/realtime');
  assert.equal((await pins()).length, 2);
  await p.getByRole('button', { name: 'Suchen', exact: true }).click();
  await p.getByLabel('In allen Modulen suchen').fill('kuchen');
  await p.locator('dialog .z', { hasText: 'Kuchenform' }).waitFor();
  await p.locator('dialog .z', { hasText: 'Kuchen ohne Backen' }).waitFor();
  assert.equal(await p.locator('dialog', { hasText: 'Kuchen für Lukas' }).count(), 0);
  await bild('suche');
  await p.getByRole('button', { name: 'Als Sammlung an die Pinnwand' }).click();
  await p.getByLabel('Name der Sammlung').fill('Backen');
  await p.keyboard.press('Enter');
  await bis(async () => (await sammlung('lukas'))?.name === 'Backen');
  assert.equal(await sammlung('juliane'), undefined);
  await p.getByLabel('Auch für Juliane').check();
  await bis(async () => (await sammlung('juliane'))?.frage === 'kuchen');
  await p.getByRole('button', { name: 'Kuchen ohne Backen aus der Sammlung nehmen' }).click();
  await bis(async () => (await sammlung('lukas')).aus?.[0] === `leseliste/${neuer.id}`);
  await p.locator('.re .z', { hasText: 'Kuchen ohne Backen' }).waitFor({ state: 'detached' });
  await bild('sammlung');
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await p.locator('.re .z', { hasText: 'Kuchen ohne Backen' }).waitFor();
  await p.keyboard.press('2');
  await p.locator('.pin', { hasText: 'Backen' }).getByText('2 Einträge').waitFor();
  await p.locator('.pin', { hasText: 'Kuchenform' }).last().waitFor();
  await bild('pinnwand');
  await p.keyboard.press('/');
  await p.keyboard.type('Kuchen');
  await p.getByRole('button', { name: 'Sammlung „Backen“ öffnen' }).click();
  await p.locator('.re').getByRole('button', { name: 'Von der Pinnwand nehmen', exact: true }).click();
  await bis(async () => !(await sammlung('lukas')));
  await p.getByRole('button', { name: 'Rückgängig' }).click();
  await bis(async () => (await sammlung('lukas'))?.geteilt);
  await p.keyboard.press('2');
  await p.locator('.pin', { hasText: 'Kuchenform' }).last().hover();
  await p.getByRole('button', { name: 'Kuchenform von der Pinnwand nehmen' }).click();
  await bis(async () => (await pins()).length === 1);
  schritt('Anheften, Sammlung aufhängen, teilen, herausnehmen, abnehmen; Privates von Juliane bleibt unsichtbar');

  await p.keyboard.press('1');
  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Dunkel' }).click();
  await p.keyboard.press('5');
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
  await p.getByRole('button', { name: /^Pinnwand/ }).click();
  await p.locator('.pin').first().waitFor();
  await bild('schmal-pinnwand');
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
  await p.locator('.li .termin', { hasText: 'Oma zu Besuch' }).waitFor();
  schritt('Ohne Heimserver: letzter Stand zum Ansehen, auch nach Neuladen');

  await pbStarten();
  const web2 = await starten(PORT, PB);
  await p.locator('.off').waitFor({ state: 'detached', timeout: 40000 });
  await bis(async () => (await lesen(paket.id)).beschreibung === 'offline getippt');
  schritt('Verbindung kommt von selbst wieder, angefangener Text wird gespeichert');

  await p.getByRole('button', { name: /^Kalender/ }).first().click();
  await p.getByRole('button', { name: 'Kalender auswählen' }).click();
  await p.getByRole('button', { name: 'Von Google trennen' }).click();
  await p.getByRole('button', { name: 'Ja, trennen' }).click();
  await p.getByText('Mit deinem Google Kalender verbinden').waitFor();
  assert.equal(google.widerrufen, 1);
  assert.equal((await api('/api/collections/google_zugang/records', undefined, chef, 'GET')).items.length, 0);
  schritt('Kalender trennen gibt den Zugang bei Google zurück und löscht ihn');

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
  if (bilder) await browser.contexts()[0]?.pages()[0]?.screenshot({ path: join(bilder, 'abbruch.png') });
  throw f;
} finally {
  await browser.close();
  google.close();
  pb.kill();
  web.closeAllConnections();
  web.close();
  rmSync(ordner, { recursive: true, force: true });
}
