package cl.ti3v42.ritmo.data

import android.content.Context
import cl.ti3v42.ritmo.bt.BtLink
import cl.ti3v42.ritmo.core.Protocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GameUiState(
    val position: Int = 0,
    val score: Int = 0,
    val lastResult: String = "-",
    val lastMessage: String = "Sin eventos",
    val highScoreRemote: Int = 0,
    val eventsRemote: Int = 0,
    val linkAlive: Boolean = false,
    val sensorHits: Int = 0
)

data class SyncReport(val count: Int, val destination: String)

/**
 * Centro de integración (D11 del PLAN.md): el celular mantiene dos enlaces SPP
 * en paralelo — btA al tablero (Arduino A) y btB al mando (Arduino B) — y reenvía
 * tramas entre ambos. Sin bucles: A solo responde a H/R/V; B solo emite H/R/V.
 *
 *   B (sensor D2, botón D7) --H/R--> A (pista, puntaje) --S/E/L/Z--> B (LEDs/buzzer)
 *   A --T/K/W--> UI del celular. El celular manda K a B cada 1 s (watchdog 4 s).
 */
class GameRepository(
    private val dao: GameEventDao,
    private val btA: BtLink,
    private val btB: BtLink,
    private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _ui = MutableStateFlow(GameUiState())
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    val events = dao.observeAll()
    val pendingCount = dao.observePendingCount()

    @Volatile private var currentUser: String = "anon"

    init {
        scope.launch { btA.frames.collect { fromA(it) } }
        scope.launch { btB.frames.collect { fromB(it) } }
        scope.launch {
            // Latido propio hacia B: su watchdog corta a los 4 s sin tramas.
            while (isActive) {
                delay(1000)
                btB.send('K', "")
            }
        }
    }

    fun setCurrentUser(username: String) {
        currentUser = username
    }

    fun sendHit(): Boolean = btA.send('H')

    fun sendReset(): Boolean = btA.send('R')

    fun requestStatus(): Boolean = btA.send('V')

    // ---- Arduino A -> UI y reenvío a B --------------------------------------

    private suspend fun fromA(frame: Protocol.Frame) {
        val cur = _ui.value
        when (frame.cmd) {
            'T' -> {
                val pos = frame.value.toIntOrNull()?.coerceIn(0, 9) ?: return
                _ui.value = cur.copy(position = pos, linkAlive = true)
            }
            'S', 'E', 'L' -> {
                val score = frame.value.toIntOrNull() ?: cur.score
                val msg = when (frame.cmd) {
                    'S' -> "¡Acierto! Puntaje $score"
                    'E' -> "Muy temprano. Puntaje $score"
                    else -> "Muy tarde. Puntaje $score"
                }
                _ui.value = cur.copy(
                    score = score,
                    lastResult = frame.cmd.toString(),
                    lastMessage = msg,
                    linkAlive = true
                )
                dao.insert(
                    GameEventEntity(
                        ts = System.currentTimeMillis(),
                        user = currentUser,
                        result = frame.cmd.toString(),
                        position = cur.position,
                        score = score,
                        synced = 0
                    )
                )
            }
            'Z' -> {
                _ui.value = cur.copy(
                    score = 0,
                    position = 0,
                    lastResult = "Z",
                    lastMessage = "Partida reiniciada",
                    linkAlive = true
                )
                dao.insert(
                    GameEventEntity(
                        ts = System.currentTimeMillis(),
                        user = currentUser,
                        result = "Z",
                        position = 0,
                        score = 0,
                        synced = 0
                    )
                )
            }
            'K' -> _ui.value = cur.copy(linkAlive = true)
            'W' -> {
                val parts = frame.value.split('.')
                val hs = parts.getOrNull(0)?.toIntOrNull() ?: cur.highScoreRemote
                val ev = parts.getOrNull(1)?.toIntOrNull() ?: cur.eventsRemote
                _ui.value = cur.copy(highScoreRemote = hs, eventsRemote = ev, linkAlive = true)
            }
            'X' -> _ui.value = cur.copy(
                lastMessage = "Error del tablero: ${frame.value}",
                linkAlive = true
            )
        }
        // Todo lo que emite A se reenvía a B: refresh de su watchdog + feedback.
        btB.send(frame.cmd, frame.value)
    }

    // ---- Arduino B -> reenvío a A ------------------------------------------

    private suspend fun fromB(frame: Protocol.Frame) {
        when (frame.cmd) {
            'H' -> {
                val cur = _ui.value
                _ui.value = cur.copy(sensorHits = cur.sensorHits + 1)
                if (!btA.send('H')) {
                    _ui.value = _ui.value.copy(
                        lastMessage = "Sensor de B detectado, pero sin enlace con Arduino A"
                    )
                }
            }
            'R' -> {
                if (!btA.send('R')) {
                    _ui.value = _ui.value.copy(
                        lastMessage = "Reinicio de B pedido, pero sin enlace con Arduino A"
                    )
                }
            }
            'V' -> btA.send('V')
        }
    }

    // ---- Persistencia / sincronización -------------------------------------

    suspend fun syncPending(): Result<Int> {
        val pending = dao.pending()
        if (pending.isEmpty()) return Result.success(0)
        return try {
            val dir = File(context.getExternalFilesDir("sync"), "")
            if (!dir.exists()) dir.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(dir, "events_$stamp.ndjson")
            file.bufferedWriter(Charsets.UTF_8).use { out ->
                for (e in pending) {
                    val obj = JSONObject()
                        .put("id", e.id)
                        .put("ts", e.ts)
                        .put("user", e.user)
                        .put("result", e.result)
                        .put("position", e.position)
                        .put("score", e.score)
                    out.appendLine(obj.toString())
                }
            }
            dao.markSynced(pending.map { it.id })
            Result.success(pending.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearLocal() {
        dao.deleteAll()
        _ui.value = GameUiState()
    }
}
