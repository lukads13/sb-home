// Titel und Text der offenen Notizen. Gespeichert wird nach einer kurzen Tipp-Pause. Bis der
// Heimserver den Text hat, liegt er als Entwurf im Browser und überlebt Neuladen und Verbindungsabbruch.
//
// Zum Text reist mit, von welcher Fassung er ausging (basis) und welcher Tab ihn geschrieben hat
// (geraet). Hat inzwischen ein anderes Gerät geschrieben, hebt der Heimserver dessen Text als
// „… (andere Fassung)“ auf (server/pocketbase/pb_hooks/notizen.pb.js).
import { neueId } from './daten.js';
import { MAX_TEXT, MAX_TITEL, anzeigeTitel } from './logik/notizen.js';

const S = 'notizen';
const ENTWURF = 'sbhome_entwurf_notiz_';
const PAUSE_MS = 700;

class Entwurf {
  constructor(vorlage, neu, geraet) {
    Object.assign(this, { id: vorlage.id, vorlage, neu, geraet });
    this.titel = vorlage.titel || '';
    this.text = vorlage.text || '';
    this.basis = vorlage.fassung || 0;
    this.gespeichert = [this.titel, this.text];
    this.sendet = false;
    this.offen = false;
    /** Der Text kam von einem anderen Gerät neu. */
    this.aufLadung = null;
    /** Die Notiz gibt es nicht mehr, der eigene Text lebt unter einer neuen Id weiter. */
    this.aufUmzug = null;
  }

  get wartet() {
    return this.gespeichert[0] !== this.titel || this.gespeichert[1] !== this.text;
  }

  get leer() {
    return !(this.titel + this.text).trim();
  }
}

export class Schreiber {
  constructor(daten, speicher = globalThis.localStorage) {
    this.daten = daten;
    this.speicher = speicher;
    this.geraet = neueId();
    this.zuruecksetzen();
    daten.abonnieren(() => this.pruefen());
  }

  zuruecksetzen() {
    for (const e of this.entwuerfe?.values() || []) clearTimeout(e.warten);
    this.entwuerfe = new Map();
  }

  /** Holt Entwürfe zurück, die beim letzten Mal nicht mehr zum Heimserver kamen. */
  starten() {
    for (const k of Object.keys(this.speicher).filter((x) => x.startsWith(ENTWURF))) {
      try {
        const d = JSON.parse(this.speicher.getItem(k));
        const e = new Entwurf(d.vorlage, d.neu, d.geraet);
        Object.assign(e, { titel: d.titel, text: d.text, basis: d.basis, gespeichert: [null, null] });
        this.entwuerfe.set(e.id, e);
      } catch {
        this.speicher.removeItem(k);
      }
    }
    this.pruefen();
  }

  /** Der Entwurf zu einer Notiz, null wenn es sie nicht gibt. */
  holen(id) {
    const da = this.entwuerfe.get(id);
    if (da) return da;
    const n = this.daten.satz(S, id);
    if (!n) return null;
    const e = new Entwurf(n, false, this.geraet);
    this.entwuerfe.set(id, e);
    return e;
  }

  /** Eine leere Notiz. Am Heimserver entsteht sie erst, wenn etwas darin steht. */
  neu(felder = {}) {
    const jetzt = new Date().toISOString();
    const vorlage = {
      id: neueId(), besitzer: this.daten.server.nutzer.id, titel: '', text: '', geteilt: false, angeheftet: false, nachschlagen: false,
      archiviert_am: '', geloescht_am: '', merker_bis: '', erstellt_am: jetzt, geaendert_am: jetzt, labels: [], quelle_titel: '', quelle_url: '', ...felder,
    };
    const e = new Entwurf(vorlage, true, this.geraet);
    e.gespeichert = ['', ''];
    this.entwuerfe.set(e.id, e);
    if (e.wartet) this.getippt(e, e.titel, e.text);
    return e;
  }

  getippt(e, titel, text) {
    const wartete = e.wartet;
    e.titel = titel.slice(0, MAX_TITEL);
    e.text = text.slice(0, MAX_TEXT);
    e.gescheitert = null;
    clearTimeout(e.warten);
    e.warten = null;
    if (e.wartet) {
      const { vorlage, neu, geraet, basis } = e;
      try {
        this.speicher.setItem(ENTWURF + e.id, JSON.stringify({ vorlage: { ...vorlage, text: '' }, neu, geraet, basis, titel: e.titel, text: e.text }));
      } catch { /* Speicher voll: Dann eben ohne Netz und doppelten Boden */ }
      e.warten = setTimeout(() => this.sichern(e), PAUSE_MS);
    } else this.vergessen(e);
    if (wartete !== e.wartet) this.daten.melden();
  }

  vergessen(e) {
    this.speicher.removeItem(ENTWURF + e.id);
    if (!e.offen) this.entwuerfe.delete(e.id);
  }

  async sichern(e) {
    clearTimeout(e.warten);
    e.warten = null;
    // Vor dem ersten Laden ist nicht klar, ob es die Notiz noch gibt
    if (!e.wartet || e.sendet || this.daten.offline || !this.daten.frisch) return;
    const da = !!this.daten.satz(S, e.id);
    // Der Umzug ändert den Titel, darum vor dem Festhalten
    if (!da && !e.neu && !e.leer) this.umziehen(e);
    const { titel, text } = e;
    const jetzt = new Date().toISOString();
    e.sendet = true;
    let antwort = null;
    try {
      if (da) {
        antwort = await this.daten.aendern(S, e.id, { titel, text, geaendert_am: jetzt }, { basis: e.basis, geraet: e.geraet });
      } else if (!e.leer) {
        antwort = await this.daten.anlegen(S, { ...e.vorlage, titel, text, geaendert_am: jetzt, geraet: e.geraet });
      }
    } catch (f) {
      e.sendet = false;
      e.gescheitert = { am: this.daten.geladenAm, fehler: f };
      // Woanders gelöscht: neu laden, dann entsteht daraus eine eigene Notiz
      if (f.status === 404) this.daten.laden();
      this.daten.melden();
      return;
    }
    e.sendet = false;
    e.gespeichert = [titel, text];
    if (antwort) e.basis = antwort.fassung;
    if (!e.wartet) this.vergessen(e);
    this.daten.melden();
  }

  umziehen(e) {
    this.speicher.removeItem(ENTWURF + e.id);
    this.entwuerfe.delete(e.id);
    e.id = neueId();
    e.neu = true;
    e.titel = `${anzeigeTitel(e).slice(0, 280)} (andere Fassung)`;
    e.vorlage = { ...e.vorlage, id: e.id, besitzer: this.daten.server.nutzer.id, geteilt: false, angeheftet: false, archiviert_am: '', geloescht_am: '' };
    this.entwuerfe.set(e.id, e);
    e.aufUmzug?.(e.id);
  }

  /** Nach jeder Änderung am Stand: Wartendes nachholen, Neues von anderen Geräten übernehmen. */
  pruefen() {
    for (const e of [...this.entwuerfe.values()]) {
      if (e.sendet || e.warten) continue;
      if (e.wartet) {
        // Nach einem Fehler erst wieder, wenn der Heimserver seither geantwortet hat
        if (!e.gescheitert || e.gescheitert.am !== this.daten.geladenAm) this.sichern(e);
        continue;
      }
      const n = this.daten.satz(S, e.id);
      if (!n) continue;
      if (n.titel === e.titel && n.text === e.text) e.basis = n.fassung;
      else if (n.fassung > e.basis) {
        Object.assign(e, { titel: n.titel, text: n.text, basis: n.fassung, gespeichert: [n.titel, n.text] });
        e.aufLadung?.();
      }
    }
  }

  async schliessen(e) {
    e.offen = false;
    e.aufLadung = null;
    e.aufUmzug = null;
    if (e.neu && e.leer) {
      // Neu angelegt und wieder geleert: nichts davon aufheben
      clearTimeout(e.warten);
      this.vergessen(e);
      if (this.daten.satz(S, e.id)) await this.daten.loeschen(S, e.id).catch(() => {});
    } else if (e.wartet) await this.sichern(e);
    else this.vergessen(e);
  }

  /** Vor dem Abmelden: alles noch schnell hinausschicken. */
  async alles() {
    const fertig = Promise.all([...this.entwuerfe.values()].map((e) => this.sichern(e)));
    await Promise.race([fertig, new Promise((r) => setTimeout(r, 3000))]);
  }
}
