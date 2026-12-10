package top.lighilit.event_dater

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import top.lighilit.event_dater.auth.Auth
import top.lighilit.event_dater.auth.FakeAuth
import top.lighilit.event_dater.data.AppDatabase
import top.lighilit.event_dater.data.DataRepository

class App : Application() {
    val database by lazy {
        AppDatabase.getInstance(this)
    }
    val repository by lazy {
        DataRepository(database)
    }
    val auth: Auth = FakeAuth //

    override fun onCreate() {
        super.onCreate()
        auth.init(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_RECORDING,
                "Recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when a duration event is being recorded"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_RECORDING = "event_dater_recording"
        val ACTION_STOP_RECORDING: String by lazy {
            "${App::class.java.`package`?.name}.ACTION_STOP_RECORDING"
        }
    }
}
