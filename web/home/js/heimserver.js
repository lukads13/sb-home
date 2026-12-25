// Zugriff auf PocketBase am Heimserver. Caddy reicht /api auf derselben Adresse weiter, darum
// genügen relative Adressen und es gibt keine CORS-Fragen.

export const PROFILE = [
  { name: 'Lukas', konto: 'lukas@heimserver.lan' },
  { name: 'Juliane', konto: 'juliane@heimserver.lan' },
];

const SPEICHER = 'sbhome_anmeldung';
const TAG_MS = 86400000;

export class HeimserverFehler extends Error {
  /** status 0 = nicht erreichbar */
  constructor(text, status = 0) {
    super(text);
    this.status = status;
  }
}

export class Heimserver {
  constructor(speicher = globalThis.localStorage) {
    this.speicher = speicher;
    this.aufAbgemeldet = () => {};
    let gemerkt = null;
    try {
      gemerkt = JSON.parse(speicher?.getItem(SPEICHER) || 'null');
    } catch { /* unlesbar: neu anmelden */ }
    this.token = gemerkt?.token || null;
    this.nutzer = gemerkt?.nutzer || null;
    this.profil = gemerkt?.profil || null;
    this.erneuertAm = gemerkt?.erneuertAm || 0;
  }

  get angemeldet() {
    return !!this.token && !!this.nutzer;
  }

  merken() {
    const { token, nutzer, profil, erneuertAm } = this;
    if (token) this.speicher?.setItem(SPEICHER, JSON.stringify({ token, nutzer, profil, erneuertAm }));
    else this.speicher?.removeItem(SPEICHER);
  }

  async anfrage(pfad, { methode = 'GET', felder } = {}) {
    const token = this.token;
    const kopf = { Accept: 'application/json' };
    if (felder) kopf['Content-Type'] = 'application/json';
    if (token) kopf.Authorization = token;
    let antwort;
    try {
      antwort = await fetch(pfad, {
        method: methode,
        headers: kopf,
        body: felder ? JSON.stringify(felder) : undefined,
        cache: 'no-store',
        signal: AbortSignal.timeout(20000),
      });
    } catch {
      throw new HeimserverFehler('Der Heimserver ist nicht erreichbar. Läuft Tailscale auf diesem Gerät?');
    }
    // Caddy meldet so, dass PocketBase gerade nicht läuft
    if ([502, 503, 504].includes(antwort.status)) throw new HeimserverFehler('Der Heimserver ist nicht erreichbar.');
    if (antwort.status === 204) return null;
    const daten = await antwort.json().catch(() => null);
    if (!antwort.ok) {
      if (antwort.status === 401 && token && token === this.token) this.abmelden();
      throw new HeimserverFehler(daten?.message || `Fehler ${antwort.status}`, antwort.status);
    }
    return daten;
  }

  async anmelden(profil, passwort) {
    const p = PROFILE.find((x) => x.name === profil);
    if (!p) throw new HeimserverFehler('Unbekanntes Profil.', 400);
    try {
      const d = await this.anfrage('/api/collections/users/auth-with-password', {
        methode: 'POST',
        felder: { identity: p.konto, password: passwort },
      });
      this.uebernehmen(d, p.name);
    } catch (f) {
      if (f.status === 400) throw new HeimserverFehler('Das Passwort passt nicht zu diesem Profil.', 400);
      throw f;
    }
  }

  uebernehmen(d, profil = this.profil) {
    this.token = d.token;
    this.nutzer = { id: d.record.id };
    this.profil = profil;
    this.erneuertAm = Date.now();
    this.merken();
  }

  /** Verlängert die Anmeldung höchstens einmal am Tag (sonst läuft sie nach 5 Tagen ab). */
  async erneuern() {
    if (!this.angemeldet || Date.now() - this.erneuertAm < TAG_MS) return;
    const token = this.token;
    const d = await this.anfrage('/api/collections/users/auth-refresh', { methode: 'POST' });
    if (token === this.token) this.uebernehmen(d);
  }

  abmelden() {
    this.token = null;
    this.nutzer = null;
    this.merken();
    this.aufAbgemeldet();
  }

  /** Alle Datensätze einer Sammlung, Seite für Seite. */
  async alle(sammlung) {
    const ergebnis = [];
    for (let seite = 1; ; seite++) {
      const q = new URLSearchParams({ page: String(seite), perPage: '500', skipTotal: '1', sort: 'id' });
      const d = await this.anfrage(`/api/collections/${sammlung}/records?${q}`);
      ergebnis.push(...d.items);
      if (d.items.length < 500) return ergebnis;
    }
  }

  anlegen(sammlung, felder) {
    return this.anfrage(`/api/collections/${sammlung}/records`, { methode: 'POST', felder });
  }

  aendern(sammlung, id, felder) {
    return this.anfrage(`/api/collections/${sammlung}/records/${encodeURIComponent(id)}`, { methode: 'PATCH', felder });
  }

  loeschen(sammlung, id) {
    return this.anfrage(`/api/collections/${sammlung}/records/${encodeURIComponent(id)}`, { methode: 'DELETE' });
  }

  /**
   * Hält eine Leitung offen, über die PocketBase Änderungen meldet. `aufVerbunden` kommt nach jedem
   * Verbinden, also auch nach einer Unterbrechung. Gibt eine Funktion zum Schließen zurück.
   */
  mithoeren(sammlungen, aufEreignis, aufVerbunden, aufUnterbrochen) {
    const quelle = new EventSource('/api/realtime');
    quelle.addEventListener('PB_CONNECT', async (v) => {
      try {
        const { clientId } = JSON.parse(v.data);
        await this.anfrage('/api/realtime', { methode: 'POST', felder: { clientId, subscriptions: sammlungen.map((s) => `${s}/*`) } });
        aufVerbunden();
      } catch {
        aufUnterbrochen();
      }
    });
    for (const s of sammlungen) {
      quelle.addEventListener(`${s}/*`, (v) => {
        const { action, record } = JSON.parse(v.data);
        aufEreignis(s, action, record);
      });
    }
    quelle.onerror = () => aufUnterbrochen();
    return () => quelle.close();
  }
}
