package top.lighilit.event_dater.ui.screens

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.lighilit.event_dater.App
import top.lighilit.event_dater.MainActivity
import top.lighilit.event_dater.R
import top.lighilit.event_dater.data.DataRepository
import java.text.SimpleDateFormat
import java.util.*

object RecordingNotificationHolder {
    var onStopClicked: ((Int) -> Unit)? = null
}

private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
private val TIME_FORMAT = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

fun recordPoint(
    scope: CoroutineScope,
    repository: DataRepository,
    eventId: Long,
    context: Context? = null
) {
    val now = Calendar.getInstance()
    scope.launch {
        repository.insertPointRecord(eventId, DATE_FORMAT.format(now.time), TIME_FORMAT.format(now.time))
    }
    context?.let { Toast.makeText(it, it.getString(R.string.toast_point_recorded), Toast.LENGTH_SHORT).show() }
}

fun recordDurationStart(): Calendar = Calendar.getInstance()

fun recordDurationStop(
    scope: CoroutineScope,
    repository: DataRepository,
    eventId: Long,
    startTime: Calendar,
    offsetSeconds: Int = 5,
    context: Context? = null
) {
    val endDate = Calendar.getInstance().apply { add(Calendar.SECOND, -offsetSeconds) }
    scope.launch {
        repository.insertDurationRecord(
            eventId,
            DATE_FORMAT.format(startTime.time),
            TIME_FORMAT.format(startTime.time),
            DATE_FORMAT.format(endDate.time),
            TIME_FORMAT.format(endDate.time)
        )
    }
    context?.let { Toast.makeText(it, it.getString(R.string.toast_duration_recorded), Toast.LENGTH_SHORT).show() }
}

fun toastRecordingStarted(context: Context) {
    Toast.makeText(context, context.getString(R.string.toast_recording_started), Toast.LENGTH_SHORT).show()
}

fun showRecordingNotification(context: Context, eventName: String, notificationId: Int) {
    val tapIntent = PendingIntent.getActivity(
        context, notificationId,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val stopIntent = PendingIntent.getActivity(
        context, notificationId + 1000,
        Intent(context, MainActivity::class.java).apply {
            action = App.ACTION_STOP_RECORDING
            putExtra("notificationId", notificationId)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, App.CHANNEL_RECORDING)
        .setContentTitle(context.getString(R.string.notification_title, eventName))
        .setContentText(context.getString(R.string.notification_text))
        .setSmallIcon(android.R.drawable.ic_media_play)
        .setContentIntent(tapIntent)
        .addAction(0, context.getString(R.string.notification_stop), stopIntent)
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.notify(notificationId, notification)
}

fun cancelRecordingNotification(context: Context, notificationId: Int) {
    (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId)
}