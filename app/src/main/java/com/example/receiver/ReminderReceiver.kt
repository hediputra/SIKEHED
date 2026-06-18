package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return

        val sharedPref = context.getSharedPreferences("PresensiDesaPrefs", Context.MODE_PRIVATE)
        val isEnabled = sharedPref.getBoolean("daily_reminder_enabled", true)
        val userId = sharedPref.getInt("active_user_id", -1)
        val userName = sharedPref.getString("active_user_name", "Perangkat Desa")

        if (!isEnabled || userId == -1) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context)
                val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val existingRecord = db.attendanceDao().getRecordByUserIdAndDate(userId, todayStr)

                // Only send alert/notification if they haven't checked in yet!
                if (existingRecord?.clockInTime == null) {
                    val scheduledTimeLabel = sharedPref.getString("daily_reminder_time", "08:00") ?: "08:00"
                    
                    val title = "Halo, $userName! Waktunya Presensi Masuk"
                    val message = "Sudah memasuki pukul $scheduledTimeLabel WIB. Segera lakukan presensi wajah di dalam kawasan Kantor Desa agar tidak terlambat!"
                    
                    showNotification(context, title, message)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, title: String, message: String) {
        val channelId = "presensi_desa_reminders"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Pengingat Jadwal Kerja & Presensi"
            val descriptionText = "Notifikasi pengingat jadwal masuk dan keluar kerja perangkat desa."
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            123,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        notificationManager.notify(456, builder.build())
    }
}
