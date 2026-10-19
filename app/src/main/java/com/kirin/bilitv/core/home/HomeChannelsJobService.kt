package com.kirin.bilitv.core.home

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.os.Build
import android.util.Log
import com.kirin.bilitv.BiliTvApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class HomeChannelsJobService : JobService() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var refreshJob: Job? = null

  override fun onStartJob(params: JobParameters): Boolean {
    refreshJob = scope.launch {
      try {
        (application as BiliTvApplication).appContainer.homeChannels.refresh()
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        Log.w("HomeChannels", "Channel refresh failed; retaining published programs")
      }
      jobFinished(params, false)
    }
    return true
  }

  override fun onStopJob(params: JobParameters): Boolean {
    refreshJob?.cancel()
    return false
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }

  companion object {
    fun schedule(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
      val channels = (context.applicationContext as BiliTvApplication).appContainer.homeChannels
      if (!channels.isSupported) return
      val scheduler = context.getSystemService(JobScheduler::class.java)
      if (scheduler.getPendingJob(RefreshJobId) != null) return
      scheduler.schedule(
        JobInfo.Builder(RefreshJobId, ComponentName(context, HomeChannelsJobService::class.java))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
          .setPeriodic(RefreshIntervalMs)
          .setPersisted(true)
          .build(),
      )
    }

    private const val RefreshJobId = 1001
    private const val RefreshIntervalMs = 6L * 60L * 60L * 1_000L
  }
}

class HomeProgramDismissedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
      intent.action != TvContract.ACTION_PREVIEW_PROGRAM_BROWSABLE_DISABLED
    ) return
    val id = intent.getLongExtra(TvContract.EXTRA_PREVIEW_PROGRAM_ID, -1L)
    if (id <= 0L) return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        (context.applicationContext as BiliTvApplication).appContainer.homeChannels.dismissProgram(id)
      } catch (_: Exception) {
        Log.w("HomeChannels", "Unable to remove dismissed program")
      } finally {
        pendingResult.finish()
      }
    }
  }
}
