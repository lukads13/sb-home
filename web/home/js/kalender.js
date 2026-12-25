// Termine aus Google, geholt über den Heimserver. Geladen wird monatsweise je Kalender; was schon da
// war, bleibt zu sehen, bis Neues kommt, auch ohne Verbindung. Änderungen gehen gleich an Google.
import { einordnen, monateVon } from './logik/kalender.js';
import { plusTage, tagVon } from './logik/datum.js';
import { HeimserverFehler } from './heimserver.js';

const ALT_MS = 5 * 60000;
const JAHR_ALT_MS = 60 * 60000;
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
    /** Für Suche und Pinnwand: je Kalender die Termine von einem Jahr zurück bis gut ein Jahr voraus, ohne Einzelheiten */
    this.jahr = {};
    this.jahrHolt = false;
    this.fehler = '';
    this.listeAm = 0;
    this.holt = null;
    this.unterwegs = new Set();
    this.bewegung = 0;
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
      this.jahr = alt.jahr || {};
      this.daten.melden();
    });
    return this.gelesen;
  }

  merken() {
    this.kiste.schreiben(this.platz, { kalender: this.stand, monate: this.monate, jahr: this.jahr });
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
      if (!stand.verbunden) this.monate = this.jahr = {};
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
      let vorher;
      let termine;
      // Hat man beim Laden etwas geändert, ist die Antwort vielleicht schon alt
      do {
        vorher = this.bewegung;
        ({ termine } = await this.server.anfrage(`/api/kalender/termine?${q}`));
        if (lauf !== this.lauf) return;
      } while (vorher !== this.bewegung);
      this.monate = { ...this.monate, [m]: { ...this.monate[m], [kalender]: { am: Date.now(), termine: termine.map((t) => einordnen(t, kalender)) } } };
      this.aufraeumen();
      this.merken();
      this.daten.melden();
    } finally {
      if (lauf === this.lauf) this.unterwegs.delete(name);
    }
  }

  /** Holt das Jahr nach, wenn es fehlt oder älter als eine Stunde ist. */
  async jahrBrauchen() {
    const lauf = this.lauf;
    await this.aufwachen();
    if (lauf !== this.lauf || this.daten.offline || this.jahrHolt) return;
    this.jahrHolt = true;
    try {
      if (Date.now() - this.listeAm > ALT_MS) await this.listeHolen();
      const fehlt = this.verbunden ? this.sichtbare().filter((k) => Date.now() - (this.jahr[k.id]?.am || 0) > JAHR_ALT_MS) : [];
      this.daten.melden();
      const heute = tagVon(new Date());
      const q = { von: `${plusTage(heute, -365)}T00:00:00Z`, bis: `${plusTage(heute, 400)}T00:00:00Z`, kurz: '1' };
      await Promise.all(fehlt.map(async ({ id }) => {
        const vorher = this.bewegung;
        const { termine } = await this.server.anfrage(`/api/kalender/termine?${new URLSearchParams({ kalender: id, ...q })}`);
        // Hat man inzwischen etwas geändert, gilt das hier nur bis zum nächsten Mal
        if (lauf === this.lauf) this.jahr = { ...this.jahr, [id]: { am: vorher === this.bewegung ? Date.now() : 0, termine: termine.map((t) => einordnen(t, id)) } };
      }));
      if (lauf === this.lauf && fehlt.length) this.merken();
    } catch (f) {
      if (lauf === this.lauf) await this.gescheitert(f);
    } finally {
      if (lauf === this.lauf) {
        this.jahrHolt = false;
        this.daten.melden();
      }
    }
  }

  jahrTermine() {
    return this.verbunden ? this.sichtbare().flatMap((k) => this.jahr[k.id]?.termine || []) : [];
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

  /** Kalender zum Eintragen, der eigene zuerst. */
  schreibbare() {
    return (this.stand?.kalender || []).filter((k) => k.schreibbar).sort((a, b) => b.haupt - a.haupt);
  }

  /** Schickt eine Änderung an Google und zeigt danach, was dort steht. */
  async senden(kalender, id, tun) {
    if (this.daten.offline) throw new HeimserverFehler('Geht wieder, sobald der Heimserver erreichbar ist.');
    const lauf = this.lauf;
    try {
      const roh = await tun();
      if (lauf === this.lauf) this.einsetzen(kalender, id || roh.id, roh);
      return roh && einordnen(roh, kalender);
    } catch (f) {
      if (lauf === this.lauf) {
        // Vielleicht hat sich der Termin anderswo geändert, dann soll der neue Stand zu sehen sein
        if (f.status === 0) this.daten.pruefen();
        else {
          this.neuLaden();
          for (const m of Object.keys(this.monate)) this.monatHolen(m, kalender).catch(() => {});
        }
        this.daten.melden();
      }
      throw f;
    }
  }

  einsetzen(kalender, id, roh) {
    this.bewegung++;
    const t = roh && einordnen(roh, kalender);
    this.monate = Object.fromEntries(Object.entries(this.monate).map(([m, k]) => {
      if (!k[kalender]) return [m, k];
      const ohne = k[kalender].termine.filter((x) => x.id !== id);
      const hier = t && t.tagVon.slice(0, 7) <= m && t.tagBis.slice(0, 7) >= m;
      return [m, { ...k, [kalender]: { ...k[kalender], termine: hier ? [...ohne, t] : ohne } }];
    }));
    const j = this.jahr[kalender];
    if (j) this.jahr = { ...this.jahr, [kalender]: { ...j, termine: [...j.termine.filter((x) => x.id !== id), ...(t ? [t] : [])] } };
    this.merken();
    this.daten.melden();
  }

  anlegen(kalender, felder) {
    return this.senden(kalender, null, () => this.server.anfrage('/api/kalender/termin', { methode: 'POST', felder: { ...felder, kalender } }));
  }

  aendern(t, felder) {
    return this.senden(t.kalender, t.id, () => this.server.anfrage('/api/kalender/termin', { methode: 'PATCH', felder: { ...felder, kalender: t.kalender, id: t.id, etag: t.etag } }));
  }

  loeschen(t) {
    const q = new URLSearchParams({ kalender: t.kalender, id: t.id, etag: t.etag });
    return this.senden(t.kalender, t.id, () => this.server.anfrage(`/api/kalender/termin?${q}`, { methode: 'DELETE' }));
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
    this.monate = this.jahr = {};
    this.stand = null;
    await this.listeHolen();
  }
}
