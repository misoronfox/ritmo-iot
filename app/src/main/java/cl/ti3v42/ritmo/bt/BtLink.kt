package cl.ti3v42.ritmo.bt

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import cl.ti3v42.ritmo.core.Protocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

sealed class LinkState {
    data object Disconnected : LinkState()
    data class Connecting(val attempt: Int) : LinkState()
    data class Connected(val deviceName: String, val mac: String) : LinkState()
    data class Error(val message: String) : LinkState()
}

class BtLink(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sppUuid: UUID = UUID.fromString(Protocol.SPP_UUID)

    private val _state = MutableStateFlow<LinkState>(LinkState.Disconnected)
    val state: StateFlow<LinkState> = _state.asStateFlow()

    private val _frames = MutableSharedFlow<Protocol.Frame>(extraBufferCapacity = 64)
    val frames: SharedFlow<Protocol.Frame> = _frames.asSharedFlow()

    private var socket: BluetoothSocket? = null
    private var readJob: Job? = null
    private var connectJob: Job? = null
    private var watchdogJob: Job? = null

    @Volatile private var lastFrameAt: Long = 0
    @Volatile private var userDisconnect = false
    private val txSeq = AtomicInteger(0)

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun adapter(): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter
    }

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BluetoothDevice> {
        if (!hasConnectPermission()) return emptyList()
        return try {
            adapter()?.bondedDevices?.toList().orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(mac: String) {
        disconnect(userInitiated = true)
        userDisconnect = false
        connectJob = scope.launch {
            var backoffMs = 1000L
            var attempt = 1
            while (isActive && !userDisconnect) {
                _state.value = LinkState.Connecting(attempt)
                try {
                    val dev = adapter()?.getRemoteDevice(mac)
                        ?: throw IOException("Adaptador Bluetooth no disponible.")
                    val sock = dev.createRfcommSocketToServiceRecord(sppUuid)
                    try { adapter()?.cancelDiscovery() } catch (_: SecurityException) {}
                    sock.connect()
                    socket = sock
                    lastFrameAt = System.currentTimeMillis()
                    txSeq.set(0)
                    val name = try { dev.name ?: mac } catch (_: SecurityException) { mac }
                    _state.value = LinkState.Connected(name, mac)
                    startReader(sock)
                    startWatchdog(mac)
                    return@launch
                } catch (e: Exception) {
                    closeSocket()
                    if (userDisconnect) return@launch
                    _state.value = LinkState.Error(e.message ?: "Error de conexión")
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(8000L)
                    attempt++
                }
            }
        }
    }

    fun disconnect(userInitiated: Boolean = true) {
        userDisconnect = userInitiated
        watchdogJob?.cancel()
        readJob?.cancel()
        connectJob?.cancel()
        closeSocket()
        _state.value = LinkState.Disconnected
    }

    fun send(cmd: Char, value: String = ""): Boolean {
        val sock = socket ?: return false
        val frame = Protocol.encode(txSeq.getAndIncrement() and 0xFF, cmd, value)
        return try {
            sock.outputStream.write(frame.toByteArray(Charsets.US_ASCII))
            sock.outputStream.flush()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startReader(sock: BluetoothSocket) {
        readJob?.cancel()
        readJob = scope.launch {
            try {
                val reader = BufferedReader(InputStreamReader(sock.inputStream, Charsets.US_ASCII))
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val frame = Protocol.decode(line) ?: continue
                    lastFrameAt = System.currentTimeMillis()
                    _frames.emit(frame)
                }
            } catch (_: Exception) {
                // caída: la vigila el watchdog
            }
        }
    }

    private fun startWatchdog(mac: String) {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (isActive && !userDisconnect) {
                delay(1000)
                val st = _state.value
                if (st is LinkState.Connected) {
                    val age = System.currentTimeMillis() - lastFrameAt
                    if (age > 4000) {
                        closeSocket()
                        _state.value = LinkState.Error("Sin respuesta del tablero (>4 s)")
                        delay(1000)
                        if (!userDisconnect) connect(mac) // reconexión automática
                        return@launch
                    }
                }
            }
        }
    }

    private fun closeSocket() {
        try { socket?.close() } catch (_: Exception) {}
        socket = null
    }
}
