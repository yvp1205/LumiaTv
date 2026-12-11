package com.example.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.TvInputSource
import com.example.data.model.WallpaperPluginInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class TvAndWallpaperRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    suspend fun loadTvInputs(): List<TvInputSource> = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            ?: return@withContext emptyList()
        val list = runCatching { manager.tvInputList }.getOrDefault(emptyList())
        list.map { info: TvInputInfo ->
            val state = runCatching { manager.getInputState(info.id) }
                .getOrDefault(TvInputManager.INPUT_STATE_CONNECTED)
            val label = runCatching { info.loadLabel(context)?.toString()?.trim() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: info.id
            TvInputSource(
                id = info.id,
                label = label,
                state = state,
                isConnected = state != TvInputManager.INPUT_STATE_DISCONNECTED,
            )
        }.sortedBy { it.label.lowercase() }
    }

    fun launchTvInput(inputId: String): Boolean {
        val uri = runCatching { TvContract.buildChannelUriForPassthroughInput(inputId) }
            .getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun discoverWallpaperPlugins(): List<WallpaperPluginInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "tv.projectivy.plugin.WALLPAPER_PROVIDER",
            "tv.projectivy.plugin.wallpaper.WALLPAPER_PROVIDER",
        )
        val seenPackages = linkedMapOf<String, WallpaperPluginInfo>()

        for (action in actions) {
            val intent = Intent(action)
            val services = queryServices(intent)
            for (resolveInfo in services) {
                val serviceInfo = resolveInfo.serviceInfo ?: continue
                val pkg = serviceInfo.packageName ?: continue
                if (seenPackages.containsKey(pkg)) continue

                val meta = serviceInfo.metaData
                val metaName = meta?.getString("name")?.trim()?.takeIf { it.isNotEmpty() }
                val label = metaName
                    ?: resolveInfo.loadLabel(packageManager)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: pkg
                val settingsActivity = meta?.getString("settingsActivity")
                val iconBitmap = runCatching {
                    resolveInfo.loadIcon(packageManager)?.toScaledBitmap(128, 128)?.asImageBitmap()
                }.getOrNull()

                seenPackages[pkg] = WallpaperPluginInfo(
                    packageName = pkg,
                    serviceName = serviceInfo.name,
                    displayName = label,
                    settingsActivity = settingsActivity,
                    iconBitmap = iconBitmap,
                )
            }
        }
        seenPackages.values.toList().sortedBy { it.displayName.lowercase() }
    }

    fun openPluginSettings(plugin: WallpaperPluginInfo): Boolean {
        val settingsName = plugin.settingsActivity
        if (!settingsName.isNullOrBlank()) {
            val resolvedClass = if (settingsName.startsWith(".")) {
                "${plugin.packageName}$settingsName"
            } else {
                settingsName
            }
            val intent = Intent().apply {
                component = ComponentName(plugin.packageName, resolvedClass)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }
        val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(plugin.packageName)
            ?: packageManager.getLaunchIntentForPackage(plugin.packageName)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)
    }

    suspend fun copyPickedImageToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
            // Clean up older custom wallpaper files
            context.filesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("custom_wallpaper_") && file != targetFile) {
                    file.delete()
                }
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            targetFile.absolutePath
        }.getOrNull()
    }

    suspend fun resolveRemoteWallpaperUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawUrl.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "URL must start with http:// or https://"
            }

            val lower = trimmed.lowercase()
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp")
            ) {
                return@runCatching trimmed
            }

            val connection = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json, image/*")
            }

            try {
                val code = connection.responseCode
                require(code in 200..299) { "Server returned HTTP $code" }

                val contentType = connection.contentType?.lowercase().orEmpty()
                if (contentType.startsWith("image/")) {
                    return@runCatching trimmed
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }.trim()
                if (body.startsWith("{") || body.startsWith("[")) {
                    val extracted = extractImageUrlFromJson(body, trimmed)
                    if (!extracted.isNullOrBlank()) {
                        return@runCatching extracted
                    }
                }
                trimmed
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun extractImageUrlFromJson(jsonText: String, baseUrl: String): String? {
        val candidates = mutableListOf<String>()

        fun collectFromObj(obj: JSONObject) {
            val keys = listOf(
                "url", "image", "imageUrl", "image_url", "backdrop",
                "backdropUrl", "backdrop_url", "background", "wallpaper", "src", "file_path",
            )
            for (k in keys) {
                val v = obj.optString(k, "").trim()
                if (v.isNotEmpty() && v != "null") candidates.add(v)
            }
            val listKeys = listOf("items", "wallpapers", "backgrounds", "results", "data", "images")
            for (lk in listKeys) {
                val arr = obj.optJSONArray(lk) ?: continue
                for (i in 0 until arr.length()) {
                    val elem = arr.opt(i)
                    if (elem is JSONObject) collectFromObj(elem)
                    else if (elem is String && elem.isNotBlank()) candidates.add(elem.trim())
                }
            }
        }

        if (jsonText.startsWith("[")) {
            val arr = JSONArray(jsonText)
            for (i in 0 until arr.length()) {
                val elem = arr.opt(i)
                if (elem is JSONObject) collectFromObj(elem)
                else if (elem is String && elem.isNotBlank()) candidates.add(elem.trim())
            }
        } else {
            collectFromObj(JSONObject(jsonText))
        }

        val picked = candidates.randomOrNull() ?: return null
        return if (picked.startsWith("http://") || picked.startsWith("https://")) {
            picked
        } else {
            runCatching { URL(URL(baseUrl), picked).toString() }.getOrNull() ?: picked
        }
    }

    private fun queryServices(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentServices(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentServices(intent, PackageManager.GET_META_DATA)
        }

    private fun Drawable.toScaledBitmap(maxWidth: Int, maxHeight: Int): Bitmap? {
        if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= maxWidth && h <= maxHeight) return bitmap
            val scale = minOf(maxWidth.toFloat() / w, maxHeight.toFloat() / h)
            return Bitmap.createScaledBitmap(
                bitmap,
                (w * scale).toInt().coerceAtLeast(1),
                (h * scale).toInt().coerceAtLeast(1),
                true,
            )
        }
        val rawW = intrinsicWidth.takeIf { it > 0 } ?: maxWidth
        val rawH = intrinsicHeight.takeIf { it > 0 } ?: maxHeight
        val scale = minOf(maxWidth.toFloat() / rawW, maxHeight.toFloat() / rawH, 1f)
        val targetW = (rawW * scale).toInt().coerceAtLeast(1)
        val targetH = (rawH * scale).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        setBounds(0, 0, targetW, targetH)
        draw(canvas)
        return out
    }
}
