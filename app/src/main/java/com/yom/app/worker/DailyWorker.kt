package com.yom.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import com.yom.app.data.YomDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val dao = YomDatabase.get(applicationContext).dao()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        dao.pruneWater(today)
        val tasks = dao.tasks().first()
        val remaining = tasks.count { !it.done }
        val channel = "daily_reminder"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(channel, "Daily Reminder", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            val preferences = applicationContext.getSharedPreferences("yom_preferences", 0)
            val temperature = if (preferences.contains("last_temperature")) "${preferences.getInt("last_temperature", 0)}°C" else "unavailable"
            val notification = NotificationCompat.Builder(applicationContext, channel)
                .setSmallIcon(com.yom.app.R.drawable.ic_yom).setContentTitle("Yom")
                .setContentText("You have $remaining tasks today. Current temp: $temperature.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT).setAutoCancel(true).build()
            NotificationManagerCompat.from(applicationContext).notify(701, notification)
        }
        Result.success()
    } catch (_: Exception) { Result.retry() }
}
