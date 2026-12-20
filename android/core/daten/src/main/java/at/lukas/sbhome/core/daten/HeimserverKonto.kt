package at.lukas.sbhome.core.daten

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Namen von Speicher und Schlüssel stammen aus der Zeit, als nur die Leseliste den Heimserver nutzte.
// Sie bleiben, damit nach Updates keine neue Anmeldung nötig ist.
internal val Context.leseEinstellungen by preferencesDataStore(name = "leseliste")
internal val PROFIL = stringPreferencesKey("profil")
internal val PASSWORT = stringPreferencesKey("passwort_verschluesselt")

data class Zugang(val profil: Profil, val passwort: String)

/** Die beiden Profile des Haushalts mit ihrem Konto am Heimserver. */
enum class Profil(val anzeige: String, val konto: String) {
    Lukas("Lukas", "lukas@heimserver.lan"),
    Juliane("Juliane", "juliane@heimserver.lan"),
}

/**
 * Merkt sich Profil und Passwort für den Heimserver. Das Passwort liegt verschlüsselt
 * mit einem Schlüssel aus dem Android-Keystore, der das Handy nie verlässt.
 */
class HeimserverKonto(private val context: Context) {

    suspend fun lesen(): Zugang? {
        val werte = context.leseEinstellungen.data.first()
        val profil = werte[PROFIL]?.let { n -> Profil.entries.firstOrNull { it.name == n } } ?: return null
        val passwort = werte[PASSWORT]?.let { runCatching { entschluesseln(it) }.getOrNull() } ?: return null
        return Zugang(profil, passwort)
    }

    suspend fun speichern(zugang: Zugang) {
        val verschluesselt = verschluesseln(zugang.passwort)
        context.leseEinstellungen.edit {
            it[PROFIL] = zugang.profil.name
            it[PASSWORT] = verschluesselt
        }
    }

    suspend fun loeschen() {
        context.leseEinstellungen.edit { it.clear() }
    }

    private fun schluessel(): SecretKey {
        val speicher = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (speicher.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val erzeuger = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        erzeuger.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return erzeuger.generateKey()
    }

    private fun verschluesseln(text: String): String {
        val cipher = Cipher.getInstance(VERFAHREN).apply { init(Cipher.ENCRYPT_MODE, schluessel()) }
        val daten = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return b64(cipher.iv) + ":" + b64(daten)
    }

    private fun entschluesseln(wert: String): String {
        val (iv, daten) = wert.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance(VERFAHREN)
        cipher.init(Cipher.DECRYPT_MODE, schluessel(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(daten), Charsets.UTF_8)
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private companion object {
        const val ALIAS = "sbhome_leseliste"
        const val VERFAHREN = "AES/GCM/NoPadding"
    }
}
