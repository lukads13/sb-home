// Aussehen je Person und Browser: Theme, Umschlag und ob die Laschen Namen zeigen.
export const THEMES = ['Hell', 'Dunkel', 'Wie das Gerät', 'Schwarz-Weiß'];
export const UMSCHLAEGE = ['lila', 'beere', 'meer', 'wald'];
const VORGABE = { theme: 'Hell', umschlag: 'lila', eng: false };
const geraet = matchMedia('(prefers-color-scheme: dark)');

export function lesen(profil) {
  let a = {};
  try {
    a = JSON.parse(localStorage.getItem(`sbhome_aussehen_${profil}`)) || {};
  } catch { /* unlesbar: Vorgabe */ }
  return {
    theme: THEMES.includes(a.theme) ? a.theme : VORGABE.theme,
    umschlag: UMSCHLAEGE.includes(a.umschlag) ? a.umschlag : VORGABE.umschlag,
    eng: a.eng === true,
  };
}

export const merken = (profil, a) => localStorage.setItem(`sbhome_aussehen_${profil}`, JSON.stringify(a));
export const beiWechsel = (f) => geraet.addEventListener('change', f);

export function klassen(a) {
  const dunkel = a.theme === 'Dunkel' || (a.theme === 'Wie das Gerät' && geraet.matches);
  return [`u-${a.umschlag}`, dunkel && 'dunkel', a.theme === 'Schwarz-Weiß' && 'grau', a.eng && 'eng'].filter(Boolean).join(' ');
}
