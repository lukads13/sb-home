// Merkt sich den letzten geladenen Stand im Browser (IndexedDB), damit man ihn auch ohne Heimserver
// ansehen kann. Geht das nicht (privates Fenster), läuft alles ohne.

const oeffnen = () => new Promise((ja, nein) => {
  const a = indexedDB.open('sbhome', 1);
  a.onupgradeneeded = () => a.result.createObjectStore('stand');
  a.onsuccess = () => ja(a.result);
  a.onerror = () => nein(a.error);
});

async function mit(modus, tun) {
  try {
    const db = await oeffnen();
    try {
      return await new Promise((ja, nein) => {
        const t = db.transaction('stand', modus);
        const a = tun(t.objectStore('stand'));
        t.oncomplete = () => ja(a.result);
        t.onerror = t.onabort = () => nein(t.error);
      });
    } finally {
      db.close();
    }
  } catch {
    return undefined;
  }
}

export const kiste = {
  lesen: (nutzer) => mit('readonly', (s) => s.get(nutzer)),
  schreiben: (nutzer, wert) => mit('readwrite', (s) => s.put(wert, nutzer)),
  leeren: () => mit('readwrite', (s) => s.clear()),
};
