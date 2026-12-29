package com.aioa.finance.data

import android.content.Context
import android.content.SharedPreferences

data class AuthTokens(
  val accessToken: String,
  val refreshToken: String,
)

class AuthStorage(context: Context) {
  private val prefs: SharedPreferences =
    context.getSharedPreferences("aioa_auth_prefs", Context.MODE_PRIVATE)

  fun getTokens(): AuthTokens? {
    val access = prefs.getString(KEY_ACCESS, null).orEmpty()
    val refresh = prefs.getString(KEY_REFRESH, null).orEmpty()
    if (access.isBlank() || refresh.isBlank()) return null
    return AuthTokens(access, refresh)
  }

  fun saveTokens(accessToken: String, refreshToken: String) {
    prefs.edit()
      .putString(KEY_ACCESS, accessToken)
      .putString(KEY_REFRESH, refreshToken)
      .apply()
  }

  fun saveAccessToken(accessToken: String) {
    prefs.edit().putString(KEY_ACCESS, accessToken).apply()
  }

  fun clearTokens() {
    prefs.edit().remove(KEY_ACCESS).remove(KEY_REFRESH).apply()
  }

  fun getBaseUrl(): String =
    prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL)?.trim()?.trimEnd('/')
      ?.takeIf { it.isNotBlank() } ?: DEFAULT_BASE_URL

  fun saveBaseUrl(url: String) {
    val cleaned = url.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
    prefs.edit().putString(KEY_BASE_URL, cleaned).apply()
  }

  fun isDarkTheme(): Boolean = prefs.getBoolean(KEY_DARK_THEME, false)

  fun setDarkTheme(dark: Boolean) {
    prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
  }

  companion object {
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_BASE_URL = "api_base_url"
    private const val KEY_DARK_THEME = "dark_theme"
    const val DEFAULT_BASE_URL = "http://10.0.2.2:8000"
  }
}
