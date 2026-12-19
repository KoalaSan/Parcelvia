package com.koalasan.parcelvia.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Actualizaciones vía GitHub Releases (0.2.0).
 * Esquema de versionCode: mayor*10000 + menor*100 + parche (0.2.0-alpha = 200).
 * El workflow alpha-release publica el mismo código en PARCELVIA_VERSION_CODE.
 * Solo se consulta GitHub; sin rastreadores.
 */
data class ReleaseInfo(
    val tag: String,
    val versionCode: Int,
    val name: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
)

object UpdateChecker {
    private const val RELEASES_URL =
        "https://api.github.com/repos/KoalaSan/Parcelvia/releases?per_page=10"

    fun versionCodeOf(tag: String): Int? {
        val match = Regex("""v?(\d+)\.(\d+)\.(\d+)(?:-.*)?""").matchEntire(tag.trim())
            ?: return null
        val (major, minor, patch) = match.destructured
        return major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt()
    }

    suspend fun check(currentVersionCode: Int): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(RELEASES_URL).openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Parcelvia")
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().readText()
            val releases = JSONArray(body)
            var best: ReleaseInfo? = null
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (release.optBoolean("draft")) continue
                val tag = release.optString("tag_name")
                val code = versionCodeOf(tag) ?: continue
                if (code <= currentVersionCode) continue
                val assets = release.optJSONArray("assets") ?: continue
                var apkUrl: String? = null; var apkName: String? = null
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    val name = asset.optString("name")
                    if (name.endsWith(".apk")) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url")
                    }
                }
                if (apkUrl.isNullOrBlank()) continue
                val info = ReleaseInfo(tag, code,
                    release.optString("name").ifBlank { tag },
                    release.optString("body"), apkUrl, apkName ?: "Parcelvia.apk")
                if (best == null || code > best.versionCode) best = info
            }
            best
        }.getOrNull()
    }

    suspend fun download(context: Context, info: ReleaseInfo,
        onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, info.apkName)
            val conn = URL(info.apkUrl).openConnection() as HttpURLConnection
            conn.setRequestProperty("User-Agent", "Parcelvia")
            conn.connectTimeout = 10000; conn.readTimeout = 30000
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        if (total > 0) {
                            val progress = readTotal.toFloat() / total
                            withContext(Dispatchers.Main) { onProgress(progress) }
                        }
                    }
                }
            }
            file
        }.getOrNull()
    }

    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun unknownSourcesIntent(context: Context): Intent =
        Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"))

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context, "com.koalasan.parcelvia.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
