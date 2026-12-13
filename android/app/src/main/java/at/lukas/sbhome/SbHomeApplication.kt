package at.lukas.sbhome

import android.app.Application
import at.lukas.sbhome.core.daten.HeimserverAbgleich

/** Meldet beim Start jedes Prozesses (auch für Hintergrund-Aufträge) die Module für den Abgleich an. */
class SbHomeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HeimserverAbgleich.module = alleAbgleicher(this)
    }
}
