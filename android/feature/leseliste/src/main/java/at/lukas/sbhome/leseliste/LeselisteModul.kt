package at.lukas.sbhome.leseliste

import at.lukas.sbhome.core.ui.NeuErgebnis
import at.lukas.sbhome.core.ui.NeuArt
import at.lukas.sbhome.core.ui.ZIEL_SUCHE
import at.lukas.sbhome.core.ui.SuchTreffer
import at.lukas.sbhome.core.ui.SprungZurueck
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import at.lukas.sbhome.core.ui.PinnZettel
import at.lukas.sbhome.core.ui.PinnZeile
import at.lukas.sbhome.core.ui.PinnKarte
import at.lukas.sbhome.core.ui.Reiter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import androidx.activity.compose.BackHandler
import at.lukas.sbhome.leseliste.ui.KategorienSeite
import at.lukas.sbhome.leseliste.ui.LeselisteSeite
import at.lukas.sbhome.leseliste.ui.LeselisteViewModel
import java.time.LocalDate

/** Anmeldung des Moduls Bibliothek (früher Leseliste) bei der Hülle. Id bleibt „leseliste“. */
object LeselisteModul : SbModul {
    /** Ziel innerhalb des Moduls: Reiter Wiedervorlage. */
    const val WIEDERVORLAGE = "wiedervorlage"

    /** Sprungziel `eintrag/<id>`: öffnet einen Artikel oder ein Video. */
    const val ZIEL_EINTRAG = "eintrag/"

    override val id = "leseliste"
    override val titel = "Bibliothek"
    override val beschreibung = "Gespeicherte Artikel und Videos sichten und sortieren"
    override val symbol = Symbole.Buch
    override val farbe get() = Farben.Leseliste
    override val flaeche get() = Farben.LeselisteHell
    override val hatEinstellungen = true

    /** Einstellungen der Bibliothek: Kategorien selbst pflegen. */
    @Composable
    override fun Einstellungen(modifier: Modifier, zurueck: () -> Unit) {
        val vm: LeselisteViewModel = viewModel()
        BackHandler { zurueck() }
        KategorienSeite(modifier, vm, zurueck)
    }

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: LeselisteViewModel = viewModel()
        LaunchedEffect(ziel) {
            if (ziel == WIEDERVORLAGE) vm.zeigeWiedervorlage()
            if (ziel?.startsWith(ZIEL_EINTRAG) == true) vm.zeigeEintrag(ziel.removePrefix(ZIEL_EINTRAG))
            if (ziel?.startsWith(ZIEL_SUCHE) == true) vm.sucheOeffnen(ziel.removePrefix(ZIEL_SUCHE))
        }
        val z by vm.zustand.collectAsStateWithLifecycle()
        SprungZurueck(
            ziel?.takeIf { it != WIEDERVORLAGE }, offen = z.offenerEintrag != null || z.offenesVideo != null || z.suche != null,
            bleiben = z.rueckgaengig != null || z.fertigFrage != null, zurueck = zurueck,
        )
        LeselisteSeite(modifier, vm, zurueck)
    }

    /** Angefangenes hängt von selbst an der Pinnwand. */
    @Composable
    override fun pinnKarten(): List<PinnKarte> {
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        val alle = LeseLogik.angefangenes(z.eintraege, z.artikelInfos, z.videoStaende)
        if (z.profil == null || alle.isEmpty()) return emptyList()
        return listOf(PinnKarte("Angefangen", alle.take(3).map { (e, anteil) -> PinnZeile(e.id, LeseLogik.anzeigeTitel(e), ZIEL_EINTRAG + e.id, anteil) }))
    }

    @Composable
    override fun pinnZettel(eintraege: Set<String>): List<PinnZettel> {
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (z.profil == null) return emptyList()
        return z.eintraege.filter { it.id in eintraege }.map { e ->
            PinnZettel(e.id, LeseLogik.anzeigeTitel(e), LeseLogik.leseHinweis(z.artikelInfos[e.id]) ?: e.seite, ZIEL_EINTRAG + e.id)
        }
    }

    override val hatSuche = true

    @Composable
    override fun suchen(frage: String): List<SuchTreffer> {
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (z.profil == null) return emptyList()
        // Der Text gespeicherter Artikel liegt nur in der Datenbank.
        val imArtikel by produceState(emptySet<String>(), frage) { value = if (frage.length >= 3) vm.artikelMit(frage) else emptySet() }
        return remember(z.eintraege, z.notizen, imArtikel, frage) {
            LeseLogik.suchen(z.eintraege, z.notizen, imArtikel, frage).map { t ->
                SuchTreffer(t.eintrag.id, LeseLogik.anzeigeTitel(t.eintrag), t.notizAusschnitt ?: if (t.imArtikel) "Im Artikel, ${t.eintrag.seite}" else t.eintrag.seite, ZIEL_EINTRAG + t.eintrag.id)
            }
        }
    }

    @Composable
    override fun neuArt(): NeuArt? {
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (z.profil == null) return null
        return NeuArt(name = "Link", passt = { if (it.url != null) 5 else 0 }, nurLink = true, anlegen = { text, _ -> NeuErgebnis(text.url?.let { vm.linkSpeichern(it).id }) })
    }

    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es gleicht beim App-Start mit dem Heimserver ab.
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        val faellig = LeseLogik.faellig(z.eintraege, LocalDate.now()).size
        if (faellig == 0) return emptyList()
        return listOf(
            HeuteKarte(
                modul = id,
                farbe = farbe,
                titel = titel,
                text = if (faellig == 1) "1 Eintrag wartet in der Wiedervorlage auf dich." else "$faellig Einträge warten in der Wiedervorlage auf dich.",
                ziel = WIEDERVORLAGE,
            ),
        )
    }
}
