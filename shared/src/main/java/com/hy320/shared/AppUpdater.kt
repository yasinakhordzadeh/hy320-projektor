package com.hy320.shared

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val versionCode: Int,
    val downloadUrl: String,
    val notes: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdater {
    const val REPO_OWNER = "yasinakhordzadeh"
    const val REPO_NAME = "hy320-projektor"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    fun getCurrentVersionCode(context: Context): Int {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
    }

    fun getCurrentVersionName(context: Context): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.versionName ?: "1.0"
    }

    fun checkForUpdate(context: Context, assetFileName: String): UpdateCheckResult {
        return try {
            val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HY320ProjektorApp")
            }

            val code = conn.responseCode
            if (code == 404) {
                return UpdateCheckResult.Error("هنوز نسخه‌ای در GitHub Releases منتشر نشده است.")
            }
            if (code !in 200..299) {
                return UpdateCheckResult.Error("خطای سرور گیت‌هاب (کد $code)")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "")
            val remoteCode = parseVersionCode(tagName)
            val currentCode = getCurrentVersionCode(context)

            val assets = json.optJSONArray("assets")
            var downloadUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    if (asset.optString("name") == assetFileName) {
                        downloadUrl = asset.optString("browser_download_url", "")
                        break
                    }
                }
            }

            if (downloadUrl.isBlank()) {
                return UpdateCheckResult.Error("فایل $assetFileName در آخرین نسخه پیدا نشد.")
            }

            if (remoteCode > currentCode) {
                UpdateCheckResult.UpdateAvailable(
                    ReleaseInfo(
                        tagName = tagName,
                        versionCode = remoteCode,
                        downloadUrl = downloadUrl,
                        notes = json.optString("body", "")
                    )
                )
            } else {
                UpdateCheckResult.UpToDate(getCurrentVersionName(context))
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("خطا در بررسی آپدیت: ${e.localizedMessage ?: "بدون اینترنت"}")
        }
    }

    fun downloadAndInstall(
        context: Context,
        downloadUrl: String,
        assetFileName: String,
        onProgress: (Int) -> Unit
    ): Result<Unit> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                error("لطفاً ابتدا مجوز نصب برنامه (Install unknown apps) را فعال کنید و دوباره بزنید.")
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, assetFileName)
            if (outFile.exists()) outFile.delete()

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "HY320ProjektorApp")
            }

            val total = conn.contentLength.toLong()
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }

            onProgress(100)

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        }
    }

    private fun parseVersionCode(tagName: String): Int {
        // Supports tags like "v1.0.5" -> 5 or "build-5" -> 5
        val lastNumber = Regex("(\\d+)$").find(tagName.trim())?.groupValues?.getOrNull(1)
        return lastNumber?.toIntOrNull() ?: 0
    }
}
