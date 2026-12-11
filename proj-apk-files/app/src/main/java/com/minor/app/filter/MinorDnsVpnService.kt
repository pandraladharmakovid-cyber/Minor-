package com.minor.app.filter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.OsConstants
import android.util.Log
import androidx.core.app.NotificationCompat
import com.minor.app.MainActivity
import com.minor.app.di.AppContainer
import com.minor.app.domain.model.ContentCategory
import com.minor.app.domain.model.EventType
import com.minor.app.domain.model.RiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Split-tunnel DNS safety filter backed by 950k+ crawled adult domains, on-device crawl-trained ML
 * domain detection, and Cloudflare Family (1.1.1.3) upstream resolver.
 */
class MinorDnsVpnService : VpnService() {
    private val alive = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null
    private var reader: FileInputStream? = null
    private var writer: FileOutputStream? = null
    private var workers: ThreadPoolExecutor? = null
    private val writeLock = Any()
    private val lastBlockLogAt = AtomicLong(0L)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            FilterState.set(FilterSnapshot(phase = "Stopped", note = "Tap Start filter in MINOR to activate"))
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (alive.get()) return START_NOT_STICKY
        try {
            AppContainer.init(applicationContext)
            startForeground(NOTIFICATION_ID, createNotification())
            // Warm crawled blocklist + ML domain model asynchronously so VPN starts with zero UI delay.
            RuleStore.warmup(this)
            val pfd = Builder().setSession("MINOR Web Protection")
                .addAddress("10.73.0.1", 32)
                .addDnsServer(DNS_IP)
                .addRoute(DNS_IP, 32)
                .allowFamily(OsConstants.AF_INET6)
                .setBlocking(true)
                .setMtu(1500)
                .establish() ?: throw IllegalStateException("VPN permission missing or VPN could not start")
            tun = pfd
            reader = FileInputStream(pfd.fileDescriptor)
            writer = FileOutputStream(pfd.fileDescriptor)
            workers = ThreadPoolExecutor(6, 6, 0L, TimeUnit.MILLISECONDS,
                ArrayBlockingQueue(128), ThreadPoolExecutor.AbortPolicy())
            alive.set(true)
            FilterState.set(FilterSnapshot(phase = "Active", note = "950,000+ crawled adult domains + ML filter active"))
            Thread({ readLoop() }, "minor-dns-reader").apply { isDaemon = true; start() }
        } catch (e: Exception) {
            Log.e(TAG, "VPN start failed", e)
            FilterState.set(FilterSnapshot(phase = "Error", note = "Could not start DNS protection. Check VPN permission."))
            shutdown()
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun readLoop() {
        val buffer = ByteArray(32767)
        try {
            while (alive.get()) {
                val count = reader?.read(buffer) ?: break
                if (count <= 0) continue
                val packet = DnsPacket.parse(buffer, count) ?: continue
                FilterState.update { it.copy(received = it.received + 1) }
                val pool = workers ?: break
                try { pool.execute { handle(packet) } }
                catch (_: java.util.concurrent.RejectedExecutionException) {
                    FilterState.update { it.copy(failures = it.failures + 1) }
                    send(packet, packet.errorResponse(2))
                }
            }
            if (alive.get()) fail("DNS tunnel reader stopped")
        } catch (e: Exception) {
            if (alive.get()) { Log.e(TAG, "VPN reader failed", e); fail("DNS tunnel stopped") }
        }
    }

    private fun handle(packet: DnsPacket) {
        if (!alive.get()) return
        try {
            if (RuleStore.isBlocked(this, packet.questionName)) {
                FilterState.update { it.copy(blocked = it.blocked + 1) }
                send(packet, packet.errorResponse(3))
                val now = SystemClock.elapsedRealtime()
                val prev = lastBlockLogAt.get()
                if (now - prev >= 5000L && lastBlockLogAt.compareAndSet(prev, now)) {
                    scope.launch {
                        runCatching {
                            AppContainer.get().protectionRepo.record(
                                "dns.filter", EventType.WORD_BLOCKED, ContentCategory.SEXUAL,
                                "Blocked adult domain request", RiskLevel.BLOCK
                            )
                        }
                    }
                }
                return
            }
            val reply = forwardDns(packet.dns, UPSTREAM_PRIMARY) ?: forwardDns(packet.dns, UPSTREAM_FALLBACK)
                ?: throw IllegalStateException("Upstream DNS unreachable")
            if (!packet.matchesResponse(reply)) throw IllegalStateException("Invalid upstream response")
            FilterState.update { it.copy(forwarded = it.forwarded + 1) }
            send(packet, reply)
        } catch (_: Exception) {
            if (alive.get()) {
                FilterState.update { it.copy(failures = it.failures + 1) }
                send(packet, packet.errorResponse(2))
            }
        }
    }

    private fun forwardDns(query: ByteArray, upstreamIp: String): ByteArray? = try {
        DatagramSocket().use { socket ->
            if (!protect(socket)) return null
            socket.soTimeout = 2200
            socket.connect(InetAddress.getByName(upstreamIp), 53)
            socket.send(DatagramPacket(query, query.size))
            val incoming = ByteArray(1473)
            val datagram = DatagramPacket(incoming, incoming.size)
            socket.receive(datagram)
            incoming.copyOf(datagram.length)
        }
    } catch (_: Exception) { null }

    private fun send(packet: DnsPacket, data: ByteArray) {
        if (!alive.get()) return
        try { synchronized(writeLock) { if (alive.get()) writer?.write(packet.wrapResponse(data)) } }
        catch (_: Exception) {
            if (alive.get()) fail("Could not write DNS response")
        }
    }

    private fun fail(note: String) {
        if (!alive.compareAndSet(true, false)) return
        FilterState.update { it.copy(phase = "Error", note = note) }
        shutdown()
        stopSelf()
    }

    private fun shutdown() {
        alive.set(false)
        workers?.shutdownNow(); workers = null
        runCatching { reader?.close() }; reader = null
        runCatching { writer?.close() }; writer = null
        runCatching { tun?.close() }; tun = null
    }

    override fun onRevoke() {
        FilterState.update { it.copy(phase = "Stopped", note = "VPN permission changed in Android Settings") }
        shutdown(); stopSelf(); super.onRevoke()
    }

    override fun onDestroy() {
        val wasRunning = alive.get()
        shutdown()
        scope.cancel()
        if (wasRunning) FilterState.update { it.copy(phase = "Stopped", note = "Web filter stopped") }
        super.onDestroy()
    }

    private fun createNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "MINOR Web Protection", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 11, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("MINOR Web Protection Active")
            .setContentText("Adult domains & unsafe sites are being blocked")
            .setContentIntent(open).setOngoing(true).build()
    }

    companion object {
        const val ACTION_START = "com.minor.app.filter.START"
        private const val DNS_IP = "10.73.0.2"
        // Cloudflare for Families: blocks malware & adult content upstream as an extra defense layer
        private const val UPSTREAM_PRIMARY = "1.1.1.3"
        private const val UPSTREAM_FALLBACK = "1.0.0.3"
        private const val CHANNEL = "minor_dns_filter"
        private const val NOTIFICATION_ID = 7402
        private const val TAG = "MinorDnsVpn"
    }
}
