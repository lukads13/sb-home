import { html } from '../ansicht.js';
import { THEMES, UMSCHLAEGE } from '../aussehen.js';
import { Kopf, farbe } from '../teile.js';

export const EinstellungenLinks = ({ k, profil, aussehen, aendern, abmelden }) => html`
  <${Kopf} titel="Einstellungen" unter=${`Gelten für ${profil} in diesem Browser`} />
  <div class="einst"><b id="e-theme">Aussehen</b>
    <div class="knr" role="group" aria-labelledby="e-theme" style=${farbe('todo')}>
      ${THEMES.map((t) => html`<button class="kn" aria-pressed=${String(t === aussehen.theme)} onClick=${() => aendern({ theme: t })}>${t}</button>`)}
    </div></div>
  <div class="einst"><b id="e-umschlag">Umschlag</b>
    <div class="knr umschlaege" role="group" aria-labelledby="e-umschlag">
      ${UMSCHLAEGE.map((u) => html`<button class=${`um0 u-${u}`} aria-label=${u[0].toUpperCase() + u.slice(1)} aria-pressed=${String(u === aussehen.umschlag)} onClick=${() => aendern({ umschlag: u })} />`)}
    </div></div>
  ${k.kalender.stand?.eingerichtet && html`<div class="einst"><div><b>Google Kalender</b><p>${k.kalender.verbunden ? `Verbunden, ${k.kalender.sichtbare().length} von ${k.kalender.stand.kalender.length} Kalendern zu sehen` : 'Nicht verbunden'}</p></div>
    <button class="kn" onClick=${() => k.gehe('kalender')}>${k.kalender.verbunden ? 'Zum Kalender' : 'Verbinden'}</button></div>`}
  <div class="einst"><div><b>Angemeldet als ${profil}</b><p>Dieser Browser merkt sich die Anmeldung</p></div>
    <button class="kn" onClick=${abmelden}>Abmelden</button></div>`;

export const EinstellungenRechts = ({ module }) => html`
  <${Kopf} titel="Mit der Tastatur" unter="Alles geht auch mit der Maus" />
  <div class="tasten">
    ${module.map((m, i) => html`<kbd>${i + 1}</kbd><span>${m.name} öffnen</span>`)}
    <kbd>/</kbd><span>Überall suchen</span>
    <kbd>N</kbd><span>Neu eintragen</span>
    <kbd>Esc</kbd><span>Eintrag schließen</span>
  </div>`;
