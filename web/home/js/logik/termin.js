// Was im Formular eines Termins steht, entspricht TerminEingabe.kt der App. Beginn und Ende sind Text in
// Ortszeit („2026-12-25T18:00“). Bei ganztägigen Terminen zählen nur die Tage, `ende` ist der letzte Tag.
import { plusTage, tageZwischen, tagVon } from './datum.js';
import { reinText, uhrzeit } from './kalender.js';

const zwei = (n) => String(n).padStart(2, '0');
const amTag = (text) => text.slice(0, 10);
const utc = (text) => Date.parse(`${text}:00Z`);
const ortszeit = (ms) => `${tagVon(new Date(ms))}T${uhrzeit(ms)}`;
const iso = (text) => new Date(text).toISOString();

/** Ergänzt einen Tag ohne Uhrzeit. */
export const voll = (text) => (text.length === 10 ? `${text}T00:00` : text.slice(0, 16));
/** Rechnet mit der Uhr an der Wand, damit eine Zeitumstellung die Dauer nicht verschiebt. */
const plusMinuten = (text, min) => new Date(utc(text) + min * 60000).toISOString().slice(0, 16);

/** Vorschlag: die gewählte Stunde, sonst heute die nächste volle Stunde, sonst 9 Uhr. Eine Stunde lang. */
export function neu(tag, heute, jetzt, stunde) {
  const std = stunde ?? (tag === heute && jetzt.getHours() < 23 ? jetzt.getHours() + 1 : 9);
  const beginn = `${tag}T${zwei(std)}:00`;
  return { titel: '', ganztags: false, beginn, ende: plusMinuten(beginn, 60), ort: '', beschreibung: '', erinnerung: 'ueblich' };
}

export function aus(t) {
  const [e] = t.erinnerungen;
  return {
    titel: t.titel === '(ohne Titel)' ? '' : t.titel,
    ganztags: t.ganztags,
    beginn: t.ganztags ? voll(t.tagVon) : ortszeit(t.von),
    ende: t.ganztags ? voll(t.tagBis) : ortszeit(t.bis),
    ort: t.ort,
    beschreibung: reinText(t.beschreibung),
    erinnerung: !t.eigeneErinnerung ? 'ueblich' : t.erinnerungen.length > 1 ? 'bleibt' : e ?? 'keine',
  };
}

/** Ganztägig umschalten, ohne die Tage zu verlieren. Beim Ausschalten gilt 9 bis 10 Uhr am ersten Tag. */
export function mitGanztags(e, an) {
  const tag = amTag(e.beginn);
  return an ? { ...e, ganztags: true, beginn: voll(tag), ende: voll(amTag(e.ende)) } : { ...e, ganztags: false, beginn: `${tag}T09:00`, ende: `${tag}T10:00` };
}

/** Neuer Beginn; das Ende rückt mit, damit die Dauer gleich bleibt. */
export function mitBeginn(e, wert) {
  const beginn = voll(wert);
  if (e.ganztags) return { ...e, beginn, ende: voll(plusTage(amTag(beginn), tageZwischen(amTag(e.beginn), amTag(e.ende)))) };
  return { ...e, beginn, ende: plusMinuten(beginn, (utc(e.ende) - utc(e.beginn)) / 60000) };
}

/** Tag und Uhrzeit, die im Titel standen. Was fehlt, bleibt beim Vorschlag. */
export const mitErkanntem = (e, { tag, zeit }) => mitBeginn(e, `${tag || amTag(e.beginn)}T${(!e.ganztags && zeit) || e.beginn.slice(11)}`);

/** Fehlertext fürs Formular, null = alles in Ordnung. */
export function fehler(e) {
  if (!e.titel.trim()) return 'Bitte einen Titel eingeben.';
  if (e.ganztags) return amTag(e.ende) < amTag(e.beginn) ? 'Der letzte Tag liegt vor dem ersten.' : null;
  return iso(e.ende) > iso(e.beginn) ? null : 'Das Ende muss nach dem Beginn liegen.';
}

export const erinnerungLesen = (wert) => (/^\d+$/.test(wert) ? Number(wert) : wert);

const zeiten = (e) => (e.ganztags
  ? { ganztags: true, beginn: amTag(e.beginn), ende: plusTage(amTag(e.ende), 1) }
  : { ganztags: false, beginn: iso(e.beginn), ende: iso(e.ende), zone: Intl.DateTimeFormat().resolvedOptions().timeZone });

/** Was an den Heimserver geht: alles, oder beim Ändern nur, was anders ist als `vorher`. */
export function felder(e, vorher) {
  const anders = (k) => !vorher || e[k] !== vorher[k];
  const f = {};
  if (anders('titel')) f.titel = e.titel.trim();
  if (anders('ort')) f.ort = e.ort.trim();
  if (anders('beschreibung')) f.beschreibung = e.beschreibung.trim();
  if (anders('erinnerung') && e.erinnerung !== 'bleibt') f.erinnerung = e.erinnerung;
  if (anders('ganztags') || anders('beginn') || anders('ende')) Object.assign(f, zeiten(e));
  return f;
}

/** Die alten Werte zu den geänderten Feldern, für „Rückgängig“. */
export function zurueck(t, neu) {
  const alt = { ...felder(aus(t)), beschreibung: t.beschreibung };
  if ('beginn' in neu) return Object.fromEntries(Object.entries(alt).filter(([k]) => k in neu || ['ganztags', 'beginn', 'ende', 'zone'].includes(k)));
  return Object.fromEntries(Object.entries(alt).filter(([k]) => k in neu));
}
