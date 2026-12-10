package top.lighilit.event_dater.auth

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AuthState(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val token: String? = null
)

abstract class TokenAuth : Auth {
    override val isFake: Boolean = false
    private companion object {
        const val PREFS_NAME = "event_dater_auth"
        const val KEY_TOKEN = "auth_token"
        const val KEY_USERNAME = "auth_username"
    }

    private var appContext: Context? = null

    protected val _isLoggedIn = MutableStateFlow(false)
    override val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    protected val _username = MutableStateFlow("")
    override val username: StateFlow<String> = _username.asStateFlow()

    override fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val token = prefs.getString(KEY_TOKEN, null)
        val savedUsername = prefs.getString(KEY_USERNAME, null)
        if (token != null && savedUsername != null) {
            _isLoggedIn.value = true
            _username.value = savedUsername
        }
    }

    override fun logout() {
        _isLoggedIn.value = false
        _username.value = ""
        persistToken(null, null)
    }

    protected fun persistToken(token: String?, username: String?) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.apply {
            if (token != null) putString(KEY_TOKEN, token) else remove(KEY_TOKEN)
            if (username != null) putString(KEY_USERNAME, username) else remove(KEY_USERNAME)
            apply()
        }
    }
}

object FakeAuth : TokenAuth() {
    override val isFake: Boolean = true
    override fun login(username: String, password: String): Boolean {
        val token = java.util.UUID.randomUUID().toString()
        _isLoggedIn.value = true
        _username.value = "litlighilit"
        persistToken(token, "litlighilit")
        return true
    }
}

