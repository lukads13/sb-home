// Ein kleines Google zum Testen: Anmeldung, Token und die paar Aufrufe der Calendar API, die der
// Heimserver braucht. Stimmt jeder Anmeldung sofort zu.
import { randomUUID } from 'node:crypto';
import http from 'node:http';

export function googleStarten(port) {
  const g = { geheimnis: 'geheim-1', kalender: [], termine: {}, tokens: new Set(), auffrischen: new Set(), widerrufen: 0, ablehnen: false, beendet: false };
  let codes = new Map();
  const server = http.createServer(async (anfrage, antwort) => {
    const url = new URL(anfrage.url, `http://localhost:${port}`);
    let text = '';
    for await (const t of anfrage) text += t;
    const json = (status, daten) => antwort.writeHead(status, { 'Content-Type': 'application/json' }).end(JSON.stringify(daten));
    const q = url.searchParams;

    if (url.pathname === '/o/oauth2/v2/auth') {
      const ziel = new URL(q.get('redirect_uri'));
      ziel.searchParams.set('state', q.get('state'));
      if (g.ablehnen) ziel.searchParams.set('error', 'access_denied');
      else {
        const code = randomUUID();
        codes.set(code, { redirect: q.get('redirect_uri'), scope: q.get('scope'), offline: q.get('access_type') === 'offline' && q.get('prompt') === 'consent' });
        ziel.searchParams.set('code', code);
      }
      return antwort.writeHead(302, { Location: ziel.href }).end();
    }
    if (url.pathname === '/token') {
      const f = new URLSearchParams(text);
      if (f.get('client_secret') !== g.geheimnis) return json(401, { error: 'invalid_client' });
      const token = `zugang-${randomUUID()}`;
      const gut = { access_token: token, expires_in: 3600, token_type: 'Bearer' };
      if (f.get('grant_type') === 'refresh_token') {
        if (g.beendet || !g.auffrischen.has(f.get('refresh_token'))) return json(400, { error: 'invalid_grant' });
        g.tokens.add(token);
        return json(200, gut);
      }
      const c = codes.get(f.get('code'));
      codes.delete(f.get('code'));
      if (!c || c.redirect !== f.get('redirect_uri')) return json(400, { error: 'invalid_grant' });
      const auffrischen = `auffrischen-${randomUUID()}`;
      g.tokens.add(token);
      g.auffrischen.add(auffrischen);
      return json(200, { ...gut, scope: c.scope, ...(c.offline && { refresh_token: auffrischen }) });
    }
    if (url.pathname === '/revoke') {
      if (g.auffrischen.delete(new URLSearchParams(text).get('token'))) g.widerrufen++;
      return json(200, {});
    }
    if (!g.tokens.has((anfrage.headers.authorization || '').replace('Bearer ', ''))) return json(401, { error: { code: 401, message: 'Invalid Credentials' } });
    if (url.pathname === '/calendar/v3/users/me/calendarList') return json(200, { items: g.kalender });
    const m = url.pathname.match(/^\/calendar\/v3\/calendars\/([^/]+)\/events$/);
    const alle = m && g.termine[decodeURIComponent(m[1])];
    if (!alle) return json(404, { error: { code: 404, message: 'Not Found' } });
    const zeit = (z) => Date.parse(z.dateTime || z.date);
    const passend = alle.filter((t) => zeit(t.end) > Date.parse(q.get('timeMin')) && zeit(t.start) < Date.parse(q.get('timeMax')));
    // Seitenweise, damit auch das Blättern geprüft ist
    const ab = Number(q.get('pageToken') || 0);
    return json(200, { defaultReminders: [{ method: 'popup', minutes: 30 }], items: passend.slice(ab, ab + 2), ...(passend.length > ab + 2 && { nextPageToken: String(ab + 2) }) });
  });
  return new Promise((ja) => server.listen(port, () => ja(Object.assign(g, { close: () => { server.closeAllConnections(); server.close(); } }))));
}
