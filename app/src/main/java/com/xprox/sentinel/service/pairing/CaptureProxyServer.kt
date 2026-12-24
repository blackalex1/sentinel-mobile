package com.xprox.sentinel.service.pairing

import android.content.Context
import android.util.Log
import com.xprox.sentinel.service.threats.Socks5RelayTunnel
import java.io.DataInputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class CaptureProxyServer(
    private val context: Context,
    private val listenPort: Int,
    private val targetSocksPort: Int,
    private val targetSocksUsername: String,
    private val targetSocksToken: String
) {
    companion object {
        private const val TAG = "CaptureProxyServer"

        internal fun verifyClientPassword(passBytes: ByteArray, expectedToken: String): Boolean {
            if (expectedToken.isEmpty() || passBytes.isEmpty()) return false
            return MessageDigest.isEqual(passBytes, expectedToken.toByteArray(Charsets.UTF_8))
        }

        internal fun resolveSyntheticDomainIp(domainName: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(domainName.trim().lowercase(Locale.US).toByteArray(Charsets.UTF_8))
            val b1 = 18 + ((digest[0].toInt() and 0xFF) and 0x01)
            val b2 = digest[1].toInt() and 0xFF
            val b3 = ((digest[2].toInt() and 0xFF) % 253) + 1
            return "198.$b1.$b2.$b3"
        }

        internal fun buildDomainAddressBytes(domainBytes: ByteArray): ByteArray {
            require(domainBytes.size in 1..255) { "Invalid domain length: ${domainBytes.size}" }
            return byteArrayOf(domainBytes.size.toByte()) + domainBytes
        }

        internal fun buildSocks5ConnectRequest(atyp: Int, addressBytes: ByteArray, portBytes: ByteArray): ByteArray {
            return byteArrayOf(0x05.toByte(), 0x01.toByte(), 0x00.toByte(), atyp.toByte()) + addressBytes + portBytes
        }
    }

    private var serverSocket: ServerSocket? = null
    @Volatile
    private var isRunning = false
    private val executor = Executors.newCachedThreadPool()

    fun start() {
        isRunning = true
        try {
            // nosemgrep: kotlin.lang.security.unencrypted-socket.unencrypted-socket
            // nosemgrep: unencrypted-socket
            serverSocket = ServerSocket(listenPort, 50, InetAddress.getByName("127.0.0.1"))
            Log.i(TAG, "CaptureProxyServer started on 127.0.0.1:$listenPort")
            thread(name = "capture-proxy-accept") {
                while (isRunning) {
                    try {
                        val socket = serverSocket?.accept() ?: break
                        executor.execute { handleClient(socket) }
                    } catch (e: Exception) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start CaptureProxyServer", e)
        }
    }

    internal fun handleClient(clientSocket: Socket) {
        try {
            val clientIn = DataInputStream(clientSocket.getInputStream())
            val clientOut = clientSocket.getOutputStream()

            // 1. SOCKS5 Method Selection Handshake
            val version = clientIn.read()
            if (version != 5) {
                clientSocket.close()
                return
            }
            val numMethods = clientIn.read()
            if (numMethods <= 0) {
                clientSocket.close()
                return
            }
            val methods = ByteArray(numMethods)
            clientIn.readFully(methods)

            // Require Username/Password authentication (0x02): username carries packageName, password carries session token.
            if (!methods.contains(0x02.toByte())) {
                clientOut.write(byteArrayOf(0x05.toByte(), 0xFF.toByte()))
                clientSocket.close()
                return
            }
            clientOut.write(byteArrayOf(0x05.toByte(), 0x02.toByte()))

            // 2. SOCKS5 Authentication
            val authVersion = clientIn.read()
            if (authVersion != 1) {
                clientSocket.close()
                return
            }
            val userLen = clientIn.read()
            if (userLen <= 0) {
                clientSocket.close()
                return
            }
            val userBytes = ByteArray(userLen)
            clientIn.readFully(userBytes)
            val packageName = String(userBytes, Charsets.UTF_8)

            val passLen = clientIn.read()
            if (passLen < 0) {
                clientSocket.close()
                return
            }
            val passBytes = if (passLen > 0) {
                ByteArray(passLen).also { clientIn.readFully(it) }
            } else {
                ByteArray(0)
            }

            if (!verifyClientPassword(passBytes, targetSocksToken)) {
                clientOut.write(byteArrayOf(0x01.toByte(), 0x01.toByte()))
                clientSocket.close()
                return
            }
            clientOut.write(byteArrayOf(0x01.toByte(), 0x00.toByte()))

            // 3. SOCKS5 Request
            val reqVer = clientIn.read()
            val cmd = clientIn.read()
            clientIn.read() // RSV
            val atyp = clientIn.read()

            if (reqVer != 5 || cmd != 1) { // CONNECT command only
                clientSocket.close()
                return
            }

            val addressBytes: ByteArray
            val destIp: String
            when (atyp) {
                0x01 -> { // IPv4
                    addressBytes = ByteArray(4)
                    clientIn.readFully(addressBytes)
                    destIp = addressBytes.joinToString(".") { (it.toInt() and 0xFF).toString() }
                }
                0x03 -> { // Domain name
                    val domainLen = clientIn.read()
                    if (domainLen <= 0 || domainLen > 255) {
                        clientSocket.close()
                        return
                    }
                    val domainBytes = ByteArray(domainLen)
                    clientIn.readFully(domainBytes)
                    val domainName = String(domainBytes, Charsets.UTF_8)
                    addressBytes = buildDomainAddressBytes(domainBytes)
                    // Synthesize deterministic RFC 2544 IP for PCAP header without leaking DNS outside the tunnel.
                    destIp = resolveSyntheticDomainIp(domainName)
                }
                0x04 -> { // IPv6
                    addressBytes = ByteArray(16)
                    clientIn.readFully(addressBytes)
                    destIp = "2001:db8::1"
                }
                else -> {
                    clientSocket.close()
                    return
                }
            }

            val portBytes = ByteArray(2)
            clientIn.readFully(portBytes)
            val destPort = ((portBytes[0].toInt() and 0xFF) shl 8) or (portBytes[1].toInt() and 0xFF)

            // 4. Establish Forward connection to Xray's main SOCKS5 port
            val xraySocket = try {
                // nosemgrep: kotlin.lang.security.unencrypted-socket.unencrypted-socket
                // nosemgrep: unencrypted-socket
                Socket("127.0.0.1", targetSocksPort)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect to target SOCKS port: $targetSocksPort", e)
                clientSocket.close()
                return
            }

            val xrayIn = DataInputStream(xraySocket.getInputStream())
            val xrayOut = xraySocket.getOutputStream()

            // Perform handshake with Xray SOCKS inbound
            xrayOut.write(byteArrayOf(0x05.toByte(), 0x01.toByte(), 0x02.toByte()))
            val xrayVer = xrayIn.read()
            val xrayMethod = xrayIn.read()
            if (xrayVer != 5 || xrayMethod != 2) {
                xraySocket.close()
                clientSocket.close()
                return
            }

            // Authenticate with Xray SOCKS inbound
            val uBytes = targetSocksUsername.toByteArray(Charsets.UTF_8)
            val pBytes = targetSocksToken.toByteArray(Charsets.UTF_8)
            xrayOut.write(byteArrayOf(0x01.toByte(), uBytes.size.toByte()) + uBytes + byteArrayOf(pBytes.size.toByte()) + pBytes)
            val authStatusVer = xrayIn.read()
            val authStatus = xrayIn.read()
            if (authStatusVer != 1 || authStatus != 0) {
                xraySocket.close()
                clientSocket.close()
                return
            }

            // Send CONNECT request to Xray SOCKS inbound
            xrayOut.write(buildSocks5ConnectRequest(atyp, addressBytes, portBytes))
            val xrayRepVer = xrayIn.read()
            val xrayRep = xrayIn.read()
            xrayIn.read() // RSV
            val xrayRepAtyp = xrayIn.read()
            when (xrayRepAtyp) {
                0x01 -> xrayIn.readFully(ByteArray(4))
                0x03 -> {
                    val len = xrayIn.read()
                    if (len > 0) {
                        xrayIn.readFully(ByteArray(len))
                    }
                }
                0x04 -> xrayIn.readFully(ByteArray(16))
            }
            xrayIn.readFully(ByteArray(2)) // port

            if (xrayRepVer != 5 || xrayRep != 0) {
                xraySocket.close()
                clientOut.write(byteArrayOf(0x05.toByte(), 0x04.toByte(), 0x00.toByte(), 0x01.toByte(), 0, 0, 0, 0, 0, 0))
                clientSocket.close()
                return
            }

            // Send success response to client
            clientOut.write(byteArrayOf(0x05.toByte(), 0x00.toByte(), 0x00.toByte(), 0x01.toByte(), 0, 0, 0, 0, 0, 0))

            // 5. Bidirectional TCP relay with synthetic PCAP logging
            Socks5RelayTunnel.relayAndCapture(
                context = context,
                executor = executor,
                isRunning = { isRunning },
                clientSocket = clientSocket,
                clientIn = clientIn,
                clientOut = clientOut,
                xraySocket = xraySocket,
                xrayIn = xrayIn,
                xrayOut = xrayOut,
                packageName = packageName,
                destIp = destIp,
                destPort = destPort
            )
        } catch (e: Exception) {
            try {
                clientSocket.close()
            } catch (_: Exception) {
            }
        }
    }

    fun stop() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        executor.shutdown()
        // Wait for active forwarding threads to finish so the port is freed
        // before a potential immediate restart of CaptureProxyServer
        try {
            executor.awaitTermination(2, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }
}
