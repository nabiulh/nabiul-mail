package `in`.nabiul.mail.data

import android.content.Context
import `in`.nabiul.mail.model.AppThemeMode
import `in`.nabiul.mail.model.MailboxAccount
import org.json.JSONArray
import org.json.JSONObject

class MailboxStorage(context: Context) {
    private val prefs = context.getSharedPreferences("nabiul_mail_prefs", Context.MODE_PRIVATE)

    companion object {
        const val DEFAULT_API_BASE = "https://api.nabiul.in"
        const val LEGACY_WORKERS_API = "https://nabiul-temp-mail-api.nabiulwap.workers.dev"
        const val WEB_APP_URL = "https://mail.nabiul.in"
        private const val KEY_MAILBOXES = "mailboxes_json"
        private const val KEY_ACTIVE_ADDRESS = "active_address"
        private const val KEY_API_BASE = "api_base_url"
        private const val KEY_AUTO_REFRESH = "auto_refresh"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ADMIN_PASSWORD = "admin_password"
        private const val KEY_USER_EMAIL = "cloud_user_email"
        private const val KEY_USER_TOKEN = "cloud_user_token"
        private const val KEY_NAME_SEQ_INDEX = "name_seq_index"
        private const val KEY_PINNED_ADDRESSES = "pinned_addresses_json"
    }

    fun getMailboxes(): List<MailboxAccount> {
        val raw = prefs.getString(KEY_MAILBOXES, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    MailboxAccount(
                        address = o.getString("address"),
                        jwt = o.getString("jwt"),
                        addressId = o.optInt("addressId", 0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    fun saveMailboxes(list: List<MailboxAccount>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("address", m.address)
                    put("jwt", m.jwt)
                    put("addressId", m.addressId)
                    put("createdAt", m.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_MAILBOXES, arr.toString()).apply()
    }

    fun getActiveAddress(): String? = prefs.getString(KEY_ACTIVE_ADDRESS, null)

    fun setActiveAddress(address: String?) {
        prefs.edit().putString(KEY_ACTIVE_ADDRESS, address).apply()
    }

    fun getApiBaseUrl(): String {
        val saved = prefs.getString(KEY_API_BASE, DEFAULT_API_BASE)?.trim()?.trimEnd('/')
        if (saved.isNullOrBlank() || saved == LEGACY_WORKERS_API) {
            if (saved == LEGACY_WORKERS_API) {
                setApiBaseUrl(DEFAULT_API_BASE)
            }
            return DEFAULT_API_BASE
        }
        return saved
    }

    fun setApiBaseUrl(url: String) {
        prefs.edit().putString(KEY_API_BASE, url.trim().trimEnd('/')).apply()
    }

    fun isAutoRefreshEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_REFRESH, true)

    fun setAutoRefreshEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REFRESH, enabled).apply()
    }

    fun getThemeMode(): AppThemeMode {
        val name = prefs.getString(KEY_THEME_MODE, AppThemeMode.COLORFUL.name)
        return runCatching { AppThemeMode.valueOf(name ?: AppThemeMode.COLORFUL.name) }
            .getOrDefault(AppThemeMode.COLORFUL)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getAdminPassword(): String = prefs.getString(KEY_ADMIN_PASSWORD, "") ?: ""

    fun setAdminPassword(password: String) {
        prefs.edit().putString(KEY_ADMIN_PASSWORD, password).apply()
    }

    fun getUserEmail(): String = prefs.getString(KEY_USER_EMAIL, "") ?: ""

    fun getUserToken(): String = prefs.getString(KEY_USER_TOKEN, "") ?: ""

    fun saveCloudUser(email: String, token: String) {
        prefs.edit()
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_USER_TOKEN, token)
            .apply()
    }

    fun clearCloudUser() {
        prefs.edit()
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_TOKEN)
            .apply()
    }

    fun getNameSeqIndex(): Int = prefs.getInt(KEY_NAME_SEQ_INDEX, 0)

    fun setNameSeqIndex(index: Int) {
        prefs.edit().putInt(KEY_NAME_SEQ_INDEX, index).apply()
    }

    fun getLastSeenMailId(address: String): Int =
        prefs.getInt("last_seen_mail_$address", -1)

    fun setLastSeenMailId(address: String, mailId: Int) {
        prefs.edit().putInt("last_seen_mail_$address", mailId).apply()
    }

    fun getMailboxPhotoBase64(address: String): String? =
        prefs.getString("photo_$address", null)?.takeIf { it.isNotBlank() }

    fun setMailboxPhotoBase64(address: String, base64: String?) {
        if (base64.isNullOrBlank()) {
            prefs.edit().remove("photo_$address").apply()
        } else {
            prefs.edit().putString("photo_$address", base64).apply()
        }
    }

    fun getPinnedAddresses(): List<String> {
        val raw = prefs.getString(KEY_PINNED_ADDRESSES, "[]") ?: "[]"
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) add(s)
            }
        }
    }

    fun setPinnedAddresses(list: List<String>) {
        val arr = JSONArray()
        list.distinct().forEach { arr.put(it) }
        prefs.edit().putString(KEY_PINNED_ADDRESSES, arr.toString()).apply()
    }
}
