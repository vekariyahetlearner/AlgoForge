package com.algoforge.dsa

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.*

private const val JOB_ID = 62001

internal fun scheduleSync(context: Context): Boolean = runCatching {
    val scheduler = context.getSystemService(JobScheduler::class.java)
    scheduler.getPendingJob(JOB_ID) != null || scheduler.schedule(
        JobInfo.Builder(JOB_ID, ComponentName(context,LeetCodeSyncJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(SYNC_HOUR, 5 * 60_000L)
            .setPersisted(true)
            .build()
    ) == JobScheduler.RESULT_SUCCESS
}.getOrDefault(false)

internal fun cancelSync(context: Context) {
    context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
}

class LeetCodeSyncJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val account = (application as AlgoForgeApplication).leetCode
        running = scope.launch {
            account.syncIfDue()
            jobFinished(params,false)
            if (account.needsLogin || account.profile == null) cancelSync(application)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
