package com.example

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.drive.DriveClient
import com.example.data.prefs.PreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class KinsfolkApp : Application(), ImageLoaderFactory {
    lateinit var preferencesStore: PreferencesStore
        private set
    lateinit var driveClient: DriveClient
        private set

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(this)
        driveClient = DriveClient()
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

        return ImageLoader.Builder(this)
            .okHttpClient(okHttp)
            .crossfade(true)
            .respectCacheHeaders(false)
            .diskCache(null) // Never persist authenticated Drive thumbnails to unencrypted disk cache
            .build()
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
