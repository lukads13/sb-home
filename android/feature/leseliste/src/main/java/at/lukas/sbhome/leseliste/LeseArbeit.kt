package at.lukas.sbhome.leseliste

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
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
import at.lukas.sbhome.core.ui.ZIEL_MODUL
import at.lukas.sbhome.core.ui.ZIEL_SEITE
import at.lukas.sbhome.feature.leseliste.R
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Plant Abgleich und Erinnerungen der Leseliste mit WorkManager. */
object LesePlaner {
    private val mitNetz = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Bald abgleichen, sobald Netz da ist. Bei Fehlern wiederholt WorkManager mit wachsendem Abstand. */
    fun bald(context: Context) {
        val arbeit = OneTimeWorkRequestBuilder<AbgleichArbeit>()
            .setConstraints(mitNetz)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("lese_abgleich", ExistingWorkPolicy.REPLACE, arbeit)
    }

    /** Regelmäßig abgleichen und täglich um 8 Uhr an fällige Wiedervorlagen erinnern. */
    fun einrichten(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            "lese_abgleich_regel",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AbgleichArbeit>(6, TimeUnit.HOURS).setConstraints(mitNetz).build(),
        )
        val jetzt = LocalDateTime.now()
        var acht = LocalDate.now().atTime(LocalTime.of(8, 0))
        if (!acht.isAfter(jetzt)) acht = acht.plusDays(1)
        wm.enqueueUniquePeriodicWork(
            "lese_erinnerung",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ErinnerungArbeit>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(jetzt, acht).toMinutes(), TimeUnit.MINUTES)
                .build(),
        )
    }

    fun abmelden(context: Context) {
        val wm = WorkManager.getInstance(context)
        listOf("lese_abgleich", "lese_abgleich_regel", "lese_erinnerung").forEach { wm.cancelUniqueWork(it) }
    }
}

class AbgleichArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ok = runCatching { LeseAbgleich(applicationContext).abgleichen() }.isSuccess
        if (!ok) return if (runAttemptCount < 6) Result.retry() else Result.failure()
        artikelVorab()
        return Result.success()
    }

    /** Im WLAN Artikel für „Neu“ und „Wiedervorlage“ vorab holen, damit sie offline lesbar sind. */
    private suspend fun artikelVorab() {
        val netz = applicationContext.getSystemService(ConnectivityManager::class.java)
        if (netz.isActiveNetworkMetered) return
        val speicher = LeseSpeicher.von(applicationContext)
        val schon = speicher.artikelIds()
        val leser = ArtikelLeser()
        speicher.eintraege()
            .filter { it.status in setOf(Status.Neu.text, Status.Wiedervorlage.text) && it.id !in schon && !LeseLogik.istVideo(it.url) }
            .sortedByDescending { it.gespeichert }
            .take(30)
            .forEach { e -> runCatching { speicher.artikelSpeichern(e.id, leser.holen(e.url)) } }
    }
}

class ErinnerungArbeit(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val faellig = LeseLogik.faellig(LeseSpeicher.von(applicationContext).eintraege(), LocalDate.now())
        if (faellig.isNotEmpty()) erinnern(applicationContext, faellig)
        return Result.success()
    }
}

private const val KANAL = "leseliste_wiedervorlage"

fun erinnern(context: Context, faellig: List<Eintrag>) {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
        android.os.Build.VERSION.SDK_INT >= 33
    ) return
    val nm = context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(KANAL, "Leseliste: Wiedervorlage", NotificationManager.IMPORTANCE_DEFAULT))
    val oeffnen = PendingIntent.getActivity(
        context,
        1,
        // Startet die App über ihren Eintrag im Launcher; die Hülle öffnet dann das Modul.
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .putExtra(ZIEL_MODUL, LeselisteModul.id)
            .putExtra(ZIEL_SEITE, LeselisteModul.WIEDERVORLAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val titel = if (faellig.size == 1) "1 Eintrag zur Wiedervorlage" else "${faellig.size} Einträge zur Wiedervorlage"
    val text = faellig.take(3).joinToString(", ") { LeseLogik.anzeigeTitel(it) }
    val n = NotificationCompat.Builder(context, KANAL)
        .setSmallIcon(R.drawable.ic_leseliste)
        .setContentTitle(titel)
        .setContentText(text)
        .setContentIntent(oeffnen)
        .setAutoCancel(true)
        .build()
    runCatching { NotificationManagerCompat.from(context).notify(42, n) }
}
