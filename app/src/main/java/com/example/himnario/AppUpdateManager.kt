package com.example.himnario

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String,
    val notas: String
)

/**
 * Gestiona actualizaciones de la propia app (APK) dentro de la aplicación,
 * sin depender de Play Store ni del navegador:
 * 1. Lee `catalogo/app_version.json` desde GitHub (gratis, sin cuota de Firebase).
 * 2. Si `versionCode` remoto es mayor al instalado, avisa al usuario.
 * 3. Descarga el APK con barra de progreso y abre el instalador nativo de Android.
 */
object AppUpdateManager {

    private const val TAG = "AppUpdateManager"
    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/Morfilj/Himnario/master/catalogo/app_version.json"
    private const val TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 5
    private const val UPDATES_DIR = "updates"
    private const val UPDATE_APK_NAME = "himnario-update.apk"

    fun getCurrentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return PackageInfoCompat.getLongVersionCode(info)
    }

    fun getCurrentVersionName(context: Context): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return info.versionName ?: "1.0"
    }

    suspend fun checkForUpdate(context: Context): AppUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val urlSinCache = "$VERSION_JSON_URL?t=${System.currentTimeMillis()}"
            val jsonText = downloadString(urlSinCache)
            val obj = JSONObject(jsonText)
            val remoteCode = obj.optLong("versionCode", 0L)
            val remoteName = obj.optString("versionName", remoteCode.toString()).trim()
            val urlKey = if (FlavorConfig.IS_ADMIN) "adminApkUrl" else "apkUrl"
            val apkUrl = obj.optString(urlKey, "").trim()
            val notas = obj.optString("notas", "").trim()

            val currentCode = getCurrentVersionCode(context)
            if (remoteCode > currentCode && apkUrl.isNotEmpty()) {
                AppUpdateInfo(
                    versionCode = remoteCode,
                    versionName = remoteName,
                    apkUrl = apkUrl,
                    notas = notas
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo comprobar actualización de la app", e)
            null
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (percent: Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        val targetFile = File(dir, UPDATE_APK_NAME)
        if (targetFile.exists()) targetFile.delete()

        val connection = openFollowingRedirects(apkUrl)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code al descargar la actualización")
            }
            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            var lastPercent = -1

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val percent = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                withContext(Dispatchers.Main) { onProgress(percent) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            withContext(Dispatchers.Main) { onProgress(100) }
            targetFile
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun downloadString(urlString: String): String {
        val connection = openFollowingRedirects(urlString)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects <= MAX_REDIRECTS) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = connection.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) error("Redirección sin destino")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects += 1
            } else {
                return connection
            }
        }
        error("Demasiadas redirecciones al descargar")
    }
}
