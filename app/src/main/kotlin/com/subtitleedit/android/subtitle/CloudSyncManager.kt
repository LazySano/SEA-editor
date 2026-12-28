package com.subtitleedit.android.subtitle

import android.content.Context
import com.subtitleedit.android.ui.theme.tr
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class CloudProvider(val id: String) {
  NONE("none"),
  GOOGLE_DRIVE("gdrive"),
  DROPBOX("dropbox"),
  WEBDAV("webdav");

  companion object {
    fun fromId(id: String?): CloudProvider = entries.firstOrNull { it.id == id } ?: NONE
  }
}

data class CloudSyncState(
  val activeProvider: CloudProvider = CloudProvider.NONE,
  val googleClientId: String = "",
  val googleEmail: String = "",
  val googleConnected: Boolean = false,
  val dropboxAppKey: String = "",
  val dropboxEmail: String = "",
  val dropboxConnected: Boolean = false,
  val webDavUrl: String = "",
  val webDavUser: String = "",
  val webDavConnected: Boolean = false,
  val autoBackupEnabled: Boolean = false,
  val autoBackupIntervalHours: Int = 12,
  val autoBackupWifiOnly: Boolean = true,
  val lastBackupTimeMs: Long = 0L,
  val lastBackupStatus: String = "",
)

object CloudSyncManager {
  const val REDIRECT_URI = "com.subtitleedit.android://oauth2redirect"
  const val GOOGLE_REDIRECT_URI = "com.subtitleedit.android:/oauth2redirect"
  const val DEFAULT_GOOGLE_CLIENT_ID = ""
  const val DEFAULT_DROPBOX_APP_KEY = ""
  private const val PREFS_NAME = "cloud_sync"
  private const val BACKUP_FILENAME = "SEA-Editor-Backup.zip"

  private val client = OkHttpClient.Builder()
    .followRedirects(false)
    .connectTimeout(25, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(90, TimeUnit.SECONDS)
    .build()

  private val _state = MutableStateFlow(CloudSyncState())
  val state: StateFlow<CloudSyncState> = _state.asStateFlow()

  private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun refreshState(context: Context): CloudSyncState {
    val p = prefs(context)
    val next = CloudSyncState(
      activeProvider = CloudProvider.fromId(p.getString("provider", "none")),
      googleClientId = p.getString("gdrive_client_id", "").orEmpty().ifBlank { DEFAULT_GOOGLE_CLIENT_ID },
      googleEmail = p.getString("gdrive_email", "") ?: "",
      googleConnected = !p.getString("gdrive_refresh_token", "").isNullOrBlank() ||
        !p.getString("gdrive_access_token", "").isNullOrBlank(),
      dropboxAppKey = p.getString("dropbox_client_id", "").orEmpty().ifBlank { DEFAULT_DROPBOX_APP_KEY },
      dropboxEmail = p.getString("dropbox_email", "") ?: "",
      dropboxConnected = !p.getString("dropbox_refresh_token", "").isNullOrBlank() ||
        !p.getString("dropbox_access_token", "").isNullOrBlank(),
      webDavUrl = p.getString("webdav_url", "") ?: "",
      webDavUser = p.getString("webdav_user", "") ?: "",
      webDavConnected = !p.getString("webdav_url", "").isNullOrBlank() &&
        !p.getString("webdav_user", "").isNullOrBlank(),
      autoBackupEnabled = p.getBoolean("auto_backup_enabled", false),
      autoBackupIntervalHours = p.getInt("auto_backup_interval_hours", 12).coerceIn(1, 168),
      autoBackupWifiOnly = p.getBoolean("auto_backup_wifi_only", true),
      lastBackupTimeMs = p.getLong("last_backup_time", 0L),
      lastBackupStatus = p.getString("last_backup_status", "") ?: "",
    )
    _state.value = next
    return next
  }

  internal fun generateCodeVerifier(): String {
    val bytes = ByteArray(48)
    SecureRandom().nextBytes(bytes)
    return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  internal fun generateCodeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
    return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
  }

  internal fun normalizeWebDavBaseUrl(rawUrl: String): String =
    rawUrl.trim().trimEnd('/').also {
      val uri = java.net.URI(it)
      require(uri.scheme == "https" && uri.host != null && uri.userInfo == null && uri.query == null && uri.fragment == null) { "HTTPS required" }
    }

  fun startOAuthLogin(context: Context, provider: CloudProvider, clientId: String) {
    val trimmedId = clientId.trim()
    require(trimmedId.isNotBlank()) { "Client ID / App Key is required" }
    require(provider == CloudProvider.GOOGLE_DRIVE || provider == CloudProvider.DROPBOX)

    val verifier = generateCodeVerifier()
    val challenge = generateCodeChallenge(verifier)
    val oauthState = UUID.randomUUID().toString()

    prefs(context).edit()
      .putString("pending_provider", provider.id)
      .putString("pending_verifier", verifier)
      .putString("pending_state", oauthState)
      .putLong("pending_time", System.currentTimeMillis())
      .putString(if (provider == CloudProvider.GOOGLE_DRIVE) "gdrive_client_id" else "dropbox_client_id", trimmedId)
      .apply()
    refreshState(context)

    val authUri = if (provider == CloudProvider.GOOGLE_DRIVE) {
      Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
        .appendQueryParameter("client_id", trimmedId)
        .appendQueryParameter("redirect_uri", GOOGLE_REDIRECT_URI)
        .appendQueryParameter("response_type", "code")
        .appendQueryParameter("scope", "https://www.googleapis.com/auth/drive.file openid email")
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("code_challenge_method", "S256")
        .appendQueryParameter("access_type", "offline")
        .appendQueryParameter("prompt", "consent")
        .appendQueryParameter("state", oauthState)
        .build()
    } else {
      Uri.parse("https://www.dropbox.com/oauth2/authorize").buildUpon()
        .appendQueryParameter("client_id", trimmedId)
        .appendQueryParameter("redirect_uri", REDIRECT_URI)
        .appendQueryParameter("response_type", "code")
        .appendQueryParameter("code_challenge", challenge)
        .appendQueryParameter("code_challenge_method", "S256")
        .appendQueryParameter("token_access_type", "offline")
        .appendQueryParameter("state", oauthState)
        .build()
    }

    val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }

  suspend fun handleAuthRedirect(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val error = uri.getQueryParameter("error")
      if (!error.isNullOrBlank()) {
        val desc = uri.getQueryParameter("error_description") ?: error
        error("OAuth cancelled/failed: $desc")
      }
      val code = uri.getQueryParameter("code") ?: error("Missing authorization code")
      val returnedState = uri.getQueryParameter("state")
      val p = prefs(context)
      val expectedState = p.getString("pending_state", null)
      val verifier = p.getString("pending_verifier", null) ?: error("Missing PKCE verifier")
      val provider = CloudProvider.fromId(p.getString("pending_provider", null))
      if (expectedState == null || returnedState != expectedState) {
        error("OAuth state mismatch")
      }

      val prefix = if (provider == CloudProvider.GOOGLE_DRIVE) "gdrive" else "dropbox"
      val clientId = p.getString("${prefix}_client_id", "")?.trim().orEmpty()
      if (clientId.isBlank()) error("Missing Client ID / App Key")

      val tokenUrl = if (provider == CloudProvider.GOOGLE_DRIVE) {
        "https://oauth2.googleapis.com/token"
      } else {
        "https://api.dropboxapi.com/oauth2/token"
      }

      val redirectUri = if (provider == CloudProvider.GOOGLE_DRIVE) GOOGLE_REDIRECT_URI else REDIRECT_URI

      require(uri.toString().substringBefore('?') == redirectUri)
      require(System.currentTimeMillis() - p.getLong("pending_time",0) in 0L..900000L)
      val form = FormBody.Builder()
        .add("client_id", clientId)
        .add("code", code)
        .add("code_verifier", verifier)
        .add("redirect_uri", redirectUri)
        .add("grant_type", "authorization_code")
        .build()

      val resp = client.newCall(Request.Builder().url(tokenUrl).post(form).build()).execute()
      val body = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) error("Token exchange failed (${resp.code})")

      val json = JSONObject(body)
      val accessToken = json.getString("access_token")
      val refreshToken = json.optString("refresh_token", "")
      val expiresIn = json.optLong("expires_in", 3600L)
      val expiresAt = System.currentTimeMillis() + (expiresIn * 1000L)

      val email = fetchUserEmail(provider, accessToken).orEmpty()

      stopSchedule(context)
      p.edit()
        .putString("provider", provider.id)
        .putString("${prefix}_access_token", accessToken)
        .apply {
          if (refreshToken.isNotBlank()) putString("${prefix}_refresh_token", refreshToken) else remove("${prefix}_refresh_token")
        }
        .putLong("${prefix}_expires_at", expiresAt)
        .putString("${prefix}_email", email)
        .remove("pending_provider")
        .remove("pending_verifier")
        .remove("pending_state")
        .apply()

      refreshState(context)
      if (email.isNotBlank()) "Signed in as $email" else "Signed in to ${provider.name}"
    }
  }

  private fun fetchUserEmail(provider: CloudProvider, accessToken: String): String? = runCatching {
    val req = if (provider == CloudProvider.GOOGLE_DRIVE) {
      Request.Builder()
        .url("https://www.googleapis.com/oauth2/v2/userinfo")
        .header("Authorization", "Bearer $accessToken")
        .build()
    } else {
      Request.Builder()
        .url("https://api.dropboxapi.com/2/users/get_current_account")
        .header("Authorization", "Bearer $accessToken")
        .post("".toRequestBody(null))
        .build()
    }
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) return@use null
      val json = JSONObject(resp.body?.string().orEmpty())
      json.optString("email", "")
    }
  }.getOrNull()

  fun signOut(context: Context, provider: CloudProvider) {
    val p = prefs(context)
    val ed = p.edit()
    when (provider) {
      CloudProvider.GOOGLE_DRIVE -> {
        ed.remove("gdrive_access_token").remove("gdrive_refresh_token").remove("gdrive_expires_at").remove("gdrive_email")
      }
      CloudProvider.DROPBOX -> {
        ed.remove("dropbox_access_token").remove("dropbox_refresh_token").remove("dropbox_expires_at").remove("dropbox_email")
      }
      CloudProvider.WEBDAV -> {
        ed.remove("webdav_url").remove("webdav_user").remove("webdav_pass")
      }
      CloudProvider.NONE -> Unit
    }
    if (CloudProvider.fromId(p.getString("provider", "none")) == provider) {
      stopSchedule(context)
      ed.putString("provider", CloudProvider.NONE.id)
    }
    ed.apply()
    refreshState(context)
  }

  suspend fun testAndSaveWebDav(
    context: Context,
    rawUrl: String,
    username: String,
    password: String,
  ): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val baseUrl = normalizeWebDavBaseUrl(rawUrl)
      val user = username.trim()
      require(user.isNotBlank()) { "Username is required" }

      val auth = Credentials.basic(user, password)
      val req = Request.Builder()
        .url(baseUrl)
        .header("Authorization", auth)
        .method("OPTIONS", null)
        .build()

      client.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          error("WebDAV server returned HTTP ${resp.code}")
        }
      }

      stopSchedule(context)
      prefs(context).edit()
        .putString("provider", CloudProvider.WEBDAV.id)
        .putString("webdav_url", baseUrl)
        .putString("webdav_user", user)
        .putString("webdav_pass", password)
        .apply()
      refreshState(context)
      tr("Connected to WebDAV ($baseUrl)","تم الاتصال بـ WebDAV ($baseUrl)")
    }
  }

  private fun stopSchedule(context:Context) {
    prefs(context).edit().putBoolean("auto_backup_enabled",false).remove("last_backup_time").remove("last_backup_status").apply()
    CloudBackupWorker.schedule(context,false,12,true)
  }

  fun setActiveProvider(context: Context, provider: CloudProvider) {
    if(refreshState(context).activeProvider!=provider) stopSchedule(context)
    prefs(context).edit().putString("provider", provider.id).apply()
    refreshState(context)
  }

  fun setAutoBackup(context: Context, enabled: Boolean, intervalHours: Int, wifiOnly: Boolean) {
    prefs(context).edit()
      .putBoolean("auto_backup_enabled", enabled)
      .putInt("auto_backup_interval_hours", intervalHours.coerceIn(1, 168))
      .putBoolean("auto_backup_wifi_only", wifiOnly)
      .apply()
    refreshState(context)
    CloudBackupWorker.schedule(context, enabled, intervalHours.coerceIn(1, 168), wifiOnly)
  }

  private fun ensureValidAccessToken(context: Context, provider: CloudProvider): String {
    val p = prefs(context)
    val prefix = if (provider == CloudProvider.GOOGLE_DRIVE) "gdrive" else "dropbox"
    val access = p.getString("${prefix}_access_token", "").orEmpty()
    val expiresAt = p.getLong("${prefix}_expires_at", 0L)
    if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000L) {
      return access
    }
    val refresh = p.getString("${prefix}_refresh_token", "").orEmpty()
    val clientId = p.getString("${prefix}_client_id", "").orEmpty()
    if (refresh.isBlank() || clientId.isBlank()) {
      error("Not signed in to ${provider.name}. Please sign in again.")
    }

    val tokenUrl = if (provider == CloudProvider.GOOGLE_DRIVE) {
      "https://oauth2.googleapis.com/token"
    } else {
      "https://api.dropboxapi.com/oauth2/token"
    }
    val form = FormBody.Builder()
      .add("client_id", clientId)
      .add("refresh_token", refresh)
      .add("grant_type", "refresh_token")
      .build()
    client.newCall(Request.Builder().url(tokenUrl).post(form).build()).execute().use { resp ->
      val body = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) error("Token refresh failed (${resp.code})")
      val json = JSONObject(body)
      val newAccess = json.getString("access_token")
      val newRefresh = json.optString("refresh_token", "")
      val newExpires = System.currentTimeMillis() + (json.optLong("expires_in", 3600L) * 1000L)
      p.edit()
        .putString("${prefix}_access_token", newAccess)
        .apply { if (newRefresh.isNotBlank()) putString("${prefix}_refresh_token", newRefresh) }
        .putLong("${prefix}_expires_at", newExpires)
        .apply()
      return newAccess
    }
  }

  suspend fun uploadBackupFile(context: Context, zipFile: File): Result<String> = withContext(Dispatchers.IO) {
    val result = runCatching {
      require(zipFile.length() in 1L..268435456L)
      val st = refreshState(context)
      when (st.activeProvider) {
        CloudProvider.NONE -> error("No cloud provider configured")
        CloudProvider.GOOGLE_DRIVE -> uploadToGoogleDrive(context, zipFile)
        CloudProvider.DROPBOX -> uploadToDropbox(context, zipFile)
        CloudProvider.WEBDAV -> uploadToWebDav(context, zipFile)
      }
    }
    val msg = result.getOrElse { tr("Upload failed. Check the account and connection.","تعذّر الرفع. تحقّق من الحساب والاتصال.") }
    prefs(context).edit()
      .putLong("last_backup_time", System.currentTimeMillis())
      .putString("last_backup_status", msg)
      .apply()
    refreshState(context)
    result
  }

  suspend fun downloadLatestBackupToCache(context: Context): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val st = refreshState(context)
      val dir = File(context.cacheDir, "backups").apply { if (!exists()) mkdirs() }
      val out = File.createTempFile("restore-", ".zip", dir)
      try {
      when (st.activeProvider) {
        CloudProvider.NONE -> error("No cloud provider configured")
        CloudProvider.GOOGLE_DRIVE -> downloadFromGoogleDrive(context, out)
        CloudProvider.DROPBOX -> downloadFromDropbox(context, out)
        CloudProvider.WEBDAV -> downloadFromWebDav(context, out)
      }
      out
      } catch(e:Throwable){ out.delete();throw e }
    }
  }

  private fun findGoogleDriveFileId(token: String): String? {
    val url = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
      .appendQueryParameter("q", "name='$BACKUP_FILENAME' and trashed=false and 'root' in parents")
      .appendQueryParameter("spaces", "drive")
      .appendQueryParameter("orderBy", "modifiedTime desc")
      .appendQueryParameter("fields", "files(id,name)")
      .build()
      .toString()
    val req = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
    client.newCall(req).execute().use { resp ->
      check(resp.isSuccessful) { "Drive HTTP "+resp.code }
      val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: return null
      return if (files.length() > 0) files.getJSONObject(0).getString("id") else null
    }
  }

  private fun uploadToGoogleDrive(context: Context, zipFile: File): String {
    val token = ensureValidAccessToken(context, CloudProvider.GOOGLE_DRIVE)
    val existingId = findGoogleDriveFileId(token)
    val zipMedia = "application/zip".toMediaType()
    val req = if (existingId != null) {
      Request.Builder()
        .url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
        .header("Authorization", "Bearer $token")
        .patch(zipFile.asRequestBody(zipMedia))
        .build()
    } else {
      val metadata = JSONObject().put("name", BACKUP_FILENAME).toString()
        .toRequestBody("application/json; charset=utf-8".toMediaType())
      val body = MultipartBody.Builder()
        .setType("multipart/related".toMediaType())
        .addPart(metadata)
        .addPart(zipFile.asRequestBody(zipMedia))
        .build()
      Request.Builder()
        .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
        .header("Authorization", "Bearer $token")
        .post(body)
        .build()
    }
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("Google Drive HTTP ${resp.code}")
    }
    return tr("Uploaded to My Drive/$BACKUP_FILENAME","تم الرفع إلى My Drive/$BACKUP_FILENAME")
  }

  private fun downloadFromGoogleDrive(context: Context, destFile: File) {
    val token = ensureValidAccessToken(context, CloudProvider.GOOGLE_DRIVE)
    val fileId = findGoogleDriveFileId(token) ?: error("No backup found on Google Drive")
    val req = Request.Builder()
      .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
      .header("Authorization", "Bearer $token")
      .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("Google Drive download HTTP ${resp.code}")
      resp.body?.byteStream()?.use { input ->
        destFile.outputStream().use { CloudBackupManager.copyLimited(input,it,256L*1024*1024) }
      } ?: error("Empty response from Google Drive")
    }
  }

  private fun uploadToDropbox(context: Context, zipFile: File): String {
    val token = ensureValidAccessToken(context, CloudProvider.DROPBOX)
    val apiArg = JSONObject()
      .put("path", "/$BACKUP_FILENAME")
      .put("mode", "overwrite")
      .put("autorename", false)
      .put("mute", true)
      .toString()
    val req = Request.Builder()
      .url("https://content.dropboxapi.com/2/files/upload")
      .header("Authorization", "Bearer $token")
      .header("Dropbox-API-Arg", apiArg)
      .post(zipFile.asRequestBody("application/octet-stream".toMediaType()))
      .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("Dropbox HTTP ${resp.code}")
    }
    return tr("Uploaded to Dropbox · Apps/<app>/$BACKUP_FILENAME","تم الرفع إلى Dropbox · Apps/<اسم التطبيق>/$BACKUP_FILENAME")
  }

  private fun downloadFromDropbox(context: Context, destFile: File) {
    val token = ensureValidAccessToken(context, CloudProvider.DROPBOX)
    val apiArg = JSONObject().put("path", "/$BACKUP_FILENAME").toString()
    val req = Request.Builder()
      .url("https://content.dropboxapi.com/2/files/download")
      .header("Authorization", "Bearer $token")
      .header("Dropbox-API-Arg", apiArg)
      .post("".toRequestBody(null))
      .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("Dropbox download HTTP ${resp.code}")
      resp.body?.byteStream()?.use { input ->
        destFile.outputStream().use { CloudBackupManager.copyLimited(input,it,256L*1024*1024) }
      } ?: error("Empty response from Dropbox")
    }
  }

  private fun uploadToWebDav(context: Context, zipFile: File): String {
    val p = prefs(context)
    val baseUrl = normalizeWebDavBaseUrl(p.getString("webdav_url", "").orEmpty())
    val user = p.getString("webdav_user", "").orEmpty()
    val pass = p.getString("webdav_pass", "").orEmpty()
    val auth = Credentials.basic(user, pass)

    val folderUrl = "$baseUrl/SEA-Editor"
    runCatching {
      client.newCall(
        Request.Builder().url(folderUrl).header("Authorization", auth).method("MKCOL", null).build()
      ).execute().close()
    }

    val targetUrl = "$folderUrl/$BACKUP_FILENAME"
    val req = Request.Builder()
      .url(targetUrl)
      .header("Authorization", auth)
      .put(zipFile.asRequestBody("application/zip".toMediaType()))
      .build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("WebDAV HTTP ${resp.code}")
    }
    return tr("Uploaded to WebDAV · SEA-Editor/$BACKUP_FILENAME","تم الرفع إلى WebDAV · SEA-Editor/$BACKUP_FILENAME")
  }

  private fun downloadFromWebDav(context: Context, destFile: File) {
    val p = prefs(context)
    val baseUrl = normalizeWebDavBaseUrl(p.getString("webdav_url", "").orEmpty())
    val user = p.getString("webdav_user", "").orEmpty()
    val pass = p.getString("webdav_pass", "").orEmpty()
    val auth = Credentials.basic(user, pass)
    val targetUrl = "$baseUrl/SEA-Editor/$BACKUP_FILENAME"
    val req = Request.Builder().url(targetUrl).header("Authorization", auth).get().build()
    client.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) error("WebDAV download HTTP ${resp.code}")
      resp.body?.byteStream()?.use { input ->
        destFile.outputStream().use { CloudBackupManager.copyLimited(input,it,256L*1024*1024) }
      } ?: error("Empty response from WebDAV")
    }
  }
}
