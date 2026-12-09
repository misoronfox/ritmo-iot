package cl.ti3v42.ritmo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cl.ti3v42.ritmo.RitmoApp

private enum class Tab(val label: String, val short: String) {
    CONNECT("Conectar", "BT"),
    CONTROL("Control", "Juego"),
    HISTORY("Historial", "Hist"),
    ABOUT("Acerca de", "Info")
}

@Composable
fun RitmoNav(app: RitmoApp, username: String, onLogout: () -> Unit) {
    var tab by remember { mutableStateOf(Tab.CONNECT) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.short) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { inner ->
        val mod = Modifier.padding(inner)
        when (tab) {
            Tab.CONNECT -> Box(mod) { ConnectScreen(app.btA, app.btB) }
            Tab.CONTROL -> Box(mod) { ControlScreen(app.game, app.btA, app.btB) }
            Tab.HISTORY -> Box(mod) { HistoryScreen(app.game) }
            Tab.ABOUT -> Box(mod) {
                AboutScreen(app.auth, app.game, onLoggedOut = onLogout)
            }
        }
    }
}
