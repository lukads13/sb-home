// Kleiner Server zum Ausprobieren am PC: liefert die Seite unter /home/ aus und reicht /api an eine
// PocketBase weiter, so wie Caddy am Heimserver.
//   node test/server.mjs [Port] [Adresse der PocketBase]
import { createReadStream, existsSync, statSync } from 'node:fs';
import http from 'node:http';
import { extname, join, normalize } from 'node:path';
import { fileURLToPath } from 'node:url';

const ARTEN = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.webmanifest': 'application/manifest+json', '.woff2': 'font/woff2' };
const wurzel = fileURLToPath(new URL('..', import.meta.url));

export function starten(port = 8080, pocketbase = 'http://127.0.0.1:8090') {
  const server = http.createServer((anfrage, antwort) => {
    const pfad = decodeURIComponent(new URL(anfrage.url, 'http://x').pathname);
    if (pfad.startsWith('/api/')) {
      const weiter = http.request(pocketbase + anfrage.url, { method: anfrage.method, headers: anfrage.headers }, (r) => {
        antwort.writeHead(r.statusCode, r.headers);
        r.pipe(antwort);
      });
      weiter.on('error', () => (antwort.headersSent ? antwort.destroy() : antwort.writeHead(502).end()));
      antwort.on('close', () => weiter.destroy());
      anfrage.pipe(weiter);
      return;
    }
    if (!pfad.startsWith('/home/')) return void antwort.writeHead(302, { Location: '/home/' }).end();
    let datei = join(wurzel, normalize(pfad.slice('/home/'.length)));
    if (existsSync(datei) && statSync(datei).isDirectory()) datei = join(datei, 'index.html');
    if (!datei.startsWith(wurzel) || !existsSync(datei)) return void antwort.writeHead(404).end();
    antwort.writeHead(200, { 'Content-Type': ARTEN[extname(datei)] || 'text/plain; charset=utf-8', 'Cache-Control': 'no-cache' });
    createReadStream(datei).pipe(antwort);
  });
  return new Promise((ja) => server.listen(port, '127.0.0.1', () => ja(server)));
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const [port = '8080', pb] = process.argv.slice(2);
  await starten(Number(port), pb);
  console.log(`http://localhost:${port}/home/`);
}
