package potok.media.andoid

import android.content.Context
import android.content.SharedPreferences
import potok.media.andoid.network.PotokUser

class AuthManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("potok_auth_prefs", Context.MODE_PRIVATE)

    var potokToken: String?
        get() = prefs.getString("potok_token", null)
        set(value) = prefs.edit().putString("potok_token", value).apply()

    var traktToken: String?
        get() = prefs.getString("trakt_token", null)
        set(value) = prefs.edit().putString("trakt_token", value).apply()

    var syncStrategy: String
        get() = prefs.getString("sync_strategy", "none") ?: "none"
        set(value) = prefs.edit().putString("sync_strategy", value).apply()

    var potokUser: PotokUser?
        get() {
            val username = prefs.getString("potok_username", null) ?: return null
            val id = prefs.getString("potok_userid", null)
            val strategy = prefs.getString("sync_strategy", "none") ?: "none"
            val traktToken = prefs.getString("trakt_token", null)
            return PotokUser(id, username, strategy, traktToken)
        }
        set(value) {
            if (value != null) {
                prefs.edit()
                    .putString("potok_username", value.username)
                    .putString("potok_userid", value.id)
                    .putString("sync_strategy", value.syncStrategy)
                    .putString("trakt_token", value.traktAccessToken)
                    .apply()
            } else {
                prefs.edit()
                    .remove("potok_username")
                    .remove("potok_userid")
                    .apply()
            }
        }

    var theme: String
        get() = prefs.getString("theme", "system") ?: "system"
        set(value) = prefs.edit().putString("theme", value).apply()

    fun clear() {
        prefs.edit().clear().apply()
    }
}
