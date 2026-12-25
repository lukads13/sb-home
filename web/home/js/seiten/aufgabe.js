import { html } from '../ansicht.js';
import { lesen } from '../logik/datum.js';
import { faelligLang } from '../logik/todo.js';
import { regel, text } from '../logik/wiederholung.js';
import { EintragKopf, Haken } from '../teile.js';

const zeitpunkt = new Intl.DateTimeFormat('de-AT', { weekday: 'short', day: 'numeric', month: 'long', hour: 'numeric', minute: '2-digit' });

/** Eine Aufgabe auf der rechten Seite. Bearbeiten kommt mit der Lasche To-do. */
export function AufgabeSeite({ aufgabe: a, liste, heute, klebt, umschalten, schliessen }) {
  if (!a) {
    return html`<${EintragKopf} modul="todo" name="To-do" schliessen=${schliessen} />
      <p class="leer">Diese Aufgabe gibt es nicht mehr.</p>`;
  }
  const w = regel(a.wiederholung);
  const faellig = lesen(a.faellig);
  const erinnerung = new Date(a.erinnerung || NaN);
  const schritte = Array.isArray(a.schritte) ? a.schritte : [];
  const felder = [
    ['Liste', liste?.name],
    ['Fällig', faellig ? faelligLang(faellig, heute) : 'ohne Datum'],
    ['Wiederholt', w && text(w)],
    ['Erinnert', !Number.isNaN(erinnerung.getTime()) && zeitpunkt.format(erinnerung)],
    ['Wichtig', a.wichtig && 'Ja'],
    ['Zuständig', a.zustaendig],
    ['Sieht', liste && (liste.geteilt ? 'Lukas und Juliane' : 'Nur du')],
  ].filter(([, wert]) => wert);
  return html`
    <${EintragKopf} modul="todo" name="To-do" schliessen=${schliessen} />
    <div class="titelzeile"><${Haken} aufgabe=${a} klebt=${klebt} umschalten=${umschalten} /><h1 class=${a.erledigt ? 'weg' : ''}>${a.titel}</h1></div>
    <dl class="an0">${felder.map(([k, wert]) => html`<dt key=${k}>${k}</dt><dd>${wert}</dd>`)}</dl>
    ${schritte.length > 0 && html`
      <h2>Schritte<small>${schritte.filter((s) => s.erledigt).length} von ${schritte.length}</small></h2>
      <ul class="schritte">${schritte.map((s) => html`<li class=${s.erledigt ? 'weg' : ''}>${s.text}</li>`)}</ul>`}
    ${a.beschreibung && html`<h2>Beschreibung</h2><p class="mehrzeilig">${a.beschreibung}</p>`}`;
}
