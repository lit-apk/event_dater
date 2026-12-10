package top.lighilit.event_dater

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import top.lighilit.event_dater.ui.AppNavigation
import top.lighilit.event_dater.ui.screens.RecordingNotificationHolder
import top.lighilit.event_dater.ui.theme.EventDaterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as App).repository
        val auth = (application as App).auth
        handleStopIntent(intent)

        setContent {
            EventDaterTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(repository = repository, auth = auth)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleStopIntent(intent)
    }

    private fun handleStopIntent(intent: Intent?) {
        if (intent?.action == App.ACTION_STOP_RECORDING) {
            val notificationId = intent.getIntExtra("notificationId", -1)
            if (notificationId != -1) {
                RecordingNotificationHolder.onStopClicked?.invoke(notificationId)
            }
        }
    }
}