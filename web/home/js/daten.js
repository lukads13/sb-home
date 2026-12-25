// Der Stand aller Module im Browser. Änderungen sind sofort zu sehen und gehen gleich an den
// Heimserver. Lehnt er ab oder ist er weg, kommt der alte Stand zurück und der Aufrufer erfährt es.
import { HeimserverFehler } from './heimserver.js';

export const SAMMLUNGEN = ['todo_listen', 'todo_aufgaben', 'todo_mein_tag', 'notizen', 'labels', 'lese_eintraege', 'lese_notizen', 'pinnwand', 'sammlungen'];
const ZEICHEN = 'abcdefghijklmnopqrstuvwxyz0123456789';
const NEU_VERSUCHEN_MS = 20000;

/** Id wie sie PocketBase erwartet: 15 Zeichen a-z0-9. */
export function neueId() {
  let id = '';
  while (id.length < 15) {
    for (const b of crypto.getRandomValues(new Uint8Array(24))) if (b < 252 && id.length < 15) id += ZEICHEN[b % 36];
  }
  return id;
}

const gleich = (a, b) => a === b || JSON.stringify(a) === JSON.stringify(b);
const leer = () => Object.fromEntries(SAMMLUNGEN.map((s) => [s, []]));

export class Daten {
  constructor(server, kiste) {
    this.server = server;
    this.kiste = kiste;
    this.zuhoerer = new Set();
    this.zuruecksetzen();
  }

  zuruecksetzen() {
    this.stoppen?.();
    this.stoppen = null;
    clearTimeout(this.wecker);
    clearTimeout(this.merker);
    this.stand = leer();
    this.offline = false;
    this.geladenAm = null;
    /** Seit dem Öffnen der Seite einmal vom Heimserver geladen. */
    this.frisch = false;
    this.unterwegs = new Map();
    this.schlange = new Map();
    this.bewegung = 0;
    this.lauf = {};
  }

  abonnieren(f) {
    this.zuhoerer.add(f);
    return () => this.zuhoerer.delete(f);
  }

  melden() {
    for (const f of this.zuhoerer) f();
  }

  async starten() {
    const lauf = this.lauf;
    const nutzer = this.server.nutzer.id;
    const alt = await this.kiste.lesen(nutzer);
    if (lauf !== this.lauf) return;
    if (alt && !this.geladenAm) {
      this.stand = { ...leer(), ...alt.stand };
      this.geladenAm = alt.geladenAm;
      this.melden();
    }
    await this.server.erneuern().catch(() => {});
    if (lauf === this.lauf) this.verbinden();
  }

  /** Öffnet die Leitung zum Heimserver; sie lädt nach jedem Verbinden den vollen Stand. */
  verbinden() {
    this.stoppen?.();
    const lauf = this.lauf;
    this.stoppen = this.server.mithoeren(
      SAMMLUNGEN,
      (s, art, satz) => lauf === this.lauf && this.empfangen(s, art, satz),
      () => lauf === this.lauf && this.laden(),
      () => lauf === this.lauf && this.pruefen(),
    );
  }

  trennen() {
    this.stoppen?.();
    this.stoppen = null;
    clearTimeout(this.wecker);
  }

  /** Die Leitung ist abgerissen: Ist der Heimserver wirklich weg? Dann regelmäßig neu versuchen. */
  async pruefen() {
    const lauf = this.lauf;
    clearTimeout(this.wecker);
    try {
      await this.server.anfrage('/api/health');
    } catch (f) {
      if (lauf !== this.lauf) return;
      if (f.status === 0) this.offlineSetzen(true);
    }
    if (lauf !== this.lauf || !this.stoppen) return;
    clearTimeout(this.wecker);
    this.wecker = setTimeout(() => lauf === this.lauf && this.stoppen && this.verbinden(), this.offline ? NEU_VERSUCHEN_MS : 3000);
  }

  offlineSetzen(ja) {
    if (this.offline === ja) return;
    this.offline = ja;
    this.melden();
  }

  async laden() {
    const lauf = this.lauf;
    clearTimeout(this.wecker);
    try {
      for (let versuch = 0; ; versuch++) {
        const vorher = this.bewegung;
        const listen = await Promise.all(SAMMLUNGEN.map((s) => this.server.alle(s).catch((f) => {
          // Eine Sammlung, die am Heimserver noch nicht eingerichtet ist, soll die übrigen Module nicht aufhalten
          if (f.status === 404) return [];
          throw f;
        })));
        if (lauf !== this.lauf) return;
        // Hat sich beim Laden etwas geändert, ist die Antwort vielleicht schon alt
        if (vorher === this.bewegung && !this.unterwegs.size) {
          SAMMLUNGEN.forEach((s, i) => { this.stand[s] = listen[i]; });
          break;
        }
        await new Promise((r) => setTimeout(r, Math.min(3000, 200 * (versuch + 1))));
        if (lauf !== this.lauf) return;
      }
      this.offline = false;
      this.frisch = true;
      this.geladenAm = new Date().toISOString();
      this.merken();
      this.melden();
    } catch (f) {
      if (lauf === this.lauf && f.status === 0) this.pruefen();
    }
  }

  merken() {
    clearTimeout(this.merker);
    const nutzer = this.server.nutzer?.id;
    if (!nutzer) return;
    const lauf = this.lauf;
    this.merker = setTimeout(() => {
      if (lauf === this.lauf) this.kiste.schreiben(nutzer, { stand: this.stand, geladenAm: this.geladenAm });
    }, 400);
  }

  satz(s, id) {
    return this.stand[s].find((x) => x.id === id) || null;
  }

  setzen(s, satz) {
    const da = this.stand[s].some((x) => x.id === satz.id);
    this.stand[s] = da ? this.stand[s].map((x) => (x.id === satz.id ? satz : x)) : [...this.stand[s], satz];
  }

  weg(s, id) {
    this.stand[s] = this.stand[s].filter((x) => x.id !== id);
  }

  empfangen(s, art, satz) {
    this.bewegung++;
    // Eigene Änderung noch unterwegs: Ihre Antwort bringt den neuesten Stand
    if (this.unterwegs.has(satz.id)) return;
    const alt = this.satz(s, satz.id);
    if (art === 'delete') this.weg(s, satz.id);
    else this.setzen(s, satz);
    // Wird eine Liste geteilt oder nicht mehr geteilt, kommen oder gehen ihre Aufgaben ohne eigene Meldung
    if (s === 'todo_listen' && (!alt || alt.geteilt !== satz.geteilt)) this.laden();
    this.geladenAm = new Date().toISOString();
    this.merken();
    this.melden();
  }

  /**
   * Änderungen am selben Eintrag gehen nacheinander hinaus. PocketBase liest beim Ändern den ganzen
   * Satz und schreibt ihn zurück, zwei gleichzeitige würden sich sonst gegenseitig überschreiben.
   */
  anstellen(id, tun) {
    const vorher = this.schlange.get(id);
    const jetzt = vorher ? vorher.then(tun, tun) : tun();
    this.schlange.set(id, jetzt);
    const raus = () => this.schlange.get(id) === jetzt && this.schlange.delete(id);
    jetzt.then(raus, raus);
    return jetzt;
  }

  async senden(id, tun, zurueck) {
    if (this.offline) {
      zurueck();
      this.melden();
      throw new HeimserverFehler('Geht wieder, sobald der Heimserver erreichbar ist.');
    }
    const lauf = this.lauf;
    this.bewegung++;
    this.unterwegs.set(id, (this.unterwegs.get(id) || 0) + 1);
    this.melden();
    const fertig = () => {
      const n = this.unterwegs.get(id) - 1;
      if (n) this.unterwegs.set(id, n);
      else this.unterwegs.delete(id);
      this.bewegung++;
      return !n;
    };
    try {
      const antwort = await this.anstellen(id, tun);
      if (lauf !== this.lauf) return antwort;
      if (fertig()) antwort && this.setzen(antwort.collectionName, antwort);
      this.merken();
      this.melden();
      return antwort;
    } catch (f) {
      if (lauf === this.lauf) {
        fertig();
        zurueck();
        this.melden();
        if (f.status === 0) this.pruefen();
      }
      throw f;
    }
  }

  anlegen(s, felder) {
    const satz = { ...felder, id: felder.id || neueId() };
    this.setzen(s, satz);
    return this.senden(satz.id, () => this.server.anlegen(s, satz), () => this.weg(s, satz.id));
  }

  /** Schickt nur, was sich geändert hat. So gewinnt je Feld die letzte Änderung, wie in der App. `dazu` reist nur mit. */
  async aendern(s, id, felder, dazu) {
    const alt = this.satz(s, id);
    if (!alt) return null;
    const neu = Object.fromEntries(Object.entries(felder).filter(([k, v]) => !gleich(alt[k] ?? null, v)));
    if (!Object.keys(neu).length) return alt;
    this.setzen(s, { ...alt, ...neu });
    return this.senden(id, () => this.server.aendern(s, id, { ...neu, ...dazu }), () => {
      const jetzt = this.satz(s, id);
      if (!jetzt) return;
      const zurueck = { ...jetzt };
      for (const k of Object.keys(neu)) if (gleich(jetzt[k], neu[k])) zurueck[k] = alt[k];
      this.setzen(s, zurueck);
    });
  }

  async loeschen(s, id) {
    const alt = this.satz(s, id);
    if (!alt) return null;
    this.weg(s, id);
    return this.senden(id, async () => {
      await this.server.loeschen(s, id).catch((f) => {
        if (f.status !== 404) throw f;
      });
      return null;
    }, () => this.setzen(s, alt));
  }
}
