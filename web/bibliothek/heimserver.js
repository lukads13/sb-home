// Zugriff auf PocketBase am Heimserver. Die Seite liegt auf demselben Server (pb_public),
// darum genügen relative Adressen und es gibt keine CORS-Fragen.

export const PROFILE = [
  { name: 'Lukas', konto: 'lukas@heimserver.lan' },
  { name: 'Juliane', konto: 'juliane@heimserver.lan' },
];

const SPEICHER = 'bibliothek_anmeldung';

export class HeimserverFehler extends Error {
  constructor(text, status = 0) {
    super(text);
    this.status = status;
  }
}

export class Heimserver {
  constructor(basis = '', speicher = globalThis.localStorage) {
    this.basis = basis;
    this.speicher = speicher;
    const gemerkt = JSON.parse(speicher?.getItem(SPEICHER) || 'null');
    this.token = gemerkt?.token || null;
    this.nutzer = gemerkt?.nutzer || null;
    this.profil = gemerkt?.profil || null;
  }

  get angemeldet() {
    return !!this.token && !!this.nutzer;
  }

  merken() {
    if (!this.speicher) return;
    if (this.token) this.speicher.setItem(SPEICHER, JSON.stringify({ token: this.token, nutzer: this.nutzer, profil: this.profil }));
    else this.speicher.removeItem(SPEICHER);
  }

  async anfrage(pfad, { methode = 'GET', felder } = {}) {
    const kopf = { Accept: 'application/json' };
    if (felder) kopf['Content-Type'] = 'application/json';
    if (this.token) kopf.Authorization = this.token;
    let antwort;
    try {
      antwort = await fetch(this.basis + pfad, { method: methode, headers: kopf, body: felder ? JSON.stringify(felder) : undefined });
    } catch {
      throw new HeimserverFehler('Der Heimserver ist nicht erreichbar. Läuft Tailscale am PC?');
    }
    if (antwort.status === 204) return null;
    const daten = await antwort.json().catch(() => null);
    if (!antwort.ok) {
      if (antwort.status === 401) this.abmelden();
      throw new HeimserverFehler(daten?.message || `Fehler ${antwort.status}`, antwort.status);
    }
    return daten;
  }

  async anmelden(profil, passwort) {
    const p = PROFILE.find((x) => x.name === profil);
    if (!p) throw new HeimserverFehler('Unbekanntes Profil.');
    try {
      const d = await this.anfrage('/api/collections/users/auth-with-password', {
        methode: 'POST',
        felder: { identity: p.konto, password: passwort },
      });
      this.token = d.token;
      this.nutzer = { id: d.record.id };
      this.profil = p.name;
      this.merken();
    } catch (f) {
      if (f.status === 400) throw new HeimserverFehler('Das Passwort passt nicht zu diesem Profil.', 400);
      throw f;
    }
  }

  /** Verlängert die Anmeldung (sonst läuft sie nach 5 Tagen ab). */
  async erneuern() {
    const d = await this.anfrage('/api/collections/users/auth-refresh', { methode: 'POST' });
    this.token = d.token;
    this.nutzer = { id: d.record.id };
    this.merken();
  }

  abmelden() {
    this.token = null;
    this.nutzer = null;
    this.merken();
  }

  /** Alle Datensätze einer Sammlung, Seite für Seite. */
  async alle(sammlung, felder) {
    const ergebnis = [];
    for (let seite = 1; ; seite++) {
      const q = new URLSearchParams({ page: String(seite), perPage: '500', skipTotal: '1', fields: felder });
      const d = await this.anfrage(`/api/collections/${sammlung}/records?${q}`);
      ergebnis.push(...d.items);
      if (d.items.length < 500) return ergebnis;
    }
  }

  holen(sammlung, id, felder) {
    return this.anfrage(`/api/collections/${sammlung}/records/${encodeURIComponent(id)}?fields=${encodeURIComponent(felder)}`);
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
}
