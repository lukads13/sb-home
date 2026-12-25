package at.lukas.sbhome.core.daten

import android.content.Context
import android.net.ConnectivityManager
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Angemeldet am Heimserver, für einen Abgleich. */
data class Sitzung(val pb: PocketBase, val token: String, val besitzer: String)

/**
 * Was ein Modul für den gemeinsamen Abgleich beiträgt. Senden macht die Zentrale aus der
 * [Warteschlange]; das Modul holt den Stand des Servers und entscheidet bei Konflikten.
 */
interface Abgleicher {
    /** Die PocketBase-Sammlungen des Moduls. */
    val sammlungen: Set<String>

    /**
     * Der Server hat eine Änderung abgelehnt: [Gesendet.GibtEsSchon] beim Anlegen (z. B. gleiche Adresse
     * unter anderer Id) oder [Gesendet.NichtMehrDa] beim Ändern. Die Änderung ist danach aus der
     * Warteschlange entfernt; das Modul räumt seinen Speicher auf.
     */
    suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) {}

    /**
     * Holt den Stand des Servers und führt ihn mit dem Speicher am Handy zusammen. Läuft nach dem Senden.
     * `wartend` sind je Sammlung die Ids, die noch in der Warteschlange stehen.
     */
    suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>)

    /** Nach einem gelungenen Abgleich, z. B. Artikel vorab holen. `wlan` = Netz ohne Volumenbegrenzung. */
    suspend fun nachAbgleich(wlan: Boolean) {}
}

/** Wie der Heimserver gerade steht, für die Leiste aus Entwurf D2. */
enum class HeimserverZustand { Ruhe, Laeuft, NichtErreichbar }

/**
 * Gemeinsamer Abgleich aller Module mit dem Heimserver: einmal anmelden, die Warteschlange senden,
 * dann holt jedes Modul seinen Stand. Ohne Netz bleibt alles am Handy, WorkManager versucht es wieder.
 */
object HeimserverAbgleich {
    private val sperre = Mutex()
    private val _zustand = MutableStateFlow(HeimserverZustand.Ruhe)
    val zustand: StateFlow<HeimserverZustand> = _zustand

    private val _letzter = MutableStateFlow<Instant?>(null)
    /** Zeitpunkt des letzten gelungenen Abgleichs in diesem Prozess. */
    val letzter: StateFlow<Instant?> = _letzter

    /** Die Module, die mitmachen. Die Hülle setzt sie beim Start der App. */
    @Volatile var module: List<Abgleicher> = emptyList()

    /**
     * Gleicht jetzt ab. Liefert true, wenn alles geklappt hat, niemand angemeldet ist oder der Pi das
     * Passwort ablehnt (dann zeigt [HeimserverSitzung] das an); false, wenn der Heimserver nicht erreichbar war.
     */
    suspend fun abgleichen(context: Context): Boolean = sperre.withLock {
        val zugang = HeimserverKonto(context).lesen() ?: return@withLock true
        // Eine Anmeldung eines anderen Profils gilt nicht (siehe AnmeldeLogik); die Hülle fragt neu.
        val handy = ProfilSpeicher(context).profil.first()
        if (handy != null && handy != zugang.profil) return@withLock true
        _zustand.value = HeimserverZustand.Laeuft
        val fehler = runCatching { durchfuehren(context, zugang) }.exceptionOrNull()
        // Ein abgelehntes Passwort wird durch Wiederholen nicht besser: melden und aufhören.
        HeimserverSitzung.passwortFalsch(fehler is FalschesPasswort)
        if (fehler is FalschesPasswort) {
            _zustand.value = HeimserverZustand.Ruhe
            return@withLock true
        }
        val ok = fehler == null
        _zustand.value = if (ok) HeimserverZustand.Ruhe else HeimserverZustand.NichtErreichbar
        if (ok) {
            _letzter.value = Instant.now()
            val wlan = !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
            module.forEach { m -> runCatching { m.nachAbgleich(wlan) } }
        }
        ok
    }

    private suspend fun durchfuehren(context: Context, zugang: Zugang) {
        val pb = PocketBase()
        val anmeldung = pb.anmelden(zugang.profil.konto, zugang.passwort)
        val sitzung = Sitzung(pb, anmeldung.token, anmeldung.record.id)
        val schlange = Warteschlange.von(context)

        for (a in schlange.alle()) {
            val ergebnis = senden(sitzung, a)
            if (ergebnis != Gesendet.Ok && a.art != Art.Loeschen) {
                module.firstOrNull { a.sammlung in it.sammlungen }?.abgelehnt(a, ergebnis)
            }
            schlange.erledigt(a)
        }

        for (m in module) {
            val wartend = m.sammlungen.associateWith { schlange.wartend(it) }
            m.holen(sitzung, wartend)
        }
    }

    /**
     * Sendet eine Änderung. Anlegen mit einer Id, die es schon gibt (Wiederholung nach Zeitüberschreitung),
     * gilt als Ändern. Löschen von etwas, das es nicht mehr gibt, ist erledigt.
     */
    private suspend fun senden(s: Sitzung, a: Aenderung): Gesendet = when (a.art) {
        Art.Loeschen -> s.pb.loeschen(s.token, a.sammlung, a.id).let { Gesendet.Ok }
        Art.Aendern -> s.pb.senden(s.token, a.sammlung, a.id, neu = false, felder = a.felder)
        Art.Anlegen -> when (val r = s.pb.senden(s.token, a.sammlung, a.id, neu = true, felder = AbgleichLogik.mitId(a))) {
            Gesendet.GibtEsSchon ->
                // Gibt es die eigene Id schon, war es eine Wiederholung; sonst ein echter Konflikt.
                if (s.pb.senden(s.token, a.sammlung, a.id, neu = false, felder = a.felder) == Gesendet.Ok) Gesendet.Ok else r
            else -> r
        }
    }

    /** Legt eine Änderung ab und plant einen baldigen Abgleich. */
    suspend fun aendern(context: Context, sammlung: String, id: String, art: Art, felder: JsonObject = JsonObject(emptyMap())) {
        Warteschlange.von(context).ablegen(sammlung, id, art, felder)
        bald(context)
    }

    private val mitNetz = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Bald abgleichen, sobald Netz da ist. Mehrere Änderungen kurz hintereinander gehen in einem Lauf raus
     * (der Auftrag wartet [SAMMELN_S] Sekunden). Bei Fehlern wiederholt WorkManager mit wachsendem Abstand.
     */
    fun bald(context: Context) {
        val arbeit = OneTimeWorkRequestBuilder<HeimserverArbeit>()
            .setInitialDelay(SAMMELN_S, TimeUnit.SECONDS)
            .setConstraints(mitNetz)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(BALD, ExistingWorkPolicy.REPLACE, arbeit)
    }

    /** Regelmäßig alle 6 Stunden abgleichen (nach der Anmeldung). */
    fun einrichten(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            REGEL,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HeimserverArbeit>(6, TimeUnit.HOURS).setConstraints(mitNetz).build(),
        )
    }

    /** Beim Abmelden vom Heimserver oder Profilwechsel: Aufträge beenden, Warteschlange und Pinnwand leeren. */
    suspend fun abmelden(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(BALD)
        wm.cancelUniqueWork(REGEL)
        Warteschlange.von(context).leeren()
        PinnwandSpeicher.von(context).leeren()
        SammlungSpeicher.von(context).leeren()
    }

    private const val SAMMELN_S = 20L
    private const val BALD = "heimserver_abgleich"
    private const val REGEL = "heimserver_abgleich_regel"
}

/** Der WorkManager-Auftrag für den gemeinsamen Abgleich. */
class HeimserverArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (HeimserverAbgleich.abgleichen(applicationContext)) Result.success()
        else if (runAttemptCount < 6) Result.retry() else Result.failure()
}
