package top.lighilit.event_dater.auth

import android.content.Context
import kotlinx.coroutines.flow.StateFlow

interface Auth {
    val isFake: Boolean  // if fake, "logout" button will be hidden
    val isLoggedIn: StateFlow<Boolean>
    val username: StateFlow<String>

    fun init(context: Context)
    fun login(username: String, password: String): Boolean
    fun logout()
}
