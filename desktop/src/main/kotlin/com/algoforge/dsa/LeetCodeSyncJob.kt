package com.algoforge.dsa

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

private val syncExecutor = Executors.newSingleThreadScheduledExecutor { r ->
    Thread(r, "algoforge-leetcode-sync").apply { isDaemon = true }
}
private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private var syncFuture: ScheduledFuture<*>? = null

internal fun scheduleSync(context: Context): Boolean = runCatching {
    syncFuture?.cancel(false)
    val app = context.applicationContext as? AlgoForgeApplication ?: return false
    syncFuture = syncExecutor.scheduleAtFixedRate({
        syncScope.launch {
            app.leetCode.syncIfDue()
            if (app.leetCode.needsLogin || app.leetCode.profile == null) cancelSync(app)
        }
    }, SYNC_HOUR, SYNC_HOUR, TimeUnit.MILLISECONDS)
    true
}.getOrDefault(false)

internal fun cancelSync(@Suppress("UNUSED_PARAMETER") context: Context) {
    syncFuture?.cancel(false)
    syncFuture = null
}
