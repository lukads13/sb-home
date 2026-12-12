package at.lukas.sbhome.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ausschnitt der GitHub-Antwort auf GET /repos/{repo}/releases/latest. */
@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
)

/** Ein verfuegbares Update. */
data class Update(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val hinweise: String,
)

object UpdateLogik {
    private val json = Json { ignoreUnknownKeys = true }

    /** Alle wie viele App-Starts automatisch gesucht wird. */
    const val STARTS_PRO_PRUEFUNG = 10

    /** Tags heissen v0.1.<versionCode>; die letzte Zahl ist der versionCode. */
    fun versionCodeAusTag(tag: String): Int? =
        Regex("""(\d+)$""").find(tag.trim())?.value?.toIntOrNull()

    fun releaseLesen(text: String): GitHubRelease = json.decodeFromString(text)

    /** Liefert ein Update, wenn das Release neuer ist und eine APK enthaelt. */
    fun updateAus(release: GitHubRelease, aktuellerVersionCode: Int): Update? {
        val code = versionCodeAusTag(release.tagName) ?: return null
        if (code <= aktuellerVersionCode) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
        return Update(
            versionCode = code,
            versionName = release.tagName.removePrefix("v"),
            apkUrl = apk.downloadUrl,
            hinweise = release.body.orEmpty(),
        )
    }

    /** true, wenn bei diesem Start (gezaehlt ab 1) automatisch gesucht werden soll. */
    fun sollAutomatischPruefen(startNummer: Int): Boolean =
        startNummer > 0 && startNummer % STARTS_PRO_PRUEFUNG == 0
}
