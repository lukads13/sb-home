package at.lukas.sbhome

import android.app.Application
import android.content.res.Configuration
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.ModulEinstellungen
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.ui.Aussehen
import at.lukas.sbhome.core.ui.ThemaWahl
import at.lukas.sbhome.core.ui.UmschlagWahl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** Meldet beim Start jedes Prozesses (auch für Hintergrund-Aufträge) die Module für den Abgleich an und lädt das Aussehen. */
class SbHomeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HeimserverAbgleich.module = alleAbgleicher(this)
        Aussehen.handyDunkel = resources.configuration.dunkel
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch { aussehenFolgen() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Aussehen.handyDunkel = newConfig.dunkel
    }

    /** Hier und nicht in der Hauptseite, weil auch Schnellnotiz und Teilen ohne sie aufgehen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun aussehenFolgen() {
        val module = ModulEinstellungen(this)
        ProfilSpeicher(this).profil
            .flatMapLatest { p -> if (p == null) flowOf(null to null) else module.aussehen(p) }
            // Lieber das gewohnte Aussehen als eine leere App
            .catch { emit(null to null) }
            .collect { (thema, umschlag) ->
                Aussehen.thema = ThemaWahl.entries.firstOrNull { it.name == thema } ?: ThemaWahl.Hell
                Aussehen.umschlag = UmschlagWahl.entries.firstOrNull { it.name == umschlag } ?: UmschlagWahl.Lila
                Aussehen.geladen = true
            }
    }

    private val Configuration.dunkel get() = uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
