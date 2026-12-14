package com.yom.app

import android.app.Application
import androidx.work.*
import com.yom.app.worker.DailyWorker
import java.util.Calendar
import java.util.concurrent.TimeUnit

class YomApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DailySchedule.schedule(this, getSharedPreferences("yom_preferences", 0).getInt("reminder_hour", 7), getSharedPreferences("yom_preferences", 0).getInt("reminder_minute", 0))
    }
}

object DailySchedule {
    fun schedule(context: android.content.Context, hour: Int, minute: Int) {
        val now = Calendar.getInstance()
        val next = now.clone() as Calendar
        next.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23)); next.set(Calendar.MINUTE, minute.coerceIn(0, 59)); next.set(Calendar.SECOND, 0); next.set(Calendar.MILLISECOND, 0)
        if (next.timeInMillis <= now.timeInMillis) next.add(Calendar.DAY_OF_YEAR, 1)
        val request = PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS).setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("yom_daily", ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
