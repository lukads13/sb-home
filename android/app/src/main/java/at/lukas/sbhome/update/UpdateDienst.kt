package at.lukas.sbhome.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import at.lukas.sbhome.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

private val Context.updateEinstellungen by preferencesDataStore(name = "update")
private val START_ZAEHLER = intPreferencesKey("start_zaehler")

/** Sucht Updates in GitHub Releases, laedt die APK und startet die Installation. */
class UpdateDienst(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Zaehlt den App-Start und liefert die neue Startnummer. */
    suspend fun startZaehlen(): Int {
        var nummer = 0
        context.updateEinstellungen.edit {
            nummer = (it[START_ZAEHLER] ?: 0) + 1
            it[START_ZAEHLER] = nummer
        }
        return nummer
    }

    /** Fragt GitHub nach dem neuesten Release. Liefert null, wenn die App aktuell ist. */
    suspend fun suchen(): Update? = withContext(Dispatchers.IO) {
        val anfrage = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        client.newCall(anfrage).execute().use { antwort ->
            if (antwort.code == 404) return@withContext null // noch kein Release
            if (!antwort.isSuccessful) throw IOException("GitHub antwortet mit ${antwort.code}")
            val release = UpdateLogik.releaseLesen(antwort.body.string())
            UpdateLogik.updateAus(release, BuildConfig.VERSION_CODE)
        }
    }

    /** Laedt die APK in den Cache. */
    suspend fun herunterladen(update: Update): File = withContext(Dispatchers.IO) {
        val ordner = File(context.cacheDir, "updates").apply { mkdirs() }
        ordner.listFiles()?.forEach { it.delete() }
        val datei = File(ordner, "sb-home-${update.versionCode}.apk")
        val anfrage = Request.Builder().url(update.apkUrl).build()
        client.newCall(anfrage).execute().use { antwort ->
            if (!antwort.isSuccessful) throw IOException("Download fehlgeschlagen (${antwort.code})")
            datei.outputStream().use { antwort.body.byteStream().copyTo(it) }
        }
        datei
    }

    /** Darf die App Pakete installieren? Sonst muss die Freigabe erst erteilt werden. */
    fun darfInstallieren(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun freigabeOeffnen() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Oeffnet den Android-Installationsdialog fuer die heruntergeladene APK. */
    fun installieren(apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.dateien", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
