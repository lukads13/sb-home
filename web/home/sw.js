// Damit sich die Seite auch öffnet, wenn der Heimserver weg ist. Mit Verbindung kommt immer die neue
// Fassung vom Heimserver; der Vorrat dient nur als Rückfall. Anfragen an /api gehen hier nie durch.
const VORRAT = 'sbhome-seite';
const DATEIEN = [
  './',
  'style.css',
  'icon.svg',
  'manifest.webmanifest',
  'editor/bruecke.js',
  'editor/editor.js',
  'editor/index.html',
  'editor/style.css',
  'js/ansicht.js',
  'js/app.js',
  'js/aufgaben.js',
  'js/aussehen.js',
  'js/bibliothek.js',
  'js/daten.js',
  'js/heimserver.js',
  'js/kalender.js',
  'js/kiste.js',
  'js/notizen.js',
  'js/pinnwand.js',
  'js/schreiber.js',
  'js/teile.js',
  'js/textfeld.js',
  'js/weg.js',
  'js/fremd/hooks.js',
  'js/fremd/htm.js',
  'js/fremd/preact.js',
  'js/logik/bibliothek.js',
  'js/logik/datum.js',
  'js/logik/erinnern.js',
  'js/logik/kalender.js',
  'js/logik/neu.js',
  'js/logik/notizen.js',
  'js/logik/suche.js',
  'js/logik/termin.js',
  'js/logik/todo.js',
  'js/logik/wiederholung.js',
  'js/seiten/anmelden.js',
  'js/seiten/aufgabe.js',
  'js/seiten/bibliothek.js',
  'js/seiten/einstellungen.js',
  'js/seiten/heute.js',
  'js/seiten/kalender.js',
  'js/seiten/neu.js',
  'js/seiten/notiz.js',
  'js/seiten/notizen.js',
  'js/seiten/pinnwand.js',
  'js/seiten/todo.js',
  'schrift/figtree-latin-wght-normal.woff2',
  'schrift/figtree-latin-ext-wght-normal.woff2',
  'schrift/gabarito-latin-wght-normal.woff2',
  'schrift/gabarito-latin-ext-wght-normal.woff2',
];
const WARTEN_MS = 4000;

self.addEventListener('install', (v) => {
  v.waitUntil(caches.open(VORRAT).then((c) => c.addAll(DATEIEN.map((d) => new Request(d, { cache: 'reload' })))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', (v) => v.waitUntil(self.clients.claim()));

async function holen(anfrage) {
  const vorrat = await caches.open(VORRAT);
  const netz = fetch(anfrage).then(async (antwort) => {
    if (antwort.ok) await vorrat.put(anfrage, antwort.clone());
    return antwort;
  });
  const zuSpaet = new Promise((_, nein) => setTimeout(nein, WARTEN_MS, new Error('zu langsam')));
  try {
    const antwort = await Promise.race([netz, zuSpaet]);
    if (antwort.status < 500) return antwort;
    return (await vorrat.match(anfrage, { ignoreSearch: true })) || antwort;
  } catch {
    netz.catch(() => {});
    return (await vorrat.match(anfrage, { ignoreSearch: true })) || netz;
  }
}

self.addEventListener('fetch', (v) => {
  const url = new URL(v.request.url);
  if (v.request.method === 'GET' && url.href.startsWith(self.registration.scope)) v.respondWith(holen(v.request));
});
