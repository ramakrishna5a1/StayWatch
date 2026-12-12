package com.staywatch.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class PriceCheckWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        Log.w("PriceCheckWorker", "Price checks are paused: no verified price source is connected.")
        return Result.failure()
    }
}
