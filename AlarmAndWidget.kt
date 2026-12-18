package com.retro.notebook2000s

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object AlarmHelper {
    const val CHANNEL_ID = "retro_notebook_alarm_channel"

    fun scheduleHabitAlarm(context: Context, habit: HabitItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("habit_id", habit.id)
            putExtra("habit_title", habit.title)
            putExtra("habit_time", habit.time)
            putExtra("habit_kaomoji", habit.kaomoji)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, habit.id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val parts = habit.time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val date = try { LocalDate.parse(habit.dateKey) } catch (e: Exception) { LocalDate.now() }
        var triggerTime = ZonedDateTime.of(date, LocalTime.of(hour, minute), ZoneId.systemDefault())
        if (triggerTime.isBefore(ZonedDateTime.now())) {
            triggerTime = triggerTime.plusDays(1)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime.toInstant().toEpochMilli(), pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime.toInstant().toEpochMilli(), pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTime.toInstant().toEpochMilli(), pendingIntent)
        }
    }

    fun cancelHabitAlarm(context: Context, habitId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, habitId.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun updateLockScreenNotification(context: Context, habits: List<HabitItem>) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "retro_notebook_persistent"
        val channel = NotificationChannel(channelId, "Вырезка на экран блокировки", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(channel)
        val today = LocalDate.now().toString()
        val todayList = habits.filter { !it.isDone && (it.dateKey == today || it.repeat == RepeatType.DAILY) }
        val text = if (todayList.isEmpty()) "На сегодня все дела выполнены! (´• ω •`)"
        else todayList.take(3).joinToString(" • ") { "${it.time} ${it.title}" }
        val openIntent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("✿ Блокнот 2000-х: Ближайшие дела")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .build()
        nm.notify(777, notification)
    }
}
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("habit_title") ?: "Время привычки!"
        val time = intent.getStringExtra("habit_time") ?: ""
        val kaomoji = intent.getStringExtra("habit_kaomoji") ?: "(*'∀')"
        val id = intent.getLongExtra("habit_id", 1L)
        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("habit_title", title)
            putExtra("habit_time", time)
            putExtra("habit_kaomoji", kaomoji)
            putExtra("habit_id", id)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context, id.toInt(), fullScreenIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(AlarmHelper.CHANNEL_ID, "Будильник привычек", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
        val notification = NotificationCompat.Builder(context, AlarmHelper.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ $time — $title")
            .setContentText("Нажми, чтобы отметить привычку $kaomoji")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setAutoCancel(true)
            .build()
        nm.notify(id.toInt(), notification)
        context.startActivity(fullScreenIntent)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("notebook_prefs", Context.MODE_PRIVATE)
            val json = prefs.getString("habits_json", null) ?: return
            val list: List<HabitItem> = Gson().fromJson(json, object : TypeToken<List<HabitItem>>() {}.type) ?: emptyList()
            list.filter { !it.isDone }.forEach { AlarmHelper.scheduleHabitAlarm(context, it) }
            AlarmHelper.updateLockScreenNotification(context, list)
        }
    }
}

class AlarmActivity : ComponentActivity() {
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        val title = intent.getStringExtra("habit_title") ?: "Время привычки!"
        val time = intent.getStringExtra("habit_time") ?: "09:00"
        val kaomoji = intent.getStringExtra("habit_kaomoji") ?: "(*'∀')"
        startAlarmSoundAndVibrate()
        setContent {
            AlarmScreenUI(
                title = title,
                time = time,
                kaomoji = kaomoji,
                onDismiss = { stopAlarm(); finish() },
                onOpenApp = { stopAlarm(); startActivity(Intent(this, MainActivity::class.java)); finish() }
            )
        }
    }

    private fun startAlarmSoundAndVibrate() {
        val prefs = getSharedPreferences("notebook_prefs", Context.MODE_PRIVATE)
        val customUriStr = prefs.getString("alarm_uri", null)
        val soundUri = if (!customUriStr.isNullOrEmpty()) Uri.parse(customUriStr)
        else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(applicationContext, soundUri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) { e.printStackTrace() }
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 400), 0))
    }

    private fun stopAlarm() {
        mediaPlayer?.stop(); mediaPlayer?.release(); mediaPlayer = null; vibrator?.cancel()
    }

    override fun onDestroy() { stopAlarm(); super.onDestroy() }
}

@Composable
fun AlarmScreenUI(title: String, time: String, kaomoji: String, onDismiss: () -> Unit, onOpenApp: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF6EACC)).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth().background(Color(0xFFBAD797), RoundedCornerShape(20.dp)).border(3.dp, Color(0xFF670626), RoundedCornerShape(20.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("✿ Напоминание из блокнота ✿", color = Color(0xFF670626), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(time, color = Color(0xFF670626), fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Text(title, color = Color(0xFF2A3B16), fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(kaomoji, color = Color(0xFF670626), fontSize = 22.sp)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF670626)), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Сделано! Выключить будильник ✨", color = Color.White, fontSize = 16.sp)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenApp, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text("Перейти в приложение 📒", color = Color(0xFF670626))
            }
        }
    }
}

class NotebookWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences("notebook_prefs", Context.MODE_PRIVATE)
        val json = prefs.getString("habits_json", null)
        val habits: List<HabitItem> = if (json != null) Gson().fromJson(json, object : TypeToken<List<HabitItem>>() {}.type) ?: emptyList() else emptyList()
        val today = LocalDate.now().toString()
        val list = habits.filter { !it.isDone && (it.dateKey == today || it.repeat == RepeatType.DAILY) }
        val text = if (list.isEmpty()) "Все дела на сегодня выполнены! ✨"
        else list.take(4).joinToString("\n") { "• ${it.time} — ${it.title} ${it.kaomoji}" }
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_notebook)
            views.setTextViewText(R.id.widget_tasks, text)
            val intent = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, intent)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        fun refreshWidgets(context: Context) {
            val intent = Intent(context, NotebookWidgetProvider::class.java).apply { action = AppWidgetManager.ACTION_APPWIDGET_UPDATE }
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, NotebookWidgetProvider::class.java))
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            context.sendBroadcast(intent)
        }
    }
}
