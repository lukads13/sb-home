// Jede Ansicht hat eine Adresse: #/heute, #/heute/todo/<id>, #/einstellungen. So gehen die
// Zurück-Taste, Lesezeichen und Links zwischen den Modulen.

export function lesen(hash = location.hash) {
  const [seite = '', modul = '', id = ''] = hash.replace(/^#\/?/, '').split('/');
  return { seite: seite || 'heute', eintrag: modul && id ? { modul, id } : null };
}

export const adresse = (seite, eintrag) => `#/${seite}${eintrag ? `/${eintrag.modul}/${eintrag.id}` : ''}`;

let aufWechsel = () => {};

export function starten(f) {
  aufWechsel = f;
  addEventListener('popstate', () => f(lesen()));
  addEventListener('hashchange', () => f(lesen()));
}

function setzen(ziel, ersetzen, zustand) {
  history[ersetzen ? 'replaceState' : 'pushState'](zustand, '', ziel);
  aufWechsel(lesen());
}

export function gehe(seite) {
  const ziel = adresse(seite);
  if (ziel !== location.hash) setzen(ziel, false, null);
}

/** Öffnet einen Eintrag. Ist schon einer offen, nimmt der neue dessen Platz ein: Zurück führt zur Liste. */
export function oeffnen(modul, id) {
  const jetzt = lesen();
  setzen(adresse(jetzt.seite, { modul, id }), !!jetzt.eintrag, jetzt.eintrag ? history.state : { ausListe: true });
}

export function schliessen() {
  const jetzt = lesen();
  if (!jetzt.eintrag) return;
  if (history.state?.ausListe) history.back();
  else setzen(adresse(jetzt.seite), true, null);
}
