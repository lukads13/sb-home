// Anmeldung bei Google und Lesen der Termine, benutzt von google_kalender.pb.js.
// Umgebung am Pi: SBHOME_SCHLUESSEL (32 Zeichen, verschlüsselt den Zugang in der Datenbank).
// SBHOME_ADRESSE und SBHOME_GOOGLE braucht nur der Test.

const RECHTE = [
  "https://www.googleapis.com/auth/calendar.calendarlist.readonly",
  "https://www.googleapis.com/auth/calendar.events",
]
const VORGANG_MS = 10 * 60000
const KEKS = "sbhome_google"
// Farben einzelner Termine, wie sie Google Kalender zeigt (colorId 1 bis 11)
const FARBEN = ["#7986cb", "#33b679", "#8e24aa", "#e67c73", "#f6bf26", "#f4511e", "#039be5", "#616161", "#3f51b5", "#0b8043", "#d50000"]

const testAdresse = () => $os.getenv("SBHOME_GOOGLE")
const adressen = () => {
  const t = testAdresse()
  return {
    anmelden: `${t || "https://accounts.google.com"}/o/oauth2/v2/auth`,
    token: `${t || "https://oauth2.googleapis.com"}/token`,
    widerruf: `${t || "https://oauth2.googleapis.com"}/revoke`,
    kalender: `${t || "https://www.googleapis.com"}/calendar/v3`,
  }
}
const zuhause = () => $os.getenv("SBHOME_ADRESSE") || "https://heimserver.tail424033.ts.net"
const rueckAdresse = () => `${zuhause()}/api/kalender/zurueck`
const schluessel = () => $os.getenv("SBHOME_SCHLUESSEL")
const eingerichtet = () => schluessel().length === 32

/** Leer, wenn der Schlüssel am Pi inzwischen ein anderer ist. */
function entschluesseln(text) {
  try {
    return $security.decrypt(text, schluessel())
  } catch (_) {
    return ""
  }
}

const formular = (felder) =>
  Object.entries(felder).map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`).join("&")

/** Was Google nicht kann oder gerade nicht will. 424, weil 401 im Browser abmeldet und 502 „offline“ heißt. */
const googleFehler = (text) => new ApiError(424, text)
const nichtVerbunden = () => new ApiError(428, "Google Kalender ist nicht verbunden.")

function anfrage(optionen) {
  let antwort
  try {
    antwort = $http.send({ timeout: 15, ...optionen })
  } catch (_) {
    throw googleFehler("Google ist gerade nicht erreichbar.")
  }
  let daten = {}
  try {
    daten = JSON.parse(toString(antwort.body)) || {}
  } catch (_) { /* leer oder kein JSON */ }
  return { status: antwort.statusCode, daten }
}

const tokenHolen = (felder) =>
  anfrage({
    url: adressen().token,
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: formular(felder),
  })

function zugang(nutzer) {
  try {
    return $app.findFirstRecordByData("google_zugang", "besitzer", nutzer)
  } catch (_) {
    return null
  }
}

const merkplatz = (nutzer) => `google_token_${nutzer}`

/** Der Zugang taugt nicht mehr. Die Client-ID bleibt, damit neu zustimmen genügt. */
function beendet(z) {
  z.set("auffrischen", "")
  $app.save(z)
  $app.store().remove(merkplatz(z.getString("besitzer")))
  return nichtVerbunden()
}

function zugangsToken(nutzer, frisch) {
  const gemerkt = JSON.parse($app.store().get(merkplatz(nutzer)) || "null")
  if (!frisch && gemerkt && gemerkt.bis > Date.now()) return gemerkt.token
  const z = zugang(nutzer)
  if (!z || !z.getString("auffrischen")) throw nichtVerbunden()
  const auffrischen = entschluesseln(z.getString("auffrischen"))
  if (!auffrischen) throw beendet(z)
  const { status, daten } = tokenHolen({
    grant_type: "refresh_token",
    client_id: z.getString("client_id"),
    client_secret: entschluesseln(z.getString("client_geheimnis")),
    refresh_token: auffrischen,
  })
  if (status === 200 && daten.access_token) return tokenMerken(nutzer, daten)
  if (["invalid_grant", "invalid_client", "unauthorized_client"].includes(daten.error)) {
    throw beendet(z)
  }
  throw googleFehler("Google ist gerade nicht erreichbar.")
}

function tokenMerken(nutzer, daten) {
  // Eine Minute Reserve, damit es unterwegs nicht abläuft
  $app.store().set(merkplatz(nutzer), JSON.stringify({ token: daten.access_token, bis: Date.now() + (daten.expires_in - 60) * 1000 }))
  return daten.access_token
}

/** Alle Seiten einer Google-Liste. */
function googleListe(nutzer, pfad, felder) {
  let token = zugangsToken(nutzer)
  let seite = ""
  let erneuert = false
  let kopf = null
  const items = []
  while (true) {
    const { status, daten } = anfrage({
      url: `${adressen().kalender}${pfad}?${felder}${seite && `&pageToken=${encodeURIComponent(seite)}`}`,
      method: "GET",
      headers: { authorization: `Bearer ${token}` },
    })
    if (status === 401 && !erneuert) {
      erneuert = true
      token = zugangsToken(nutzer, true)
      continue
    }
    if (status === 404) throw googleFehler("Diesen Kalender gibt es bei Google nicht mehr.")
    if (status !== 200) {
      $app.logger().warn("Google Kalender antwortet nicht wie erwartet", "status", status, "grund", (daten.error && daten.error.message) || "")
      throw googleFehler("Google Kalender antwortet gerade nicht.")
    }
    kopf = kopf || daten
    items.push(...(daten.items || []))
    seite = daten.nextPageToken || ""
    if (!seite) return { kopf, items }
  }
}

const minuten = (liste) =>
  (liste || []).filter((r) => r.method === "popup").map((r) => r.minutes).sort((a, b) => a - b)

function liste(e) {
  const z = zugang(e.auth.id)
  const stand = { eingerichtet: eingerichtet(), rueckadresse: rueckAdresse(), bekannt: !!z, verbunden: false, kalender: [] }
  if (!stand.eingerichtet || !z || !z.getString("auffrischen")) return e.json(200, stand)
  let items
  try {
    items = googleListe(e.auth.id, "/users/me/calendarList", "maxResults=250").items
  } catch (f) {
    // Hat Google die Anmeldung eben beendet, ist das eine Antwort und kein Fehler
    if (!zugang(e.auth.id).getString("auffrischen")) return e.json(200, stand)
    throw f
  }
  return e.json(200, {
    ...stand,
    verbunden: true,
    kalender: items.map((k) => ({
      id: k.id,
      name: k.summaryOverride || k.summary || k.id,
      farbe: k.backgroundColor || "",
      haupt: !!k.primary,
      sichtbar: !!k.selected,
      schreibbar: ["writer", "owner"].includes(k.accessRole),
    })),
  })
}

function termine(e) {
  const { kalender, von, bis } = e.requestInfo().query
  const a = Date.parse(von)
  const b = Date.parse(bis)
  if (!kalender || !(b > a) || b - a > 400 * 86400000) throw new BadRequestError("Kalender und Zeitraum fehlen.")
  const felder = formular({ timeMin: new Date(a).toISOString(), timeMax: new Date(b).toISOString(), singleEvents: "true", maxResults: "2500" })
  // Ohne den Arbeitsort, der ist kein Termin
  const arten = ["birthday", "default", "focusTime", "fromGmail", "outOfOffice"].map((t) => `&eventTypes=${t}`).join("")
  const { kopf, items } = googleListe(e.auth.id, `/calendars/${encodeURIComponent(kalender)}/events`, felder + arten)
  const vorgabe = minuten(kopf.defaultReminders)
  return e.json(200, {
    termine: items.filter((t) => t.status !== "cancelled" && t.start && t.end).map((t) => ({
      id: t.id,
      titel: t.summary || (t.visibility === "private" || kopf.accessRole === "freeBusyReader" ? "Beschäftigt" : "(ohne Titel)"),
      ganztags: !!t.start.date,
      beginn: t.start.date || t.start.dateTime,
      ende: t.end.date || t.end.dateTime,
      ort: t.location || "",
      beschreibung: t.description || "",
      farbe: FARBEN[t.colorId - 1] || "",
      serie: t.recurringEventId || "",
      abgesagt: (t.attendees || []).some((x) => x.self && x.responseStatus === "declined"),
      erinnerungen: t.reminders && !t.reminders.useDefault ? minuten(t.reminders.overrides) : vorgabe,
      link: t.htmlLink || "",
    })),
  })
}

/** Beginnt die Anmeldung. Gespeichert wird erst, wenn Google zugestimmt hat. */
function verbinden(e) {
  if (!eingerichtet()) throw new BadRequestError("Am Heimserver fehlt noch SBHOME_SCHLUESSEL.")
  const body = e.requestInfo().body
  let clientId = String(body.client_id || "").trim()
  let geheimnis = String(body.client_geheimnis || "").trim()
  const z = zugang(e.auth.id)
  if (!clientId && !geheimnis && z) {
    clientId = z.getString("client_id")
    geheimnis = entschluesseln(z.getString("client_geheimnis"))
  }
  if (!/^[\w.-]+\.apps\.googleusercontent\.com$/.test(clientId)) throw new BadRequestError("Die Client-ID endet auf .apps.googleusercontent.com.")
  if (!geheimnis) throw new BadRequestError("Das Client-Secret fehlt.")
  const vorgang = $security.randomString(40)
  // Der Keks bindet den Vorgang an diesen Browser, damit niemand anderem ein Anmelde-Link untergeschoben werden kann
  const keks = $security.randomString(40)
  $app.store().set(`google_vorgang_${vorgang}`, $security.encrypt(
    JSON.stringify({ nutzer: e.auth.id, clientId, geheimnis, keks, bis: Date.now() + VORGANG_MS }), schluessel()))
  e.setCookie(new Cookie({ name: KEKS, value: keks, path: "/api/kalender", maxAge: VORGANG_MS / 1000, httpOnly: true, secure: zuhause().startsWith("https"), sameSite: 2 }))
  return e.json(200, {
    url: `${adressen().anmelden}?${formular({
      client_id: clientId,
      redirect_uri: rueckAdresse(),
      response_type: "code",
      scope: RECHTE.join(" "),
      access_type: "offline",
      prompt: "consent",
      state: vorgang,
    })}`,
  })
}

function zurueck(e) {
  const heim = (grund) => e.redirect(302, `${zuhause()}/home/#/kalender.${grund}`)
  const { state, code, error } = e.requestInfo().query
  const platz = `google_vorgang_${state}`
  const roh = state && $app.store().get(platz)
  if (!roh) return heim("abgelaufen")
  const v = JSON.parse($security.decrypt(roh, schluessel()))
  let keks = ""
  try {
    keks = e.request.cookie(KEKS).value
  } catch (_) { /* anderer Browser */ }
  if (!$security.equal(keks, v.keks)) return heim("abgelaufen")
  // Jeder Vorgang gilt nur einmal
  $app.store().remove(platz)
  if (v.bis < Date.now()) return heim("abgelaufen")
  if (error || !code) return heim("abgelehnt")
  let antwort
  try {
    antwort = tokenHolen({ grant_type: "authorization_code", code, client_id: v.clientId, client_secret: v.geheimnis, redirect_uri: rueckAdresse() })
  } catch (_) {
    return heim("fehler")
  }
  const { status, daten } = antwort
  if (status !== 200 || !daten.refresh_token || !daten.access_token) {
    $app.logger().warn("Google-Anmeldung fehlgeschlagen", "status", status, "grund", daten.error || "")
    return heim("fehler")
  }
  const erlaubt = String(daten.scope || "").split(" ")
  if (!RECHTE.every((r) => erlaubt.includes(r))) return heim("rechte")
  const z = zugang(v.nutzer) || new Record($app.findCollectionByNameOrId("google_zugang"))
  z.set("besitzer", v.nutzer)
  z.set("client_id", v.clientId)
  z.set("client_geheimnis", $security.encrypt(v.geheimnis, schluessel()))
  z.set("auffrischen", $security.encrypt(daten.refresh_token, schluessel()))
  $app.save(z)
  tokenMerken(v.nutzer, daten)
  return heim("verbunden")
}

/** Gibt den Zugang bei Google zurück und vergisst ihn hier. */
function trennen(e) {
  const z = zugang(e.auth.id)
  if (z) {
    if (z.getString("auffrischen")) {
      try {
        anfrage({
          url: adressen().widerruf,
          method: "POST",
          headers: { "content-type": "application/x-www-form-urlencoded" },
          body: formular({ token: entschluesseln(z.getString("auffrischen")) }),
        })
      } catch (_) { /* Vergessen zählt auch, wenn Google gerade fehlt */ }
    }
    $app.delete(z)
  }
  $app.store().remove(merkplatz(e.auth.id))
  return e.noContent(204)
}

module.exports = { liste, termine, verbinden, zurueck, trennen }
