package at.lukas.sbhome.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Dunkelblauer Seitenkopf aus Entwurf D. */
@Composable
fun Kopf(titel: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
    ) {
        Text(titel, color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
    }
}
