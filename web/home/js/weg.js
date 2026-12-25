// Jede Ansicht hat eine Adresse: #/heute, #/todo.geplant, #/todo.liste.<id>, mit offenem Eintrag
// #/heute/todo/<id>. So gehen die Zurück-Taste, Lesezeichen und Links zwischen den Modulen.

export function lesen(hash = location.hash) {
  const [ganz = '', modul = '', id = ''] = hash.replace(/^#\/?/, '').split('/');
  const [seite, sicht = '', teil = ''] = ganz.split('.');
  return { ganz: ganz || 'heute', seite: seite || 'heute', sicht, teil, eintrag: modul && id ? { modul, id } : null };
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

/** Wie gehe(), aber die jetzige Adresse bleibt nicht im Verlauf. */
export const umleiten = (seite) => setzen(adresse(seite), true, null);

/** Öffnet einen Eintrag. Ist schon einer offen, nimmt der neue dessen Platz ein: Zurück führt zur Liste. */
export function oeffnen(modul, id) {
  const jetzt = lesen();
  setzen(adresse(jetzt.ganz, { modul, id }), !!jetzt.eintrag, jetzt.eintrag ? history.state : { ausListe: true });
}

/** Der offene Eintrag hat eine neue Id bekommen. */
export const ersetzen = (modul, id) => setzen(adresse(lesen().ganz, { modul, id }), true, history.state);

export function schliessen() {
  const jetzt = lesen();
  if (!jetzt.eintrag) return;
  if (history.state?.ausListe) history.back();
  else setzen(adresse(jetzt.ganz), true, null);
}
