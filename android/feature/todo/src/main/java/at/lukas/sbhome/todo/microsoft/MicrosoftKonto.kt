package at.lukas.sbhome.todo.microsoft

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import at.lukas.sbhome.feature.todo.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.todoEinstellungen by preferencesDataStore(name = "todo")
private val ERNEUERN = stringPreferencesKey("erneuern_verschluesselt")
private val VERIFIER = stringPreferencesKey("pkce_verifier")
private val STATE = stringPreferencesKey("pkce_state")

/**
 * Anmeldung bei Microsoft mit OAuth 2.0 und PKCE, ohne MSAL. Der Refresh-Token liegt verschlüsselt
 * mit einem Schlüssel aus dem Android-Keystore; der Zugangs-Token nur im Speicher.
 */
class MicrosoftKonto private constructor(private val context: Context) {
    private val http = OkHttpClient()
    private val sperre = Mutex()
    @Volatile private var token: Token? = null

    val eingerichtet: Boolean get() = CLIENT_ID.isNotBlank()

    suspend fun angemeldet(): Boolean = context.todoEinstellungen.data.first()[ERNEUERN] != null

    /** Adresse für den Chrome-Tab. Verifier und state bleiben gespeichert, bis die Antwort kommt. */
    suspend fun anmeldeAdresse(): String {
        val verifier = MicrosoftLogik.verifier()
        val state = MicrosoftLogik.state()
        context.todoEinstellungen.edit {
            it[VERIFIER] = verifier
            it[STATE] = state
        }
        return MicrosoftLogik.anmeldeAdresse(CLIENT_ID, MicrosoftLogik.challenge(verifier), state)
    }

    /** Tauscht den Code aus der Weiterleitung gegen Tokens. */
    suspend fun codeEinloesen(code: String, state: String?) {
        val werte = context.todoEinstellungen.data.first()
        val verifier = werte[VERIFIER] ?: throw IOException("Die Anmeldung wurde nicht in dieser App begonnen. Bitte nochmal.")
        if (state != werte[STATE]) throw IOException("Die Antwort von Microsoft passt nicht zur Anmeldung. Bitte nochmal.")
        val form = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", MicrosoftLogik.WEITERLEITUNG)
            .add("code_verifier", verifier)
            .add("scope", MicrosoftLogik.RECHTE)
            .build()
        val neu = tokenHolen(form, null)
        speichern(neu)
        context.todoEinstellungen.edit {
            it.remove(VERIFIER)
            it.remove(STATE)
        }
    }

    /** Gültiger Zugangs-Token; erneuert ihn bei Bedarf. Wirft [AnmeldungAbgelaufen]. */
    suspend fun zugang(erzwingen: Boolean = false): String = sperre.withLock {
        token?.takeIf { !erzwingen && it.ablauf > System.currentTimeMillis() }?.let { return it.zugang }
        val erneuern = context.todoEinstellungen.data.first()[ERNEUERN]
            ?.let { runCatching { entschluesseln(it) }.getOrNull() }
            ?: throw AnmeldungAbgelaufen()
        val form = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("grant_type", "refresh_token")
            .add("refresh_token", erneuern)
            .add("scope", MicrosoftLogik.RECHTE)
            .build()
        val neu = try {
            tokenHolen(form, erneuern)
        } catch (e: AnmeldungAbgelaufen) {
            abmelden()
            throw e
        }
        speichern(neu)
        neu.zugang
    }

    suspend fun abmelden() {
        token = null
        context.todoEinstellungen.edit { it.clear() }
    }

    private suspend fun tokenHolen(form: FormBody, altesErneuern: String?): Token = withContext(Dispatchers.IO) {
        val anfrage = Request.Builder().url("${MicrosoftLogik.ANMELDE_BASIS}/token").post(form).build()
        http.newCall(anfrage).execute().use { antwort ->
            val text = antwort.body.string()
            if (!antwort.isSuccessful) {
                if (MicrosoftLogik.istAbgelaufen(text)) throw AnmeldungAbgelaufen()
                throw IOException("Microsoft-Anmeldung fehlgeschlagen (${antwort.code})")
            }
            MicrosoftLogik.tokenLesen(text, System.currentTimeMillis(), altesErneuern)
        }
    }

    private suspend fun speichern(neu: Token) {
        token = neu
        val erneuern = neu.erneuern ?: return
        val verschluesselt = verschluesseln(erneuern)
        context.todoEinstellungen.edit { it[ERNEUERN] = verschluesselt }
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

    companion object {
        private const val ALIAS = "sbhome_todo"
        private const val VERFAHREN = "AES/GCM/NoPadding"
        val CLIENT_ID: String = BuildConfig.TODO_CLIENT_ID

        @Volatile private var einzig: MicrosoftKonto? = null

        fun von(context: Context): MicrosoftKonto =
            einzig ?: synchronized(this) { einzig ?: MicrosoftKonto(context.applicationContext).also { einzig = it } }

        /** Code aus der Weiterleitung, bis das ViewModel ihn einlöst. */
        val rueckmeldung = MutableStateFlow<MicrosoftLogik.Rueckmeldung?>(null)
    }
}
