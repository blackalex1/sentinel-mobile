package com.xprox.sentinel.service.threats

import android.content.Context
import com.xprox.sentinel.service.threats.PacketForensics
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.atomic.AtomicLong

/**
 * Bidirectional TCP stream relay paired with synthetic PCAP handshake and payload logging.
 */
internal object Socks5RelayTunnel {
    fun relayAndCapture(
        context: Context,
        executor: ExecutorService,
        isRunning: () -> Boolean,
        clientSocket: Socket,
        clientIn: InputStream,
        clientOut: OutputStream,
        xraySocket: Socket,
        xrayIn: InputStream,
        xrayOut: OutputStream,
        packageName: String,
        destIp: String,
        destPort: Int
    ) {
        val clientPort = clientSocket.port
        val clientSeq = AtomicLong(1000L + (Math.random() * 10000).toLong())
        val targetSeq = AtomicLong(5000L + (Math.random() * 10000).toLong())
        val clientIp = "10.0.0.2"

        writeSyntheticFlag(context, packageName, clientIp, clientPort, destIp, destPort, clientSeq.get(), 0, 0x02)
        clientSeq.incrementAndGet()
        writeSyntheticFlag(context, packageName, destIp, destPort, clientIp, clientPort, targetSeq.get(), clientSeq.get(), 0x12)
        targetSeq.incrementAndGet()
        writeSyntheticFlag(context, packageName, clientIp, clientPort, destIp, destPort, clientSeq.get(), targetSeq.get(), 0x10)

        val future = executor.submit {
            forwardData(
                context, isRunning, xrayIn, clientOut, packageName,
                destIp, destPort, clientIp, clientPort, targetSeq, clientSeq
            )
        }
        forwardData(
            context, isRunning, clientIn, xrayOut, packageName,
            clientIp, clientPort, destIp, destPort, clientSeq, targetSeq
        )

        try {
            future.get()
        } catch (_: Exception) {}

        writeSyntheticFlag(context, packageName, clientIp, clientPort, destIp, destPort, clientSeq.get(), targetSeq.get(), 0x11)
        clientSeq.incrementAndGet()
        writeSyntheticFlag(context, packageName, destIp, destPort, clientIp, clientPort, targetSeq.get(), clientSeq.get(), 0x11)
        targetSeq.incrementAndGet()
        writeSyntheticFlag(context, packageName, clientIp, clientPort, destIp, destPort, clientSeq.get(), targetSeq.get(), 0x10)

        xraySocket.close()
        clientSocket.close()
    }

    private fun writeSyntheticFlag(
        context: Context,
        packageName: String,
        srcIp: String,
        srcPort: Int,
        dstIp: String,
        dstPort: Int,
        seq: Long,
        ack: Long,
        flags: Int
    ) {
        PacketForensics.writeTcpPayloadToPcap(
            context = context,
            packageName = packageName,
            srcIp = srcIp,
            srcPort = srcPort,
            dstIp = dstIp,
            dstPort = dstPort,
            seq = seq,
            ack = ack,
            flags = flags.toByte(),
            payload = ByteArray(0),
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun forwardData(
        context: Context,
        isRunning: () -> Boolean,
        input: InputStream,
        output: OutputStream,
        packageName: String,
        srcIp: String,
        srcPort: Int,
        dstIp: String,
        dstPort: Int,
        mySeq: AtomicLong,
        peerSeq: AtomicLong
    ) {
        try {
            val buffer = ByteArray(16384)
            while (isRunning()) {
                val bytesRead = input.read(buffer)
                if (bytesRead == -1) break
                if (bytesRead > 0) {
                    output.write(buffer, 0, bytesRead)
                    output.flush()
                    PacketForensics.writeTcpPayloadToPcap(
                        context = context,
                        packageName = packageName,
                        srcIp = srcIp,
                        srcPort = srcPort,
                        dstIp = dstIp,
                        dstPort = dstPort,
                        seq = mySeq.get(),
                        ack = peerSeq.get(),
                        flags = 0x18.toByte(),
                        payload = buffer,
                        payloadOffset = 0,
                        payloadLength = bytesRead,
                        timestampMs = System.currentTimeMillis()
                    )
                    mySeq.addAndGet(bytesRead.toLong())
                }
            }
        } catch (_: Exception) {}
    }
}
