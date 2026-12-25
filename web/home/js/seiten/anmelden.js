import { html, useState } from '../ansicht.js';
import { PROFILE } from '../heimserver.js';

export function Anmelden({ server, fertig }) {
  const [profil, setProfil] = useState(server.profil || PROFILE[0].name);
  const [fehler, setFehler] = useState('');
  const [laeuft, setLaeuft] = useState(false);

  async function anmelden(v) {
    v.preventDefault();
    const feld = v.target.elements.passwort;
    if (laeuft || !feld.value) return;
    setLaeuft(true);
    setFehler('');
    try {
      await server.anmelden(profil, feld.value);
      fertig();
    } catch (f) {
      setFehler(f.message);
      setLaeuft(false);
      feld.select();
    }
  }

  return html`<main class="login"><form onSubmit=${anmelden}>
    <h1>Wer schaut ins Heft?</h1>
    <p class="leise">Dasselbe Passwort wie in der App. Du gibst es einmal ein, dieser Browser merkt sich die Anmeldung.</p>
    <div class="wer" role="group" aria-label="Profil">
      ${PROFILE.map((p) => html`<button type="button" class="kn" aria-pressed=${String(p.name === profil)} onClick=${() => setProfil(p.name)}>${p.name}</button>`)}
    </div>
    <div class="feld"><input type="password" name="passwort" placeholder="Passwort" aria-label="Passwort" autocomplete="current-password" required autofocus /></div>
    ${fehler && html`<p class="fehler" role="alert">${fehler}</p>`}
    <button class="kn s" disabled=${laeuft}>${laeuft ? 'Einen Moment …' : 'Aufschlagen'}</button>
  </form></main>`;
}
