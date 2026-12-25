// Termine aus Google, geholt über den Heimserver. Geladen wird monatsweise je Kalender; was schon da
// war, bleibt zu sehen, bis Neues kommt, auch ohne Verbindung.
import { einordnen, monateVon } from './logik/kalender.js';
import { plusTage, tagVon } from './logik/datum.js';

const ALT_MS = 5 * 60000;
const NICHT_VERBUNDEN = 428;

export class Kalender {
  constructor(daten, kiste, speicher = globalThis.localStorage) {
    this.daten = daten;
    this.kiste = kiste;
    this.speicher = speicher;
    this.zuruecksetzen();
  }

  zuruecksetzen() {
    this.lauf = {};
    /** null, solange unbekannt ist, ob Google verbunden ist */
    this.stand = null;
    this.monate = {};
    this.fehler = '';
    this.listeAm = 0;
    this.holt = null;
    this.unterwegs = new Set();
    this.gelesen = null;
  }

  get verbunden() {
    return !!this.stand?.verbunden;
  }

  get server() {
    return this.daten.server;
  }

  get platz() {
    return `${this.server.nutzer?.id}/kalender`;
  }

  /** Der letzte Stand aus diesem Browser, höchstens einmal je Anmeldung. */
  aufwachen() {
    const lauf = this.lauf;
    this.gelesen ||= this.kiste.lesen(this.platz).then((alt) => {
      if (lauf !== this.lauf || !alt || this.stand) return;
      this.stand = alt.kalender;
      this.monate = alt.monate;
      this.daten.melden();
    });
    return this.gelesen;
  }

  merken() {
    this.kiste.schreiben(this.platz, { kalender: this.stand, monate: this.monate });
  }

  /** Sorgt dafür, dass die Termine von `von` bis `bis` da und nicht älter als fünf Minuten sind. */
  async brauchen(von, bis) {
    const lauf = this.lauf;
    await this.aufwachen();
    if (lauf !== this.lauf || this.daten.offline) return;
    try {
      if (Date.now() - this.listeAm > ALT_MS) await this.listeHolen();
      if (lauf !== this.lauf || !this.verbunden) return;
      await Promise.all(monateVon(von, bis).flatMap((m) => this.sichtbare().map((k) => this.monatHolen(m, k.id))));
    } catch (f) {
      if (lauf === this.lauf) await this.gescheitert(f);
    }
  }

  async gescheitert(f) {
    if (f.status === 0) return void this.daten.pruefen();
    if (f.status === NICHT_VERBUNDEN) {
      this.listeAm = 0;
      return void this.listeHolen().catch(() => {});
    }
    this.fehler = f.message;
    this.daten.melden();
  }

  listeHolen() {
    const lauf = this.lauf;
    this.holt ||= this.server.anfrage('/api/kalender/liste').then((stand) => {
      if (lauf !== this.lauf) return;
      this.stand = stand;
      this.listeAm = Date.now();
      this.fehler = '';
      if (!stand.verbunden) this.monate = {};
      this.merken();
      this.daten.melden();
    }).finally(() => {
      if (lauf === this.lauf) this.holt = null;
    });
    return this.holt;
  }

  async monatHolen(m, kalender) {
    const lauf = this.lauf;
    const name = `${m} ${kalender}`;
    if (this.unterwegs.has(name) || Date.now() - (this.monate[m]?.[kalender]?.am || 0) < ALT_MS) return;
    this.unterwegs.add(name);
    try {
      // Je einen Tag Rand, weil ganztägige Termine in der Zeitzone des Kalenders zählen
      const grenze = (tag) => new Date(`${tag}T00:00:00Z`).toISOString();
      const q = new URLSearchParams({ kalender, von: grenze(plusTage(`${m}-01`, -1)), bis: grenze(plusTage(`${plusTage(`${m}-28`, 4).slice(0, 7)}-01`, 1)) });
      const { termine } = await this.server.anfrage(`/api/kalender/termine?${q}`);
      if (lauf !== this.lauf) return;
      this.monate = { ...this.monate, [m]: { ...this.monate[m], [kalender]: { am: Date.now(), termine: termine.map((t) => einordnen(t, kalender)) } } };
      this.aufraeumen();
      this.merken();
      this.daten.melden();
    } finally {
      if (lauf === this.lauf) this.unterwegs.delete(name);
    }
  }

  /** Im Browser bleibt, was um heute liegt, dazu zuletzt Angesehenes. */
  aufraeumen() {
    const alle = Object.keys(this.monate);
    if (alle.length <= 8) return;
    const am = (m) => Math.max(...Object.values(this.monate[m]).map((x) => x.am));
    const heute = tagVon(new Date()).slice(0, 7);
    const weg = alle.filter((m) => m !== heute).sort((a, b) => am(a) - am(b))[0];
    const { [weg]: _, ...rest } = this.monate;
    this.monate = rest;
  }

  /** Eigene Auswahl in diesem Browser; ohne sie gilt, was in Google Kalender angehakt ist. */
  auswahl() {
    try {
      return JSON.parse(this.speicher.getItem(`sbhome_kalender_${this.server.nutzer?.id}`)) || {};
    } catch {
      return {};
    }
  }

  istSichtbar(k) {
    return this.auswahl()[k.id] ?? k.sichtbar;
  }

  sichtbarSetzen(id, ja) {
    this.speicher.setItem(`sbhome_kalender_${this.server.nutzer?.id}`, JSON.stringify({ ...this.auswahl(), [id]: ja }));
    this.daten.melden();
  }

  sichtbare() {
    const wahl = this.auswahl();
    return (this.stand?.kalender || []).filter((k) => wahl[k.id] ?? k.sichtbar);
  }

  kalenderVon(t) {
    return this.stand?.kalender.find((k) => k.id === t.kalender);
  }

  /** Alle geladenen Termine der gezeigten Kalender, jeder einmal, mit seiner Farbe. */
  termine() {
    if (!this.verbunden) return [];
    const einmal = new Map();
    for (const k of this.sichtbare()) {
      for (const m of Object.values(this.monate)) {
        for (const t of m[k.id]?.termine || []) einmal.set(`${k.id} ${t.id}`, { ...t, farbe: t.farbe || k.farbe });
      }
    }
    return [...einmal.values()];
  }

  /** Sind alle Monate schon einmal geladen? */
  da(von, bis) {
    return monateVon(von, bis).every((m) => this.sichtbare().every((k) => this.monate[m]?.[k.id]));
  }

  neuLaden() {
    this.listeAm = 0;
    this.monate = Object.fromEntries(Object.entries(this.monate).map(([m, k]) => [m, Object.fromEntries(Object.entries(k).map(([id, x]) => [id, { ...x, am: 0 }]))]));
  }

  /** Adresse bei Google, zu der der Browser jetzt gehen soll. */
  async verbinden(felder = {}) {
    return (await this.server.anfrage('/api/kalender/verbinden', { methode: 'POST', felder })).url;
  }

  async trennen() {
    await this.server.anfrage('/api/kalender/verbindung', { methode: 'DELETE' });
    this.monate = {};
    this.stand = null;
    await this.listeHolen();
  }
}
