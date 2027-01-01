package dev.alaev.rezkatv.rezka

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

class LiveFeed(private val api: LiveApi) {

    private val renewing = Mutex()
    private var refreshes = 0
    private var receivedAtMs = 0L

    @Volatile
    private var broadcast: LiveBroadcast? = null

    val url get() = broadcast?.session?.url

    val programs get() = broadcast?.programs.orEmpty()

    suspend fun open() = receive { api.open() }

    suspend fun keepAlive() {
        var failed = false
        while (true) {
            delay(LiveRenewal.delayMs(broadcast?.session ?: return, failed))
            failed = !renew()
        }
    }

    suspend fun renew(): Boolean = renewing.withLock {
        try {
            receive { renewed(broadcast) }
            true
        } catch (e: IOException) {
            Log.w(TAG, "live renewal failed", e)
            false
        }
    }

    suspend fun reloadPrograms(): List<LiveProgram> = try {
        withContext(RezkaClient.io) { api.programs() }
    } catch (e: IOException) {
        Log.w(TAG, "live schedule failed", e)
        emptyList()
    }

    fun sign(url: String): String = broadcast?.let { LiveRenewal.sign(url, it.session) } ?: url

    fun close() {
        val opened = broadcast ?: return
        broadcast = null
        CoroutineScope(RezkaClient.io).launch {
            try {
                api.close(opened)
            } catch (e: IOException) {
                Log.w(TAG, "live stop failed", e)
            }
        }
    }

    private suspend fun receive(load: () -> LiveBroadcast) = withContext(RezkaClient.io) {
        broadcast = load()
        receivedAtMs = SystemClock.elapsedRealtime()
        if (!isActive) close()
    }

    private fun renewed(old: LiveBroadcast?): LiveBroadcast {
        val age = SystemClock.elapsedRealtime() - receivedAtMs
        if (old == null || LiveRenewal.isExpired(old.session, age)) return api.open()
        return try {
            api.refresh(old, ++refreshes)
        } catch (e: HttpStatusException) {
            if (LiveRenewal.isGone(e.status)) api.open() else throw e
        }
    }

    private companion object {
        const val TAG = "RezkaTv"
    }
}
