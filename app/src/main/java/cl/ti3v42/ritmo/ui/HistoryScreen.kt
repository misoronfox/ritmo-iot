package cl.ti3v42.ritmo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.ti3v42.ritmo.data.GameEventEntity
import cl.ti3v42.ritmo.data.GameRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(game: GameRepository) {
    val scope = rememberCoroutineScope()
    val events by game.events.collectAsState(initial = emptyList())
    val pending by game.pendingCount.collectAsState(initial = 0)
    var msg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Historial", style = MaterialTheme.typography.headlineSmall)
        Text("Eventos guardados localmente en Room. La sincronización exporta un NDJSON a almacenamiento externo de la app.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusPill(text = "Pendientes: $pending", ok = pending == 0)
            Button(onClick = {
                scope.launch {
                    val res = game.syncPending()
                    msg = res.fold(
                        onSuccess = { "Sincronizados/exportados: $it" },
                        onFailure = { "Error: ${it.message}" }
                    )
                }
            }) { Text("Sincronizar") }
        }
        if (msg != null) Text(msg!!, color = MaterialTheme.colorScheme.primary)

        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(events, key = { it.id }) { e ->
                EventRow(e)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EventRow(e: GameEventEntity) {
    val fmt = remember { SimpleDateFormat("dd-MM HH:mm:ss", Locale.getDefault()) }
    val time = fmt.format(Date(e.ts))
    val label = when (e.result) {
        "S" -> "Acierto"
        "E" -> "Temprano"
        "L" -> "Tarde"
        "Z" -> "Reinicio"
        else -> e.result
    }
    val sync = if (e.synced == 1) "SUBIDO" else "PENDIENTE"
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text("$label · puntaje ${e.score}", fontWeight = FontWeight.Medium)
            Text("$time · pos ${e.position} · ${e.user}", style = MaterialTheme.typography.bodySmall)
        }
        Text(sync, style = MaterialTheme.typography.labelMedium)
    }
}
