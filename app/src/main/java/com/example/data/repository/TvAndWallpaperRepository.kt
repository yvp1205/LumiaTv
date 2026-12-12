package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import android.provider.Settings
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.PluginWallpaperItem
import com.example.data.model.TvInputSource
import com.example.data.model.WallpaperPluginInfo
import com.example.data.model.WifiNetworkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

// Injected from .env (local) or GitHub Actions secret; never committed.
private val UNSPLASH_ACCESS_KEY: String = BuildConfig.UNSPLASH_ACCESS_KEY

class TvAndWallpaperRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val pluginCachePrefs = context.getSharedPreferences("lumina_plugin_cache", Context.MODE_PRIVATE)
    private var activeWifiCallback: ConnectivityManager.NetworkCallback? = null

    suspend fun loadTvInputs(): List<TvInputSource> = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
            ?: return@withContext emptyList()
        val list = runCatching { manager.tvInputList }.getOrDefault(emptyList())

        list.mapNotNull { info: TvInputInfo ->
            // Exclude Google/streaming/virtual TIF apps; physical ports are passthrough hardware inputs
            if (!info.isPassthroughInput) return@mapNotNull null
            val pkg = info.serviceInfo?.packageName.orEmpty().lowercase()
            if (pkg.startsWith("com.google.")) return@mapNotNull null

            val typeLabel = physicalInputTypeLabel(info.type) ?: return@mapNotNull null
            val state = runCatching { manager.getInputState(info.id) }
                .getOrDefault(TvInputManager.INPUT_STATE_DISCONNECTED)
            val isConnected = state == TvInputManager.INPUT_STATE_CONNECTED
            val label = runCatching { info.loadLabel(context)?.toString()?.trim() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: typeLabel

            TvInputSource(
                id = info.id,
                label = label,
                typeLabel = typeLabel,
                isConnected = isConnected,
            )
        }.sortedWith(
            compareByDescending<TvInputSource> { it.isConnected }.thenBy { it.label.lowercase() }
        )
    }

    private fun physicalInputTypeLabel(type: Int): String? = when (type) {
        TvInputInfo.TYPE_HDMI -> "HDMI"
        TvInputInfo.TYPE_TUNER -> "Tuner"
        TvInputInfo.TYPE_COMPOSITE -> "Composite"
        TvInputInfo.TYPE_COMPONENT -> "Component"
        TvInputInfo.TYPE_SVIDEO -> "S-Video"
        TvInputInfo.TYPE_SCART -> "SCART"
        TvInputInfo.TYPE_DVI -> "DVI"
        TvInputInfo.TYPE_VGA -> "VGA"
        TvInputInfo.TYPE_DISPLAY_PORT -> "DisplayPort"
        else -> null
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
            "tv.projectivy.plugin.wallpaperprovider.WALLPAPER_PROVIDER",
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
                    action = action,
                )
            }
        }
        seenPackages.values.toList().sortedBy { it.displayName.lowercase() }
    }

    private data class PluginQueryResult(
        val items: List<PluginWallpaperItem>,
        val diagnostic: String,
    )

    fun getCachedPluginWallpapers(packageName: String): List<PluginWallpaperItem> {
        val raw = pluginCachePrefs.getString("items_$packageName", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri", "").trim()
                    if (uri.isNotEmpty()) {
                        add(PluginWallpaperItem(uri = uri, isVideo = obj.optBoolean("isVideo", false)))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCachedPluginWallpapers(packageName: String, items: List<PluginWallpaperItem>) {
        if (items.isEmpty()) return
        val arr = JSONArray()
        items.take(40).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("uri", item.uri)
                    put("isVideo", item.isVideo)
                }
            )
        }
        pluginCachePrefs.edit().putString("items_$packageName", arr.toString()).apply()
    }

    suspend fun fetchPluginWallpapers(plugin: WallpaperPluginInfo): Result<List<PluginWallpaperItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val queryResult = withTimeoutOrNull(5_000L) {
                    bindAndQueryPlugin(plugin)
                } ?: throw IllegalStateException("Timed out connecting to ${plugin.displayName}")

                if (queryResult.items.isEmpty()) {
                    throw IllegalStateException(
                        "No wallpapers returned by ${plugin.displayName} (${queryResult.diagnostic}). Open Plugin Settings to configure sources."
                    )
                }
                saveCachedPluginWallpapers(plugin.packageName, queryResult.items)
                queryResult.items
            }
        }

    private suspend fun bindAndQueryPlugin(plugin: WallpaperPluginInfo): PluginQueryResult {
        val actionsToTry = listOf(
            plugin.action,
            "tv.projectivy.plugin.WALLPAPER_PROVIDER",
            "tv.projectivy.plugin.wallpaper.WALLPAPER_PROVIDER",
            null,
        ).distinct()

        var lastDiag = "bindNotStarted"
        for (action in actionsToTry) {
            val result = bindOnceWithAction(plugin, action)
            if (result.items.isNotEmpty()) return result
            lastDiag = result.diagnostic
            // If service connected and transacted, no need to retry different intent actions
            if (lastDiag.startsWith("tx:")) break
        }
        return PluginQueryResult(emptyList(), lastDiag)
    }

    private suspend fun bindOnceWithAction(
        plugin: WallpaperPluginInfo,
        action: String?,
    ): PluginQueryResult = suspendCancellableCoroutine { cont ->
        var connection: ServiceConnection? = null
        var isBound = false

        fun safeUnbind() {
            if (isBound && connection != null) {
                isBound = false
                runCatching { context.unbindService(connection!!) }
            }
        }

        cont.invokeOnCancellation { safeUnbind() }

        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val result = if (service != null) {
                    runCatching { queryBinderForWallpapers(service, plugin.packageName) }
                        .getOrElse { PluginQueryResult(emptyList(), "txErr=${it.javaClass.simpleName}") }
                } else {
                    PluginQueryResult(emptyList(), "nullBinder")
                }
                safeUnbind()
                if (cont.isActive) cont.resume(result)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (cont.isActive) cont.resume(PluginQueryResult(emptyList(), "serviceDisconnected"))
            }

            override fun onBindingDied(name: ComponentName?) {
                safeUnbind()
                if (cont.isActive) cont.resume(PluginQueryResult(emptyList(), "bindingDied"))
            }

            override fun onNullBinding(name: ComponentName?) {
                safeUnbind()
                if (cont.isActive) cont.resume(PluginQueryResult(emptyList(), "nullBinding:${action ?: "noAction"}"))
            }
        }

        val intent = Intent().apply {
            if (action != null) this.action = action
            component = ComponentName(plugin.packageName, plugin.serviceName)
        }

        isBound = runCatching {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)

        if (!isBound && cont.isActive) {
            cont.resume(PluginQueryResult(emptyList(), "bindReturnedFalse:${action ?: "noAction"}"))
        }
    }

    private enum class EventParcelMode(val id: String) {
        EVENT_TYPE_1("int1"),
        EVENT_TYPE_0("int0"),
        NULL_EVENT("null"),
        TAG_TIME_ELAPSED_CAMEL("strTimeElapsed"),
        TAG_TIME_ELAPSED_ENUM("strTIME_ELAPSED"),
        TAG_FQCN_EVENT("strFqcn"),
        EVENT_TYPE_1_EXTRA_0("int1_0"),
        EVENT_TYPE_2("int2"),
        EVENT_TYPE_16("int16"),
        NO_ARGS("noArgs"),
    }

    private fun queryBinderForWallpapers(binder: IBinder, pluginPackage: String): PluginQueryResult {
        val descriptor = runCatching { binder.interfaceDescriptor }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "tv.projectivy.plugin.wallpaperprovider.api.IWallpaperProviderService"

        // Try cached winning protocol first so Aerial Views returns in 1 single IPC transaction
        val cachedDesc = pluginCachePrefs.getString("proto_desc_$pluginPackage", null)
        val cachedTx = pluginCachePrefs.getInt("proto_tx_$pluginPackage", -1)
        val cachedModeId = pluginCachePrefs.getString("proto_mode_$pluginPackage", null)
        val cachedMode = EventParcelMode.entries.firstOrNull { it.id == cachedModeId }
        if (cachedDesc != null && cachedTx > 0 && cachedMode != null) {
            val fastHit = transactGetWallpapers(
                binder = binder,
                descriptor = cachedDesc,
                txCode = cachedTx,
                mode = cachedMode,
                pluginPackage = pluginPackage,
            )
            if (fastHit.items.isNotEmpty()) {
                return fastHit
            }
        }

        val descriptors = listOf(
            descriptor,
            "tv.projectivy.plugin.wallpaperprovider.api.IWallpaperProviderService",
            "tv.projectivy.plugin.wallpaper_provider.interfaces.IWallpaperProviderService",
        ).distinct()

        val txCodes = listOf(
            IBinder.FIRST_CALL_TRANSACTION,
            IBinder.FIRST_CALL_TRANSACTION + 1,
            IBinder.FIRST_CALL_TRANSACTION + 2,
        )

        val diagParts = mutableListOf<String>()

        for (desc in descriptors) {
            for (txCode in txCodes) {
                for (mode in EventParcelMode.entries) {
                    val outcome = transactGetWallpapers(
                        binder = binder,
                        descriptor = desc,
                        txCode = txCode,
                        mode = mode,
                        pluginPackage = pluginPackage,
                    )
                    if (outcome.items.isNotEmpty()) {
                        pluginCachePrefs.edit()
                            .putString("proto_desc_$pluginPackage", desc)
                            .putInt("proto_tx_$pluginPackage", txCode)
                            .putString("proto_mode_$pluginPackage", mode.id)
                            .apply()
                        return outcome
                    }
                    if (diagParts.size < 4) {
                        diagParts.add(outcome.diagnostic)
                    }
                }
            }
            // If primary interfaceDescriptor connected cleanly, don't loop redundant descriptors
            if (desc == descriptor) break
        }

        return PluginQueryResult(
            items = emptyList(),
            diagnostic = "tx:desc=${descriptor.substringAfterLast('.')} ${diagParts.joinToString(",")}",
        )
    }

    private fun transactGetWallpapers(
        binder: IBinder,
        descriptor: String,
        txCode: Int,
        mode: EventParcelMode,
        pluginPackage: String,
    ): PluginQueryResult {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(descriptor)
            when (mode) {
                EventParcelMode.EVENT_TYPE_1 -> {
                    data.writeInt(1)
                    data.writeInt(1)
                }
                EventParcelMode.EVENT_TYPE_0 -> {
                    data.writeInt(1)
                    data.writeInt(0)
                }
                EventParcelMode.NULL_EVENT -> {
                    data.writeInt(0)
                }
                EventParcelMode.TAG_TIME_ELAPSED_CAMEL -> {
                    data.writeInt(1)
                    data.writeString("TimeElapsed")
                }
                EventParcelMode.TAG_TIME_ELAPSED_ENUM -> {
                    data.writeInt(1)
                    data.writeString("TIME_ELAPSED")
                }
                EventParcelMode.TAG_FQCN_EVENT -> {
                    data.writeInt(1)
                    data.writeString("tv.projectivy.plugin.wallpaperprovider.api.Event\$TimeElapsed")
                }
                EventParcelMode.EVENT_TYPE_1_EXTRA_0 -> {
                    data.writeInt(1)
                    data.writeInt(1)
                    data.writeInt(0)
                }
                EventParcelMode.EVENT_TYPE_2 -> {
                    data.writeInt(1)
                    data.writeInt(2)
                }
                EventParcelMode.EVENT_TYPE_16 -> {
                    data.writeInt(1)
                    data.writeInt(16)
                }
                EventParcelMode.NO_ARGS -> Unit
            }

            val ok = binder.transact(txCode, data, reply, 0)
            if (!ok) {
                return PluginQueryResult(emptyList(), "c$txCode/${mode.id}=!ok")
            }

            val exceptionErr = runCatching {
                reply.readException()
                null
            }.getOrElse { it.javaClass.simpleName }

            if (exceptionErr != null) {
                return PluginQueryResult(emptyList(), "c$txCode/${mode.id}=$exceptionErr")
            }

            val marshalled = reply.marshall()
            val uris = extractUrisFromParcelBytes(marshalled)
            if (uris.isEmpty()) {
                return PluginQueryResult(emptyList(), "c$txCode/${mode.id}=0uris(${marshalled.size}B)")
            }

            val items = uris.map { rawUri ->
                val normalized = if (rawUri.startsWith("/")) "file://$rawUri" else rawUri
                PluginWallpaperItem(
                    uri = normalized,
                    isVideo = isVideoUri(normalized, pluginPackage),
                )
            }
            PluginQueryResult(items, "ok")
        } catch (t: Throwable) {
            PluginQueryResult(emptyList(), "c$txCode/${mode.id}=${t.javaClass.simpleName}")
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun extractUrisFromParcelBytes(bytes: ByteArray): List<String> {
        if (bytes.size < 12) return emptyList()
        val found = linkedSetOf<String>()
        val prefixes = listOf(
            "https://",
            "http://",
            "content://",
            "file://",
            "android.resource://",
            "smb://",
            "dav://",
            "rtsp://",
            "/storage/",
            "/sdcard/",
            "/mnt/",
        )

        // Pass 1: Scan UTF-16LE across all byte offsets (standard Parcel.writeString)
        var i = 0
        while (i <= bytes.size - 12) {
            var matched = false
            for (prefix in prefixes) {
                if (matchesUtf16LePrefix(bytes, i, prefix)) {
                    val uri = readUtf16LeString(bytes, i)
                    if (uri.length > prefix.length + 1) {
                        found.add(uri)
                        i += uri.length * 2
                        matched = true
                    }
                    break
                }
            }
            if (!matched) i++
        }

        // Pass 2: Scan UTF-8 if nothing found in UTF-16LE (Parcel.writeString8 / JSON string)
        if (found.isEmpty()) {
            var k = 0
            while (k <= bytes.size - 8) {
                var matched = false
                for (prefix in prefixes) {
                    if (matchesUtf8Prefix(bytes, k, prefix)) {
                        val uri = readUtf8String(bytes, k)
                        if (uri.length > prefix.length + 1) {
                            found.add(uri)
                            k += uri.length
                            matched = true
                        }
                        break
                    }
                }
                if (!matched) k++
            }
        }
        return found.toList()
    }

    private fun matchesUtf16LePrefix(bytes: ByteArray, offset: Int, prefix: String): Boolean {
        if (offset + prefix.length * 2 > bytes.size) return false
        for (idx in prefix.indices) {
            val lo = bytes[offset + idx * 2].toInt() and 0xFF
            val hi = bytes[offset + idx * 2 + 1].toInt() and 0xFF
            if (hi != 0 || lo != prefix[idx].code) return false
        }
        return true
    }

    private fun readUtf16LeString(bytes: ByteArray, startOffset: Int): String {
        val sb = StringBuilder()
        var pos = startOffset
        while (pos + 1 < bytes.size) {
            val lo = bytes[pos].toInt() and 0xFF
            val hi = bytes[pos + 1].toInt() and 0xFF
            val ch = (hi shl 8) or lo
            if (ch == 0 || ch < 0x20 || ch == 0xFFFF || sb.length > 1024) break
            sb.append(ch.toChar())
            pos += 2
        }
        return sb.toString().trim()
    }

    private fun matchesUtf8Prefix(bytes: ByteArray, offset: Int, prefix: String): Boolean {
        if (offset + prefix.length > bytes.size) return false
        for (idx in prefix.indices) {
            if ((bytes[offset + idx].toInt() and 0xFF) != prefix[idx].code) return false
        }
        return true
    }

    private fun readUtf8String(bytes: ByteArray, startOffset: Int): String {
        val sb = StringBuilder()
        var pos = startOffset
        while (pos < bytes.size) {
            val b = bytes[pos].toInt() and 0xFF
            if (b == 0 || b < 0x20 || b == 0x22 || b == 0x27 || b > 0x7E || sb.length > 1024) break
            sb.append(b.toChar())
            pos++
        }
        return sb.toString().trim()
    }

    private fun isVideoUri(uri: String, pluginPackage: String): Boolean {
        val lower = uri.lowercase()
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (pathOnly.endsWith(".jpg") || pathOnly.endsWith(".jpeg") ||
            pathOnly.endsWith(".png") || pathOnly.endsWith(".webp") ||
            pathOnly.endsWith(".gif") || pathOnly.endsWith(".bmp") ||
            pathOnly.endsWith(".avif")
        ) {
            return false
        }
        if (pathOnly.endsWith(".mp4") || pathOnly.endsWith(".mov") ||
            pathOnly.endsWith(".m4v") || pathOnly.endsWith(".webm") ||
            pathOnly.endsWith(".mkv") || pathOnly.endsWith(".m3u8") ||
            lower.contains("video")
        ) {
            return true
        }
        val pkgLower = pluginPackage.lowercase()
        return pkgLower.contains("aerial") || pkgLower.contains("overflight")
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

    fun hasWifiScanPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val nearbyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES,
            ) == PackageManager.PERMISSION_GRANTED
            return fineGranted || nearbyGranted
        }
        return fineGranted
    }

    @SuppressLint("MissingPermission")
    fun getCurrentWifiSsid(): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val activeNet = cm.activeNetwork
            val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
            val wifiInfo = caps?.transportInfo as? WifiInfo
            val cleaned = cleanSsid(wifiInfo?.ssid)
            if (cleaned != null) return cleaned
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null
        @Suppress("DEPRECATION")
        return cleanSsid(runCatching { wifiManager.connectionInfo?.ssid }.getOrNull())
    }

    @SuppressLint("MissingPermission")
    suspend fun scanWifiNetworks(): List<WifiNetworkItem> = withContext(Dispatchers.IO) {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return@withContext emptyList()

        if (!wifiManager.isWifiEnabled) {
            runCatching {
                @Suppress("DEPRECATION")
                wifiManager.isWifiEnabled = true
            }
        }

        if (hasWifiScanPermission()) {
            @Suppress("DEPRECATION")
            runCatching { wifiManager.startScan() }
            delay(650L)
        }

        val results = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        val currentSsid = getCurrentWifiSsid()
        val bestBySsid = linkedMapOf<String, WifiNetworkItem>()

        for (sr in results) {
            @Suppress("DEPRECATION")
            val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()
            } else {
                sr.SSID
            }
            val ssid = cleanSsid(rawSsid) ?: continue
            val caps = sr.capabilities.orEmpty().uppercase()
            val isSecured = caps.contains("WPA") || caps.contains("WEP") ||
                caps.contains("PSK") || caps.contains("EAP") || caps.contains("SAE")
            val item = WifiNetworkItem(
                ssid = ssid,
                bssid = sr.BSSID.orEmpty(),
                levelDbm = sr.level,
                isSecured = isSecured,
                isConnected = ssid == currentSsid,
            )
            val existing = bestBySsid[ssid]
            if (existing == null || item.levelDbm > existing.levelDbm) {
                bestBySsid[ssid] = item
            }
        }

        bestBySsid.values.sortedWith(
            compareByDescending<WifiNetworkItem> { it.isConnected }.thenByDescending { it.levelDbm }
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun connectToWifi(
        ssid: String,
        password: String?,
        isSecured: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: throw IllegalStateException("Wi-Fi service unavailable on this device")

            if (isSecured && password.isNullOrEmpty()) {
                throw IllegalArgumentException("Password is required for $ssid")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Register network suggestion for persistent system Wi-Fi access
                val suggestionBuilder = WifiNetworkSuggestion.Builder().setSsid(ssid)
                if (isSecured && !password.isNullOrEmpty()) {
                    suggestionBuilder.setWpa2Passphrase(password)
                }
                val suggestionStatus = runCatching {
                    wifiManager.addNetworkSuggestions(listOf(suggestionBuilder.build()))
                }.getOrDefault(-1)

                // Request immediate connection via WifiNetworkSpecifier
                val specifierBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)
                if (isSecured && !password.isNullOrEmpty()) {
                    specifierBuilder.setWpa2Passphrase(password)
                }

                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                if (cm != null) {
                    activeWifiCallback?.let { prev -> runCatching { cm.unregisterNetworkCallback(prev) } }
                    val request = NetworkRequest.Builder()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                        .setNetworkSpecifier(specifierBuilder.build())
                        .build()

                    val connected = withTimeoutOrNull(8_000L) {
                        suspendCancellableCoroutine { cont ->
                            val callback = object : ConnectivityManager.NetworkCallback() {
                                override fun onAvailable(network: Network) {
                                    if (cont.isActive) cont.resume(true)
                                }

                                override fun onUnavailable() {
                                    if (cont.isActive) cont.resume(false)
                                }
                            }
                            activeWifiCallback = callback
                            runCatching { cm.requestNetwork(request, callback) }
                                .onFailure { if (cont.isActive) cont.resume(false) }
                        }
                    } ?: false

                    if (connected) {
                        return@runCatching "Connected to $ssid"
                    }
                }

                if (suggestionStatus == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
                    return@runCatching "Saved $ssid to Wi-Fi suggestions. Confirm in system prompt if shown."
                }
                throw IllegalStateException("Could not connect directly to $ssid. Try System Wi-Fi Settings.")
            } else {
                @Suppress("DEPRECATION")
                val config = WifiConfiguration().apply {
                    SSID = "\"$ssid\""
                    if (isSecured && !password.isNullOrEmpty()) {
                        preSharedKey = "\"$password\""
                    } else {
                        allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE)
                    }
                }
                @Suppress("DEPRECATION")
                val netId = wifiManager.addNetwork(config)
                if (netId == -1) {
                    throw IllegalStateException("Failed to save Wi-Fi configuration for $ssid")
                }
                @Suppress("DEPRECATION")
                wifiManager.disconnect()
                @Suppress("DEPRECATION")
                wifiManager.enableNetwork(netId, true)
                @Suppress("DEPRECATION")
                wifiManager.reconnect()
                "Connecting to $ssid…"
            }
        }
    }

    fun openWifiSettingsPanel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panelIntent = Intent(Settings.Panel.ACTION_WIFI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(panelIntent); true }.getOrDefault(false)) {
                return
            }
        }
        val fallback = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    private fun cleanSsid(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim().removePrefix("\"").removeSuffix("\"")
        if (trimmed.isBlank() || trimmed.equals("<unknown ssid>", ignoreCase = true) || trimmed == "0x") {
            return null
        }
        return trimmed
    }

    suspend fun copyPickedImageToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = File(context.filesDir, "custom_wallpaper_${System.currentTimeMillis()}.jpg")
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

    suspend fun fetchUnsplashWallpaperUrl(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val terms = listOf("landscape", "mountain", "sea", "sunset", "beach", "aerial")
            val api = "https://api.unsplash.com/photos/random?query=${terms.random()}" +
                "&orientation=landscape&client_id=$UNSPLASH_ACCESS_KEY"
            val conn = (URL(api).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            val json = try {
                val code = conn.responseCode
                require(code in 200..299) { "Unsplash HTTP $code" }
                JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            } finally {
                conn.disconnect()
            }
            val raw = json.getJSONObject("urls").getString("raw")
            "$raw&w=1920&h=1080&fit=crop&fm=jpg&q=80"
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
