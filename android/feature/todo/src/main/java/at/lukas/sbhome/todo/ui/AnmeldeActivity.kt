package at.lukas.sbhome.todo.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import at.lukas.sbhome.core.ui.ZIEL_MODUL
import at.lukas.sbhome.todo.MicrosoftKonto
import at.lukas.sbhome.todo.TodoLogik
import at.lukas.sbhome.todo.TodoModul

/**
 * Empfängt die Weiterleitung at.lukas.sbhome://todo?code=… aus dem Chrome-Tab, legt den Code für
 * das ViewModel ab und holt die App wieder nach vorn. CLEAR_TOP schließt dabei den Chrome-Tab.
 */
class AnmeldeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val daten = intent?.data
        if (daten != null) {
            val werte = daten.queryParameterNames.associateWith { daten.getQueryParameter(it) }
            MicrosoftKonto.rueckmeldung.value = TodoLogik.rueckmeldung(werte)
        }
        packageManager.getLaunchIntentForPackage(packageName)?.let { app ->
            app.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            app.putExtra(ZIEL_MODUL, TodoModul.id)
            startActivity(app)
        }
        finish()
    }
}
