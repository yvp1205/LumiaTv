package com.example.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.AppCategory
import com.example.data.model.InstalledApp
import com.example.data.model.NetworkStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.abs

class InstalledAppsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val leanbackResolved = queryActivities(leanbackIntent)
        val standardResolved = queryActivities(launcherIntent)

        val byPackage = linkedMapOf<String, Pair<ResolveInfo, Boolean>>()

        for (info in leanbackResolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName) continue
            byPackage.putIfAbsent(pkg, info to true)
        }
        for (info in standardResolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName) continue
            byPackage.putIfAbsent(pkg, info to false)
        }

        byPackage.entries.mapNotNull { (pkg, pair) ->
            val (resolveInfo, isTvApp) = pair
            val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
            val appInfo = activityInfo.applicationInfo
            val label = resolveInfo.loadLabel(packageManager)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg

            val iconDrawable = runCatching { resolveInfo.loadIcon(packageManager) }.getOrNull()
            val bannerDrawable = runCatching {
                activityInfo.loadBanner(packageManager) ?: appInfo.loadBanner(packageManager)
            }.getOrNull()

            val iconBitmap = iconDrawable?.toScaledBitmap(maxWidth = 160, maxHeight = 160)
            val bannerBitmap = bannerDrawable?.toScaledBitmap(maxWidth = 360, maxHeight = 202)
            val accentColor = iconBitmap?.extractAccentColor(pkg) ?: fallbackAccent(pkg)

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val category = inferCategory(appInfo, pkg, label)

            InstalledApp(
                packageName = pkg,
                label = label,
                category = category,
                isTvApp = isTvApp,
                isSystemApp = isSystem,
                iconBitmap = iconBitmap?.asImageBitmap(),
                bannerBitmap = bannerBitmap?.asImageBitmap(),
                accentColor = accentColor,
            )
        }.sortedWith(compareByDescending<InstalledApp> { it.isTvApp }.thenBy { it.label.lowercase() })
    }

    fun packageChangesFlow(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun networkStatusFlow(): Flow<NetworkStatus> = callbackFlow {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) {
            trySend(NetworkStatus.OFFLINE)
            awaitClose {}
            return@callbackFlow
        }

        fun currentStatus(): NetworkStatus {
            val network = connectivityManager.activeNetwork ?: return NetworkStatus.OFFLINE
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return NetworkStatus.OFFLINE
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkStatus.ETHERNET
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkStatus.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkStatus.CELLULAR
                else -> NetworkStatus.OFFLINE
            }
        }

        trySend(currentStatus())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentStatus())
            }

            override fun onLost(network: Network) {
                trySend(currentStatus())
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(currentStatus())
            }
        }

        val registered = runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
            true
        }.getOrDefault(false)

        awaitClose {
            if (registered) {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        }
    }.distinctUntilChanged()

    fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
            ?: packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSystemSettings(action: String) {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched && action != Settings.ACTION_SETTINGS) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun isDefaultHomeLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }

    private fun queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

    private fun inferCategory(
        appInfo: ApplicationInfo,
        pkg: String,
        label: String,
    ): AppCategory {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.STREAMING
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.MUSIC
            }
        }
        val lower = "$pkg ${label.lowercase()}"
        return when {
            listOf(
                "youtube", "netflix", "disney", "hulu", "prime", "amazon.avod",
                "plex", "kodi", "jellyfin", "emby", "twitch", "vlc", "video",
                "tv", "stream", "hbo", "max", "peacock", "paramount", "crunchyroll",
                "tubi", "pluto", "mubi", "vimeo",
            ).any { lower.contains(it) } -> AppCategory.STREAMING

            listOf(
                "spotify", "music", "tidal", "pandora", "deezer", "soundcloud",
                "podcast", "radio", "audio", "tunein", "bandcamp", "ytmusic",
            ).any { lower.contains(it) } -> AppCategory.MUSIC

            listOf(
                "game", "play.games", "retroarch", "steam", "nvidia.geforce",
                "xbox", "playstation", "arcade", "emulator", "minecraft", "roblox",
            ).any { lower.contains(it) } -> AppCategory.GAMES

            else -> AppCategory.TOOLS
        }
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

    private fun Bitmap.extractAccentColor(seed: String): Color {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = (width / 8).coerceAtLeast(1)
        val stepY = (height / 8).coerceAtLeast(1)
        for (x in 0 until width step stepX) {
            for (y in 0 until height step stepY) {
                val px = getPixel(x, y)
                val alpha = (px ushr 24) and 0xFF
                if (alpha < 180) continue
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                if (max < 45 || min > 225) continue
                if (max - min < 25) continue
                rSum += r
                gSum += g
                bSum += b
                count++
            }
        }
        if (count == 0L) return fallbackAccent(seed)
        val avgR = (rSum / count).toInt().coerceIn(40, 240)
        val avgG = (gSum / count).toInt().coerceIn(40, 240)
        val avgB = (bSum / count).toInt().coerceIn(40, 240)
        return Color(avgR, avgG, avgB)
    }

    private fun fallbackAccent(seed: String): Color {
        val palette = listOf(
            Color(0xFF38BDF8),
            Color(0xFFF59E0B),
            Color(0xFF34D399),
            Color(0xFF818CF8),
            Color(0xFFFB7185),
            Color(0xFF22D3EE),
        )
        return palette[abs(seed.hashCode()) % palette.size]
    }
}
