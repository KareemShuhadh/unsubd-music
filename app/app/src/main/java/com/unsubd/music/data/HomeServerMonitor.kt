package com.unsubd.music.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Watches the home-server connection while the app is alive.
 *
 * - polls /ping every [POLL_MS] when a server is configured and enabled
 * - `reachable` is null when no server is active, true/false otherwise
 * - transitions fire [StatusNotifier]: down → "unreachable", up again →
 *   "reconnected" (a fresh app start that finds the server up stays silent)
 */
object HomeServerMonitor {

    private const val POLL_MS = 20_000L
    private const val TAG = "HomeServerMonitor"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var lastKnown: Boolean? = null

    private val _reachable = MutableStateFlow<Boolean?>(null)
    val reachable: StateFlow<Boolean?> = _reachable.asStateFlow()

    /** Call on app start and whenever the server settings change. */
    fun sync(context: Context) {
        val app = context.applicationContext
        job?.cancel()
        lastKnown = null
        if (!HomeServerStore.get(app).isActive) {
            _reachable.value = null
            StatusNotifier.dismissServerStatus(app)
            return
        }
        job = scope.launch {
            while (isActive) {
                try {
                    check(app)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    // a bad check must never kill the poll loop
                    Log.e(TAG, "poll check crashed: ${t.javaClass.simpleName}: ${t.message}")
                }
                delay(POLL_MS)
            }
        }
    }

    /** One immediate check (used by the poll loop and "Test connection"). */
    suspend fun checkNow(context: Context): Boolean {
        val ok = check(context.applicationContext)
        return ok
    }

    /** Playback hit a network error on a remote song — re-check right away. */
    fun onPlaybackNetworkError(context: Context) {
        scope.launch { check(context.applicationContext) }
    }

    private suspend fun check(context: Context): Boolean {
        val client = HomeServerClient.from(context) ?: run {
            _reachable.value = null
            lastKnown = null
            return false
        }
        val label = client.ping()
        val ok = label != null
        if (ok && label != null) HomeServerStore.get(context).label = label
        _reachable.value = ok
        if (ok) {
            if (lastKnown == false) {
                StatusNotifier.notifyServerBack(context, label ?: "Home server")
            }
        } else if (lastKnown != false) {
            StatusNotifier.notifyServerLost(context, HomeServerStore.get(context).label)
        }
        lastKnown = ok
        return ok
    }
}
