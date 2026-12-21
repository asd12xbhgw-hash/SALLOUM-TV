package com.salloum.tv.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/**
 * Self-update manager: checks a remote update.json for a newer versionCode,
 * downloads the APK and opens the installer. The update.json lives next to
 * the app's GitHub release assets.
 *
 * Expected update.json shape:
 * {
 *   "versionCode": 2,
 *   "versionName": "1.1",
 *   "apkUrl": "https://.../app-release.apk"
 * }
 */
object AppUpdateManager {

    // Change this to the real raw URL of your update.json when you publish a release
    const val UPDATE_JSON_URL: String = "https://raw.githubusercontent.com/asd12xbhgw-hash/SALLOUM-TV/main/update.json"

    private val client = OkHttpClient()

    data class UpdateInfo(val versionCode: Int, val versionName: String, val apkUrl: String)

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(UPDATE_JSON_URL).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val remoteCode = json.optInt("versionCode", -1)
                if (remoteCode > currentVersionCode) {
                    UpdateInfo(
                        versionCode = remoteCode,
                        versionName = json.optString("versionName", ""),
                        apkUrl = json.optString("apkUrl", "")
                    )
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun downloadApk(url: String, context: Context): File? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val sink = response.body ?: return@withContext null
                val file = File(context.cacheDir, "salloum-tv-update.apk")
                file.outputStream().use { out ->
                    sink.byteStream().copyTo(out)
                }
                file
            }
        } catch (_: Exception) {
            null
        }
    }

    fun installApk(context: Context, apkFile: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
