package com.example.goldsignals.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.goldsignals.data.GoldRepository
import com.example.goldsignals.data.SignalEngine
import com.example.goldsignals.data.SignalType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SignalSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val repository = GoldRepository()
    private val prefs = appContext.getSharedPreferences("gold_signal_prefs", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result {
        val apiUrl = prefs.getString("api_url", "").orEmpty()
        if (apiUrl.isBlank()) return Result.success()

        val candles = repository.fetchM15Candles(apiUrl).getOrElse { return Result.retry() }
        if (candles.size < 50) return Result.success()

        val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val signal = SignalEngine.generateSignal(candles, updatedAt = "M15 • $timeText")

        val lastType = prefs.getString("last_signal_type", SignalType.NEUTRAL.name)
        prefs.edit().putString("last_signal_type", signal.type.name).apply()

        if (signal.type != SignalType.NEUTRAL && signal.type.name != lastType) {
            showSignalNotification(signal.toFormattedMessage())
        }
        return Result.success()
    }

    private fun showSignalNotification(message: String) {
        val channelId = "gold_m15_signals"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "إشارات الذهب M15", NotificationManager.IMPORTANCE_HIGH)
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🎯 إشارة تداول جديدة - XAUUSD")
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(1001, notification)
    }
}
