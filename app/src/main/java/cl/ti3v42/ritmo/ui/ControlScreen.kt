package cl.ti3v42.ritmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.ti3v42.ritmo.bt.BtLink
import cl.ti3v42.ritmo.bt.LinkState
import cl.ti3v42.ritmo.data.GameRepository

private val labels = listOf("R1", "R2", "R3", "Y1", "Y2", "Y3", "V2", "V3", "R5", "V4")
private const val TARGET = 8

@Composable
fun ControlScreen(game: GameRepository, btA: BtLink, btB: BtLink) {
    val ui by game.ui.collectAsState()
    val linkA by btA.state.collectAsState()
    val linkB by btB.state.collectAsState()
    val connected = linkA is LinkState.Connected

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Control del juego", style = MaterialTheme.typography.headlineSmall)
        StatusPill(
            text = when (val s = linkA) {
                is LinkState.Connected -> "A · conectado: ${s.deviceName}"
                is LinkState.Connecting -> "A · conectando…"
                is LinkState.Error -> "A · sin enlace: ${s.message}"
                LinkState.Disconnected -> "A · desconectado"
            },
            ok = linkA is LinkState.Connected
        )
        StatusPill(
            text = when (val s = linkB) {
                is LinkState.Connected -> "B · conectado: ${s.deviceName}"
                is LinkState.Connecting -> "B · conectando…"
                is LinkState.Error -> "B · sin enlace: ${s.message}"
                LinkState.Disconnected -> "B · desconectado"
            },
            ok = linkB is LinkState.Connected
        )

        SectionCard("Pista (posición recibida del Arduino)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEachIndexed { idx, label ->
                    val active = idx == ui.position
                    val isTarget = idx == TARGET
                    val color = when {
                        active && isTarget -> Color(0xFF168357)
                        active -> Color(0xFF176A86)
                        isTarget -> Color(0xFFC43B43).copy(alpha = 0.25f)
                        else -> Color(0xFFD7E1E5)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(2.dp, if (isTarget) Color(0xFFC43B43) else Color.Transparent, CircleShape)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("La meta es R5 (índice 8).", style = MaterialTheme.typography.bodySmall)
        }

        SectionCard("Estado") {
            LabeledValue("Último resultado", resultName(ui.lastResult))
            LabeledValue("Puntaje", ui.score.toString())
            LabeledValue("Récord (Arduino)", ui.highScoreRemote.toString())
            LabeledValue("Eventos en EEPROM", ui.eventsRemote.toString())
            LabeledValue("Gestos del sensor B", ui.sensorHits.toString())
            Spacer(Modifier.height(6.dp))
            Text(ui.lastMessage, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { game.sendHit() }, enabled = connected, modifier = Modifier.weight(1f)) {
                Text("Intento (H)")
            }
            OutlinedButton(onClick = { game.sendReset() }, enabled = connected, modifier = Modifier.weight(1f)) {
                Text("Reiniciar (R)")
            }
        }
        OutlinedButton(onClick = { game.requestStatus() }, enabled = connected, modifier = Modifier.fillMaxWidth()) {
            Text("Consultar estado (V)")
        }
    }
}

private fun resultName(code: String): String = when (code) {
    "S" -> "Acierto (S)"
    "E" -> "Muy temprano (E)"
    "L" -> "Muy tarde (L)"
    "Z" -> "Reinicio (Z)"
    else -> code
}
