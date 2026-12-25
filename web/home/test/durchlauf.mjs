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
const PB = 'http://127.0.0.1:18090';
const SEITE = 'http://localhost:18080/home/';
const PASSWORT = 'nur-zum-testen-1';
const ordner = mkdtempSync(join(tmpdir(), 'sbhome-'));
cpSync(fileURLToPath(new URL('../../../server/pocketbase', import.meta.url)), ordner, { recursive: true });
if (bilder) mkdirSync(bilder, { recursive: true });

const args = [`--dir=${ordner}/pb_data`, `--migrationsDir=${ordner}/pb_migrations`, `--hooksDir=${ordner}/pb_hooks`];
execFileSync(pocketbase, ['superuser', 'upsert', 'test@test.lan', PASSWORT, ...args], { stdio: 'ignore' });
let pb;
async function pbStarten() {
  pb = spawn(pocketbase, ['serve', '--http=127.0.0.1:18090', ...args], { stdio: 'ignore' });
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
const web = await starten(18080, PB);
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
  await p.locator('.re h1', { hasText: 'Paket abholen' }).waitFor();
  assert.match(await p.locator('.re').innerText(), /<b>mitnehmen<\/b>/);
  await bild('eintrag');
  await p.goBack();
  await p.getByText('Die nächsten Tage').waitFor();
  await p.goForward();
  await p.locator('.re h1', { hasText: 'Paket abholen' }).waitFor();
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

  await p.keyboard.press('1');
  await p.getByRole('button', { name: 'Einstellungen' }).click();
  await p.getByRole('button', { name: 'Dunkel' }).click();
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
  await p.locator('.re h1').waitFor();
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
  await p.waitForFunction(() => navigator.serviceWorker.controller);
  web.closeAllConnections();
  await new Promise((r) => web.close(r));
  await p.reload();
  await zeile('Paket holen').first().waitFor();
  await p.locator('.off').waitFor({ timeout: 15000 });
  schritt('Ohne Heimserver: letzter Stand zum Ansehen, auch nach Neuladen');

  await pbStarten();
  const web2 = await starten(18080, PB);
  await p.locator('.off').waitFor({ state: 'detached', timeout: 40000 });
  schritt('Verbindung kommt von selbst wieder');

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
