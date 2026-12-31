package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.drive.DriveClient
import com.example.data.drive.DriveIndexCache
import com.example.data.prefs.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class KinsfolkApp : Application(), ImageLoaderFactory {
    lateinit var preferencesStore: PreferencesStore
        private set
    lateinit var driveClient: DriveClient
        private set
    lateinit var driveIndexCache: DriveIndexCache
        private set

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(this)
        driveClient = DriveClient()
        driveIndexCache = DriveIndexCache(this)
        observeNetwork()
    }

    override fun newImageLoader(): ImageLoader {
        // Attach in-memory Google Drive Bearer token only to googleapis.com & googleusercontent.com requests
        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val host = original.url.host.lowercase()
            val token = GoogleDriveAuthManager.getTokenOrNull()
            val shouldAuth = !token.isNullOrBlank() &&
                (host.endsWith("googleapis.com") || host.endsWith("googleusercontent.com"))

            val req: Request = if (shouldAuth) {
                original.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                original
            }
            val response = chain.proceed(req)
            // Retry without Authorization header if lh3 rejects Bearer auth
            if (!response.isSuccessful && shouldAuth && host.endsWith("googleusercontent.com")) {
                response.close()
                chain.proceed(original.newBuilder().removeHeader("Authorization").build())
            } else {
                response
            }
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        val isLowRam = (getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        val thumbCacheDir = File(cacheDir, "thumb_cache")
        val diskCapBytes = if (isLowRam) 32L * 1024 * 1024 else 64L * 1024 * 1024

        return ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(if (isLowRam) 0.14 else 0.22)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(thumbCacheDir)
                    .maxSizeBytes(diskCapBytes)
                    .build()
            }
            .allowRgb565(isLowRam)
            .crossfade(180)
            .respectCacheHeaders(false)
            .build()
    }

    suspend fun getTempCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val thumbDir = File(cacheDir, "thumb_cache")
        val thumbBytes = if (thumbDir.exists()) {
            thumbDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L
        thumbBytes + driveIndexCache.sizeBytes()
    }

    suspend fun clearTempCaches() = withContext(Dispatchers.IO) {
        val loader = Coil.imageLoader(this@KinsfolkApp)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        driveIndexCache.clear()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            Coil.imageLoader(this).memoryCache?.clear()
        }
    }

    private fun observeNetwork() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        _isOnline.value = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(
            request,
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                }

                override fun onLost(network: Network) {
                    val current = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                    _isOnline.value = current?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                }
            }
        )
    }
}
