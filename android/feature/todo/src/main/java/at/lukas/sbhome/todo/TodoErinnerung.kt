package at.lukas.sbhome.todo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.ui.ZIEL_MODUL
import at.lukas.sbhome.core.ui.ZIEL_SEITE
import at.lukas.sbhome.feature.todo.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Erinnerungen am Handy. Der Pi verschickt nichts: Jedes Handy plant für sich mit WorkManager
 * (übersteht einen Neustart) und meldet sich zur Zeit der Erinnerung mit „Erledigt“ und „In 1 Stunde“.
 */
object TodoErinnerung {
    private const val KANAL = "todo_erinnerung"
    private const val ABLAGE = "todo_erinnerung_geplant"
    private const val ARBEIT = "todo_erinnerung_"
    const val ZIEL_AUFGABE = TodoZeit.ZIEL_AUFGABE
    private val sperre = Mutex()

    /** Plant alle Erinnerungen nach dem Stand am Handy neu; nur, was sich geändert hat. */
    suspend fun planen(context: Context) = sperre.withLock {
        val ctx = context.applicationContext
        val speicher = TodoSpeicher.von(ctx)
        if (!speicher.stand.value.geladen) speicher.laden()
        val stand = speicher.stand.value
        val ich = ProfilSpeicher(ctx).profil.first()?.anzeige
        val soll = ErinnerLogik.zuPlanen(stand.aufgaben, stand.listen, ich, Instant.now())
        val prefs = ctx.getSharedPreferences(ABLAGE, Context.MODE_PRIVATE)
        val bisher = prefs.all.mapNotNull { (id, wert) -> (wert as? Long)?.let { id to Instant.ofEpochMilli(it) } }.toMap()
        val plan = ErinnerLogik.abgleichen(bisher, soll)
        val wm = WorkManager.getInstance(ctx)
        plan.weg.forEach { wm.cancelUniqueWork(ARBEIT + it) }
        plan.neu.forEach { (id, zeit) ->
            val verzoegerung = Duration.between(Instant.now(), zeit).toMillis().coerceAtLeast(0)
            val arbeit = OneTimeWorkRequestBuilder<ErinnerArbeit>()
                .setInitialDelay(verzoegerung, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("id" to id, "zeit" to zeit.toEpochMilli()))
                .build()
            wm.enqueueUniqueWork(ARBEIT + id, androidx.work.ExistingWorkPolicy.REPLACE, arbeit)
        }
        prefs.edit().clear().apply { soll.forEach { (id, t) -> putLong(id, t.toEpochMilli()) } }.apply()
    }

    /** Ohne Warten auf den Aufrufer, z. B. aus dem Abgleich oder einem Empfänger. */
    fun planenSpaeter(context: Context) {
        CoroutineScope(Dispatchers.IO).launch { runCatching { planen(context) } }
    }

    internal fun melden(context: Context, a: Aufgabe, listenName: String?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "To-do: Erinnerungen", NotificationManager.IMPORTANCE_HIGH))
        val nr = nummer(a.id)
        val oeffnen = PendingIntent.getActivity(
            context,
            nr,
            // Startet die App über ihren Eintrag im Launcher; die Hülle öffnet dann das Modul und die Aufgabe.
            (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
                .putExtra(ZIEL_MODUL, TodoModul.id)
                .putExtra(ZIEL_SEITE, ZIEL_AUFGABE + a.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun aktion(was: String) = PendingIntent.getBroadcast(
            context,
            nr * 2 + if (was == ErinnerEmpfaenger.ERLEDIGT) 0 else 1,
            Intent(context, ErinnerEmpfaenger::class.java).setAction(was).putExtra("id", a.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = listOfNotNull(listenName, a.faellig?.let { "fällig " + TodoLogik.faelligText(it, LocalDate.now()).lowercase() }).joinToString(" · ")
        val n = NotificationCompat.Builder(context, KANAL)
            .setSmallIcon(R.drawable.ic_todo)
            .setContentTitle(a.titel)
            .setContentText(text)
            .setContentIntent(oeffnen)
            .setAutoCancel(true)
            .addAction(0, "Erledigt", aktion(ErinnerEmpfaenger.ERLEDIGT))
            .addAction(0, "In 1 Stunde", aktion(ErinnerEmpfaenger.SPAETER))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(nr, n) }
    }

    internal fun nummer(id: String) = 7000 + (id.hashCode() and 0xFFFF)
}

/** Läuft zur Zeit der Erinnerung. Meldet sich nur, wenn die Aufgabe noch offen ist und die Zeit noch stimmt. */
class ErinnerArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.success()
        val zeit = inputData.getLong("zeit", 0)
        val speicher = TodoSpeicher.von(applicationContext)
        speicher.laden()
        val stand = speicher.stand.value
        val a = stand.aufgaben.firstOrNull { it.id == id } ?: return Result.success()
        val liste = stand.listen.firstOrNull { it.id == a.liste }
        val ich = ProfilSpeicher(applicationContext).profil.first()?.anzeige
        if (!a.erledigt && a.erinnerung?.toEpochMilli() == zeit && ErinnerLogik.fuerMich(a, liste, ich)) {
            TodoErinnerung.melden(applicationContext, a, liste?.name)
        }
        return Result.success()
    }
}

/** Knöpfe in der Benachrichtigung: „Erledigt“ hakt ab, „In 1 Stunde“ verschiebt die Erinnerung. */
class ErinnerEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        val ctx = context.applicationContext
        val fertig = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val aenderungen = TodoAenderungen(ctx)
                when (intent.action) {
                    ERLEDIGT -> aenderungen.abhaken(id, Instant.now(), LocalDate.now(), nurAbhaken = true)
                    SPAETER -> aenderungen.aufgabeAendern(id) { it.copy(erinnerung = Instant.now().plus(Duration.ofHours(1))) }
                }
                NotificationManagerCompat.from(ctx).cancel(TodoErinnerung.nummer(id))
                TodoErinnerung.planen(ctx)
            } finally {
                fertig.finish()
            }
        }
    }

    companion object {
        const val ERLEDIGT = "at.lukas.sbhome.todo.ERLEDIGT"
        const val SPAETER = "at.lukas.sbhome.todo.SPAETER"
    }
}
