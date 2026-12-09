package cl.ti3v42.ritmo.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.ti3v42.ritmo.bt.BtLink
import cl.ti3v42.ritmo.bt.LinkState

private fun requiredPerms(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

/**
 * Dos paneles independientes (D11): el celular abre una sesión SPP a cada HC-05.
 * MACs guardadas en claves separadas: mac_a (tablero) y mac_b (mando).
 */
@Composable
fun ConnectScreen(btA: BtLink, btB: BtLink) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Conexión Bluetooth · doble enlace", style = MaterialTheme.typography.headlineSmall)
        Text(
            "El celular mantiene dos sesiones SPP en paralelo: una al HC-05 de Arduino A " +
                "(tablero) y otra al HC-05 de Arduino B (mando con sensor). " +
            "Ambos HC-05 deben estar en modo esclavo (AT+ROLE=0).",
            style = MaterialTheme.typography.bodySmall
        )
        LinkPanel(
            title = "Arduino A · tablero (pista y puntaje)",
            bt = btA,
            prefKey = "mac_a",
            prefLabel = "HC-05 A"
        )
        LinkPanel(
            title = "Arduino B · mando (sensor y feedback)",
            bt = btB,
            prefKey = "mac_b",
            prefLabel = "HC-05 B"
        )
    }
}

@Composable
private fun LinkPanel(title: String, bt: BtLink, prefKey: String, prefLabel: String) {
    val context = LocalContext.current
    val state by bt.state.collectAsState()
    var selectedMac by remember { mutableStateOf<String?>(null) }
    var hasPerm by remember { mutableStateOf(bt.hasConnectPermission()) }
    var devices by remember { mutableStateOf(bt.bondedDevices()) }

    val prefs = remember { context.getSharedPreferences("ritmo", 0) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        hasPerm = granted.values.all { it }
        if (hasPerm) devices = bt.bondedDevices()
    }

    LaunchedEffect(Unit) {
        val saved = prefs.getString(prefKey, null)
        if (saved != null) selectedMac = saved
    }

    SectionCard(title) {
        val connected = state is LinkState.Connected
        StatusPill(
            text = when (val s = state) {
                is LinkState.Disconnected -> "$prefLabel: desconectado"
                is LinkState.Connecting -> "$prefLabel: conectando… intento ${s.attempt}"
                is LinkState.Connected -> "$prefLabel: conectado a ${s.deviceName}"
                is LinkState.Error -> "$prefLabel: ${s.message}"
            },
            ok = connected
        )

        if (!hasPerm) {
            Button(onClick = { launcher.launch(requiredPerms()) }) {
                Text("Conceder permisos Bluetooth")
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val mac = selectedMac ?: return@Button
                        prefs.edit().putString(prefKey, mac).apply()
                        bt.connect(mac)
                    },
                    enabled = selectedMac != null && !connected
                ) { Text("Conectar") }
                OutlinedButton(onClick = { bt.disconnect(userInitiated = true) }) { Text("Desconectar") }
                OutlinedButton(onClick = { devices = bt.bondedDevices() }) { Text("Actualizar") }
            }

            if (devices.isEmpty()) {
                Text(
                    "Sin dispositivos emparejados. Empareja $prefLabel en Ajustes de Android.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                LazyColumn(modifier = Modifier.height(150.dp)) {
                    items(devices) { dev ->
                        val name = try {
                            dev.name ?: "(sin nombre)"
                        } catch (_: SecurityException) {
                            "(sin permiso)"
                        }
                        val mac = dev.address
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedMac = mac }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedMac == mac, onClick = { selectedMac = mac })
                            Column {
                                Text(name, style = MaterialTheme.typography.bodyMedium)
                                Text(mac, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
