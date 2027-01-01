package com.example.data.auth

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.coroutines.resume

data class DiscoveredTvDevice(
    val serviceName: String,
    val displayName: String,
    val host: String,
    val port: Int,
)

/**
 * Ephemeral, zero-persistence local Wi-Fi/LAN companion pairing between a Signage Phone
 * (where Google Play Services permits Drive OAuth) and a Signage Android TV
 * (where Android TV Play Services blocks drive.readonly).
 *
 * Security model:
 * - Short-lived read-only access token moves strictly RAM-to-RAM over LAN TCP.
 * - Protected by a single-use 6-digit PIN verified with constant-time comparison
 *   and automatic PIN regeneration after 5 failed attempts.
 * - Never writes OAuth tokens to disk, DataStore, or Firestore.
 */
object TvCompanionAuth {
    private const val TAG = "TvCompanionAuth"
    const val NSD_SERVICE_TYPE = "_signagesync._tcp."
    private const val MAX_PAYLOAD_CHARS = 8192
    private const val MAX_PIN_ATTEMPTS = 5
    private val secureRandom = SecureRandom()

    fun generatePairingPin(): String =
        String.format("%06d", secureRandom.nextInt(1_000_000))

    fun getLocalLanAddresses(): List<String> {
        val siteLocal = mutableListOf<String>()
        val otherIpv4 = mutableListOf<String>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase()
                if (name.startsWith("tun") || name.startsWith("tap") || name.startsWith("ppp") || name.startsWith("rmnet")) {
                    continue
                }
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (addr.isSiteLocalAddress) siteLocal.add(host) else otherIpv4.add(host)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect network interfaces: ${e.message}")
        }
        return (siteLocal + otherIpv4).distinct()
    }

    class TvPairingServer(private val context: Context) {
        private var serverSocket: ServerSocket? = null
        private var acceptJob: Job? = null
        private var nsdManager: NsdManager? = null
        private var regListener: NsdManager.RegistrationListener? = null

        @Volatile
        private var currentPin: String = generatePairingPin()

        @Volatile
        private var failedAttempts: Int = 0

        @Volatile
        private var stopped: Boolean = false

        fun start(
            scope: CoroutineScope,
            onReady: (hostAddresses: List<String>, port: Int, pin: String) -> Unit,
            onPinRegenerated: (String) -> Unit,
            onStatusMessage: (String) -> Unit,
            onTokenReceived: (String) -> Unit,
            onError: (String) -> Unit,
        ) {
            stop()
            stopped = false
            currentPin = generatePairingPin()
            failedAttempts = 0

            acceptJob = scope.launch(Dispatchers.IO) {
                try {
                    val ss = ServerSocket(0)
                    serverSocket = ss
                    val port = ss.localPort
                    val hosts = getLocalLanAddresses()

                    registerNsdService(port)

                    withContext(Dispatchers.Main) {
                        onReady(hosts, port, currentPin)
                    }

                    while (isActive && !stopped && !ss.isClosed) {
                        val client = try {
                            ss.accept()
                        } catch (_: Exception) {
                            break
                        }
                        handleClientSocket(
                            client = client,
                            onPinRegenerated = onPinRegenerated,
                            onStatusMessage = onStatusMessage,
                            onTokenReceived = onTokenReceived,
                        )
                    }
                } catch (e: Exception) {
                    if (!stopped) {
                        Log.e(TAG, "TV pairing server failed", e)
                        withContext(Dispatchers.Main) {
                            onError(e.localizedMessage ?: "Unable to start Wi-Fi pairing listener.")
                        }
                    }
                }
            }
        }

        private suspend fun handleClientSocket(
            client: Socket,
            onPinRegenerated: (String) -> Unit,
            onStatusMessage: (String) -> Unit,
            onTokenReceived: (String) -> Unit,
        ) {
            try {
                client.use { sock ->
                    sock.soTimeout = 4000
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))

                    val rawLine = readBoundedLine(reader, MAX_PAYLOAD_CHARS)
                    if (rawLine.isNullOrBlank()) {
                        writeResponse(writer, ok = false, error = "Empty pairing payload.")
                        return
                    }

                    val json = JSONObject(rawLine)
                    val pin = json.optString("pin").trim()
                    val token = json.optString("accessToken").trim()

                    val pinValid = pin.length == 6 && MessageDigest.isEqual(
                        pin.toByteArray(Charsets.UTF_8),
                        currentPin.toByteArray(Charsets.UTF_8),
                    )
                    if (!pinValid) {
                        failedAttempts += 1
                        if (failedAttempts >= MAX_PIN_ATTEMPTS) {
                            failedAttempts = 0
                            currentPin = generatePairingPin()
                            val refreshed = currentPin
                            writeResponse(writer, ok = false, error = "Too many wrong PIN tries. A new PIN is now shown on TV.")
                            withContext(Dispatchers.Main) {
                                onPinRegenerated(refreshed)
                                onStatusMessage("Too many wrong PIN attempts — PIN refreshed.")
                            }
                        } else {
                            val left = MAX_PIN_ATTEMPTS - failedAttempts
                            writeResponse(writer, ok = false, error = "Incorrect PIN ($left tries left).")
                            withContext(Dispatchers.Main) {
                                onStatusMessage("Wrong PIN entered from phone ($left tries left).")
                            }
                        }
                        return
                    }

                    if (token.isBlank()) {
                        writeResponse(writer, ok = false, error = "Phone sent an empty Drive token.")
                        return
                    }

                    writeResponse(writer, ok = true, error = null)
                    stopped = true
                    withContext(Dispatchers.Main) {
                        stop()
                        onTokenReceived(token)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pairing client connection error: ${e.message}")
            }
        }

        private fun readBoundedLine(reader: BufferedReader, maxChars: Int): String? {
            val sb = StringBuilder()
            while (sb.length < maxChars) {
                val ch = reader.read()
                if (ch == -1 || ch == '\n'.code) break
                if (ch != '\r'.code) sb.append(ch.toChar())
            }
            return sb.toString()
        }

        private fun writeResponse(writer: BufferedWriter, ok: Boolean, error: String?) {
            val obj = JSONObject().put("ok", ok)
            if (!error.isNullOrBlank()) obj.put("error", error)
            writer.write(obj.toString())
            writer.write("\n")
            writer.flush()
        }

        private fun registerNsdService(port: Int) {
            try {
                val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
                nsdManager = manager
                val cleanModel = Build.MODEL.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "TV" }.take(14)
                val info = NsdServiceInfo().apply {
                    serviceName = "SignageTV-$cleanModel"
                    serviceType = NSD_SERVICE_TYPE
                    setPort(port)
                }
                val listener = object : NsdManager.RegistrationListener {
                    override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                        Log.d(TAG, "NSD registered: ${serviceInfo.serviceName} on $port")
                    }
                    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        Log.w(TAG, "NSD registration failed: $errorCode")
                    }
                    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
                    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                }
                regListener = listener
                manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            } catch (e: Exception) {
                Log.w(TAG, "NSD advertise skipped: ${e.message}")
            }
        }

        fun stop() {
            stopped = true
            acceptJob?.cancel()
            acceptJob = null
            try {
                serverSocket?.close()
            } catch (_: Exception) {
            }
            serverSocket = null
            regListener?.let { listener ->
                try {
                    nsdManager?.unregisterService(listener)
                } catch (_: Exception) {
                }
            }
            regListener = null
            nsdManager = null
        }
    }

    @Suppress("DEPRECATION")
    fun discoverTvDevices(context: Context): Flow<List<DiscoveredTvDevice>> = callbackFlow {
        val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (manager == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val discovered = LinkedHashMap<String, DiscoveredTvDevice>()
        val pendingResolve = Channel<NsdServiceInfo>(Channel.UNLIMITED)

        val resolverJob = launch(Dispatchers.IO) {
            for (rawService in pendingResolve) {
                val resolved = withTimeoutOrNull(4000L) {
                    suspendCancellableCoroutine<NsdServiceInfo?> { cont ->
                        val resolveListener = object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                                if (cont.isActive) cont.resume(null)
                            }
                            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                if (cont.isActive) cont.resume(serviceInfo)
                            }
                        }
                        try {
                            manager.resolveService(rawService, resolveListener)
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                val host = resolved?.host?.hostAddress
                val port = resolved?.port ?: 0
                if (!host.isNullOrBlank() && port in 1..65535) {
                    val name = resolved.serviceName
                    val label = name.removePrefix("SignageTV-").replace("-", " ").ifBlank { "Android TV" }
                    synchronized(discovered) {
                        discovered[name] = DiscoveredTvDevice(
                            serviceName = name,
                            displayName = label,
                            host = host,
                            port = port,
                        )
                        trySend(discovered.values.toList())
                    }
                }
            }
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceName.startsWith("SignageTV", ignoreCase = true)) {
                    pendingResolve.trySend(serviceInfo)
                }
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                synchronized(discovered) {
                    if (discovered.remove(serviceInfo.serviceName) != null) {
                        trySend(discovered.values.toList())
                    }
                }
            }
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "NSD start discovery failed: $errorCode")
                trySend(emptyList())
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }

        try {
            manager.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start NSD discovery: ${e.message}")
            trySend(emptyList())
        }

        awaitClose {
            resolverJob.cancel()
            pendingResolve.close()
            try {
                manager.stopServiceDiscovery(discoveryListener)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun sendTokenToTv(
        host: String,
        port: Int,
        pin: String,
        accessToken: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        val cleanPin = pin.trim().filter { it.isDigit() }
        if (cleanHost.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter or select the TV IP address."))
        }
        if (port !in 1..65535) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid port number."))
        }
        if (cleanPin.length != 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter the 6-digit PIN shown on your TV."))
        }
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Google Drive authorization token is missing."))
        }

        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(cleanHost, port), 6000)
                socket.soTimeout = 6000
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))

                val payload = JSONObject()
                    .put("pin", cleanPin)
                    .put("accessToken", accessToken)
                    .toString()
                writer.write(payload)
                writer.write("\n")
                writer.flush()

                val replyLine = reader.readLine()
                    ?: return@withContext Result.failure(IllegalStateException("TV closed the connection without replying."))
                val reply = JSONObject(replyLine)
                if (reply.optBoolean("ok", false)) {
                    Result.success(Unit)
                } else {
                    val err = reply.optString("error").ifBlank { "TV rejected the pairing request." }
                    Result.failure(IllegalStateException(err))
                }
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not reach TV at $cleanHost:$port (${e.localizedMessage ?: "connection failed"}). Make sure both devices are on the same Wi-Fi."
                )
            )
        }
    }
}
