package at.lukas.sbhome.notizen.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.notizen.NotizModul

@Composable
internal fun EinstellungenSeite(modifier: Modifier, zurueck: () -> Unit) {
    val context = LocalContext.current
    var symbol by remember { mutableStateOf(LauncherSymbol.an(context)) }
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        Kopf("Einstellungen", unter = "Notizen", zurueck = zurueck, einstellungen = null)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Row(
                Modifier.fillMaxWidth().toggleable(value = symbol, role = Role.Switch) { an -> LauncherSymbol.setzen(context, an); symbol = an },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("„Neue Notiz“ als eigenes Symbol", style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
                    Text(
                        "Steht im Launcher neben SB Home und öffnet gleich ein leeres Feld. Es kann ein paar Sekunden dauern, bis der Launcher die Änderung zeigt.",
                        style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
                    )
                }
                Switch(checked = symbol, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = NotizModul.farbe))
            }
            Text(
                "Ohne eigenes Symbol kommst du auch über das Symbol von SB Home hin: lange drücken, im Niagara Launcher nach rechts wischen, dann „Neue Notiz“.",
                style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
            )
        }
    }
}

/** Das zweite Symbol im Launcher (activity-alias im Manifest), an und aus ohne Neustart der App. */
private object LauncherSymbol {
    private fun name(context: Context) = ComponentName(context.packageName, "at.lukas.sbhome.notizen.NeueNotiz")

    fun an(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(name(context)) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    fun setzen(context: Context, an: Boolean) = context.packageManager.setComponentEnabledSetting(
        name(context),
        // „Default“ heißt laut Manifest: an
        if (an) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )
}
