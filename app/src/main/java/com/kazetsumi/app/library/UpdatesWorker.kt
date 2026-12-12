package com.kazetsumi.app.library

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.KazetsumiApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Checks bookmarked native-source manga for newly published chapters. */
object LibraryUpdates {
    private const val TAG = "LibraryUpdates"
    private const val WORK_NAME = "library-updates"
    private const val CHECK_INTERVAL_HOURS = 12L

    /** Refreshes every bookmarked manga that belongs to an installed native source; returns total new chapters found. */
    suspend fun refreshAll(container: AppContainer): Int =
        withContext(Dispatchers.IO) {
            val language = container.settings.language.value
            val targets =
                container.library.manga.value
                    .filter { it.bookmarked && it.sourceId.isNotEmpty() }
            var totalNew = 0
            for (manga in targets) {
                val source = container.source(manga.site) ?: continue
                try {
                    val feed = source.chapters(manga.sourceId, language)
                    val urls = (feed.hosted + feed.external).map { it.url }.toSet()
                    if (urls.isNotEmpty()) {
                        totalNew += container.library.recordChapterScan(manga.key, urls)
                    }
                } catch (e: IOException) {
                    Log.w(TAG, "Update check failed for ${manga.title}", e)
                }
            }
            totalNew
        }

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        wifiOnly: Boolean,
    ) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints =
            Constraints
                .Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
        val request =
            PeriodicWorkRequestBuilder<UpdatesWorker>(CHECK_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

class UpdatesWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as KazetsumiApplication).container
        LibraryUpdates.refreshAll(container)
        return Result.success()
    }
}
