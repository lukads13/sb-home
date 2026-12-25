// Textfeld, das von selbst speichert: kurz nach dem Tippen und beim Verlassen. Was sich nicht
// speichern ließ (offline, Seite geschlossen), bleibt als Entwurf im Browser und geht später raus.
import { html, useEffect, useLayoutEffect, useRef, useState } from './ansicht.js';

const WARTEN_MS = 700;
const ENTWURF = 'sbhome_entwurf_';

export function entwuerfeLeeren() {
  for (const k of Object.keys(localStorage)) if (k.startsWith(ENTWURF)) localStorage.removeItem(k);
}

/**
 * `id` = Eintrag und Feld, `wert` = gespeicherter Text, `speichern(text)` gibt true zurück, wenn es geklappt hat.
 * Einzeilig springt Enter aus dem Feld. Mit `pflicht` wird ein leerer Text nicht gespeichert.
 */
export function Textfeld({ id, wert, speichern, offline, einzeilig, pflicht, klasse = '', name, platzhalter }) {
  const [text, setText] = useState(() => localStorage.getItem(ENTWURF + id) ?? wert);
  const feld = useRef(null);
  const r = useRef({ warten: null, sendet: false, offen: localStorage.getItem(ENTWURF + id) !== null }).current;
  Object.assign(r, { text, wert, speichern, offline });
  const [offen, setOffen] = useState(r.offen);

  async function sichern() {
    clearTimeout(r.warten);
    if (!r.offen || r.sendet || r.offline) return;
    const t = r.text;
    if (t === r.wert) return fertig();
    if (pflicht && !t.trim()) return;
    r.sendet = true;
    const ok = await r.speichern(t).catch(() => false);
    r.sendet = false;
    if (!ok) return;
    if (r.text === t) fertig();
    else sichern();
  }
  function fertig() {
    r.offen = false;
    setOffen(false);
    localStorage.removeItem(ENTWURF + id);
  }
  function getippt(v) {
    const t = einzeilig ? v.target.value.replace(/\n/g, ' ') : v.target.value;
    r.text = t;
    r.offen = true;
    setText(t);
    setOffen(true);
    localStorage.setItem(ENTWURF + id, t);
    clearTimeout(r.warten);
    r.warten = setTimeout(sichern, WARTEN_MS);
  }
  function verlassen() {
    if (pflicht && r.offen && !r.text.trim()) {
      r.text = r.wert;
      setText(r.wert);
      fertig();
    } else sichern();
  }

  // Kam der Text von woanders neu und tippt hier gerade niemand, zeigt das Feld ihn
  useEffect(() => {
    if (!r.offen) setText(wert);
  }, [wert]);
  useEffect(() => {
    if (!offline) sichern();
  }, [offline]);
  useEffect(() => () => { sichern(); }, []);
  useLayoutEffect(() => {
    feld.current.style.height = 'auto';
    feld.current.style.height = `${feld.current.scrollHeight}px`;
  }, [text]);

  return html`<textarea ref=${feld} rows="1" class=${`frei ${klasse}`} aria-label=${name} placeholder=${platzhalter} value=${text}
      onInput=${getippt} onBlur=${verlassen}
      onKeyDown=${(v) => einzeilig && v.key === 'Enter' && !v.isComposing && (v.preventDefault(), v.target.blur())} />
    ${offen && offline && html`<p class="leise" role="status">Noch nicht gespeichert. Das passiert, sobald der Heimserver wieder da ist.</p>`}`;
}

/**
 * Ein `input`, das erst beim Verlassen oder mit Enter übernimmt. Bis dahin bleibt das Getippte stehen,
 * auch wenn inzwischen Neues vom Heimserver kommt und die Seite neu gezeichnet wird.
 */
export function Eingabe({ wert, uebernehmen, ...rest }) {
  const [text, setText] = useState(null);
  return html`<input ...${rest} value=${text ?? wert} onInput=${(v) => setText(v.target.value)}
    onChange=${(v) => { const neu = v.target.value; setText(null); if (neu !== String(wert)) uebernehmen(neu); }} onBlur=${() => setText(null)} />`;
}
