package at.lukas.sbhome.core.daten

/** Ob dieses Handy am Heimserver angemeldet ist. Module fragen nur das, anmelden tut die Hülle. */
sealed interface AnmeldeStand {
    data object Abgemeldet : AnmeldeStand
    data class Angemeldet(val profil: Profil) : AnmeldeStand
    /** Der Pi lehnt das gespeicherte Passwort ab (z. B. dort geändert). Daten bleiben am Handy. */
    data class PasswortFalsch(val profil: Profil) : AnmeldeStand
}

object AnmeldeLogik {
    /**
     * Gilt eine gespeicherte Anmeldung? Nur mit Passwort und nur für das Profil des Handys;
     * eine Anmeldung eines anderen Profils zählt als abgemeldet.
     */
    fun stand(angemeldet: Profil?, mitPasswort: Boolean, handy: Profil?, falsch: Boolean): AnmeldeStand = when {
        angemeldet == null || !mitPasswort -> AnmeldeStand.Abgemeldet
        handy != null && handy != angemeldet -> AnmeldeStand.Abgemeldet
        falsch -> AnmeldeStand.PasswortFalsch(angemeldet)
        else -> AnmeldeStand.Angemeldet(angemeldet)
    }

    /** Die Seite „Heimserver-Passwort“ kommt einmal von selbst, solange niemand angemeldet ist. */
    fun fragen(stand: AnmeldeStand, gefragt: Boolean): Boolean = stand == AnmeldeStand.Abgemeldet && !gefragt
}
