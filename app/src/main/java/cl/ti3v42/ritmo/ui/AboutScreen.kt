package cl.ti3v42.ritmo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.ti3v42.ritmo.data.AuthRepository
import cl.ti3v42.ritmo.data.GameRepository
import kotlinx.coroutines.launch

@Composable
fun AboutScreen(
    auth: AuthRepository,
    game: GameRepository,
    onLoggedOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Acerca de / Seguridad", style = MaterialTheme.typography.headlineSmall)

        SectionCard("Versión") {
            LabeledValue("App", "Ritmo IoT 1.0")
            LabeledValue("minSdk / target", "24 / 34")
            LabeledValue("Protocolo", "v2 (\$seq,CMD,VAL*CRC8)")
            LabeledValue("Transporte", "Bluetooth Classic SPP (HC-05)")
        }

        SectionCard("Seguridad y datos (ISO/IEC 27400)") {
            Text("• Credenciales: PBKDF2 con salt aleatorio, 120k iteraciones; nunca texto plano.")
            Text("• Control de acceso: sesión local, bloqueo 60 s tras 5 intentos fallidos.")
            Text("• Datos mínimos: solo usuario, eventos de juego y timestamp.")
            Text("• Integridad: tramas con CRC-8 y secuencia; comandos desconocidos se rechazan.")
            Text("• Transporte: SPP enlace punto a punto; limitación: sin cifrado E2E de aplicación (se mitiga con emparejamiento BT + lista blanca de comandos).")
            Text("• Disponibilidad: almacenamiento local (Room) + outbox para sincronización externa.")
        }

        SectionCard("Privacidad") {
            Text("Puedes borrar la cuenta local y todos los eventos almacenados en este dispositivo.")
            Spacer(Modifier.height(8.dp))
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = {
                    scope.launch {
                        game.clearLocal()
                        auth.deleteAll()
                        msg = "Datos locales borrados."
                        onLoggedOut()
                    }
                }
            ) { Text("Borrar cuenta y datos locales") }
            if (msg != null) Text(msg!!)
        }
    }
}
