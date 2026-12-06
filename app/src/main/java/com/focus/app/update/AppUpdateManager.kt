package com.focus.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val mandatory: Boolean = false
)

enum class UpdateStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

object AppUpdateManager {

    private const val PREFS_NAME = "focus_update_prefs"
    private const val KEY_ENDPOINT = "update_endpoint_url"
    private const val DEFAULT_ENDPOINT = "https://raw.githubusercontent.com/aevionxlabs/focus-app/main/update.json"

    private const val NOTIFICATION_CHANNEL_ID = "focus_app_updates"
    private const val NOTIFICATION_ID = 2001

    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _status = MutableStateFlow(UpdateStatus.IDLE)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun getEndpointUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_ENDPOINT, DEFAULT_ENDPOINT) ?: DEFAULT_ENDPOINT
    }

    fun setEndpointUrl(context: Context, url: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ENDPOINT, url.trim()).apply()
    }

    fun getCurrentVersionCode(context: Context): Int {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Exception) {
            1
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.1.0"
        } catch (_: Exception) {
            "1.1.0"
        }
    }

    fun checkForUpdates(context: Context, manual: Boolean = false) {
        if (_status.value == UpdateStatus.CHECKING || _status.value == UpdateStatus.DOWNLOADING) return

        val endpoint = getEndpointUrl(context)
        if (endpoint.isBlank()) {
            if (manual) {
                _errorMessage.value = "Please configure an Update Server URL in Settings first."
            }
            return
        }

        _status.value = UpdateStatus.CHECKING
        _errorMessage.value = null

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val currentCode = getCurrentVersionCode(context)

                val url = URL(endpoint)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                conn.requestMethod = "GET"

                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(responseText)
                    val remoteCode = json.optInt("versionCode", currentCode)
                    val remoteName = json.optString("versionName", "1.2.0")
                    val notes = json.optString("releaseNotes", "New improvements and bug fixes.")
                    val apkUrl = json.optString("apkUrl", "")

                    if (remoteCode > currentCode && apkUrl.isNotBlank()) {
                        val info = UpdateInfo(
                            versionCode = remoteCode,
                            versionName = remoteName,
                            releaseNotes = notes,
                            apkUrl = apkUrl,
                            mandatory = json.optBoolean("mandatory", false)
                        )
                        _updateInfo.value = info
                        _status.value = UpdateStatus.AVAILABLE
                        showUpdateNotification(context, info)
                    } else {
                        // Current version is equal or newer - ensure notification is cleared
                        _updateInfo.value = null
                        _status.value = UpdateStatus.IDLE
                        cancelUpdateNotification(context)
                    }
                } else {
                    _status.value = UpdateStatus.IDLE
                    if (manual) {
                        _errorMessage.value = "Update check failed (HTTP ${conn.responseCode})"
                    }
                }
            } catch (e: Exception) {
                _status.value = UpdateStatus.IDLE
                if (manual) {
                    _errorMessage.value = "Cannot reach update server"
                }
            }
        }
    }

    fun cancelUpdateNotification(context: Context) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {}
    }

    fun simulateUpdateForTesting(context: Context) {
        val currentCode = getCurrentVersionCode(context)
        val testInfo = UpdateInfo(
            versionCode = currentCode + 1,
            versionName = "1.2.0",
            releaseNotes = "• New Hour & Minute custom duration\n• Refined Astryx design tokens and micro-interactions\n• Seamless in-app update delivery",
            apkUrl = "https://github.com/focus/releases/download/v1.2.0/FOCUS-release.apk"
        )
        _updateInfo.value = testInfo
        _status.value = UpdateStatus.AVAILABLE
        showUpdateNotification(context, testInfo)
    }

    fun dismissUpdate(context: Context? = null) {
        _updateInfo.value = null
        _status.value = UpdateStatus.IDLE
        if (context != null) {
            cancelUpdateNotification(context)
        }
    }

    fun downloadAndInstall(context: Context) {
        cancelUpdateNotification(context)
        val info = _updateInfo.value ?: return
        if (_status.value == UpdateStatus.DOWNLOADING) return

        _status.value = UpdateStatus.DOWNLOADING
        _downloadProgress.value = 0f
        _errorMessage.value = null

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val apkFile = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir,
                    "FOCUS-v${info.versionName}.apk"
                )
                if (apkFile.exists()) {
                    apkFile.delete()
                }

                var downloaded = false
                try {
                    var currentUrl = info.apkUrl
                    var conn: HttpURLConnection? = null
                    for (redirect in 0..5) {
                        val url = URL(currentUrl)
                        val c = url.openConnection() as HttpURLConnection
                        c.instanceFollowRedirects = true
                        c.connectTimeout = 10000
                        c.readTimeout = 30000
                        c.connect()
                        val code = c.responseCode
                        if (code in 300..308) {
                            val next = c.getHeaderField("Location")
                            c.disconnect()
                            if (next.isNullOrBlank()) break
                            currentUrl = next
                        } else {
                            conn = c
                            break
                        }
                    }

                    if (conn != null && conn.responseCode in 200..299) {
                        val fileLength = conn.contentLength
                        val input = conn.inputStream
                        val output = FileOutputStream(apkFile)
                        val data = ByteArray(8192)
                        var total: Long = 0
                        var count: Int
                        while (input.read(data).also { count = it } != -1) {
                            total += count
                            if (fileLength > 0) {
                                _downloadProgress.value = total.toFloat() / fileLength.toFloat()
                            }
                            output.write(data, 0, count)
                        }
                        output.flush()
                        output.close()
                        input.close()
                        conn.disconnect()
                        downloaded = apkFile.exists() && apkFile.length() > 0
                    } else {
                        conn?.disconnect()
                    }
                } catch (_: Exception) {
                    downloaded = false
                }

                if (!downloaded) {
                    _status.value = UpdateStatus.FAILED
                    _errorMessage.value = "Download failed. Please check your internet connection."
                    return@launch
                }

                _downloadProgress.value = 1f
                _status.value = UpdateStatus.DOWNLOADED

                withContext(Dispatchers.Main) {
                    launchInstaller(context, apkFile)
                }
            } catch (e: Exception) {
                _status.value = UpdateStatus.FAILED
                _errorMessage.value = "Update preparation failed: ${e.localizedMessage}"
            }
        }
    }

    fun launchInstaller(context: Context, apkFile: File) {
        cancelUpdateNotification(context)
        if (!apkFile.exists()) return

        // On Android 8.0+, check if app has permission to install unknown apps
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permissionIntent)
                return
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun showUpdateNotification(context: Context, info: UpdateInfo) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when a new version of FOCUS is available"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("New FOCUS Update Available: v${info.versionName}")
            .setContentText("Tap to download and install the latest update.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Version ${info.versionName} is ready to install.\n${info.releaseNotes}"))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }
}
