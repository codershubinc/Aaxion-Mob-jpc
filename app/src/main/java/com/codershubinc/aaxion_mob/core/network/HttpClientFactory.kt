package com.codershubinc.aaxion_mob.core.network

import android.content.Context
import android.util.Log
import com.codershubinc.aaxion_mob.core.data.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    private const val TAG = "HttpClientFactory"

    @Volatile
    private var appContext: Context? = null

    // Shared connection pool: 10 max idle connections, 5 minutes keep-alive
    val connectionPool: ConnectionPool by lazy {
        ConnectionPool(10, 5, TimeUnit.MINUTES)
    }

    // Shared dispatcher
    val dispatcher: Dispatcher by lazy {
        Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }
    }

    internal var currentTokenProvider: (() -> String?)? = {
        appContext?.let { ctx ->
            try {
                TokenManager.getInstance(ctx).accessTokenState.value
            } catch (_: Throwable) {
                null
            }
        }
    }

    internal var currentRefreshAction: ((String) -> Boolean)? = { serverUri ->
        appContext?.let { ctx ->
            try {
                runBlocking(Dispatchers.IO) {
                    TokenManager.getInstance(ctx).refreshAccessToken(serverUri)
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error executing synchronous token refresh in authenticator", e)
                false
            }
        } ?: false
    }

    fun initialize(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun setTokenProviderForTesting(provider: (() -> String?)?) {
        currentTokenProvider = provider
    }

    fun setRefreshActionForTesting(action: ((String) -> Boolean)?) {
        currentRefreshAction = action
    }

    /**
     * Root client sharing the connection pool and dispatcher.
     */
    val baseClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(connectionPool)
            .dispatcher(dispatcher)
            .build()
    }

    /**
     * Standard JSON/REST API client with auth interceptor, token refresh authenticator, and selective logging.
     * Connect: 15s, Read: 30s, Write: 30s.
     */
    val apiClient: OkHttpClient by lazy {
        baseClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor())
            .authenticator(TokenRefreshAuthenticator())
            .addInterceptor(SelectiveHttpLoggingInterceptor())
            .build()
    }

    /**
     * High-volume upload streaming client with extended timeouts.
     * Connect: 30s, Read: 5m, Write: 5m, CallTimeout: 0ms.
     */
    val uploadClient: OkHttpClient by lazy {
        baseClient.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.MINUTES)
            .readTimeout(5, TimeUnit.MINUTES)
            .callTimeout(0, TimeUnit.MILLISECONDS)
            .addInterceptor(AuthInterceptor())
            .authenticator(TokenRefreshAuthenticator())
            .addInterceptor(SelectiveHttpLoggingInterceptor())
            .build()
    }

    /**
     * Ultra-fast health-check client for latency pings.
     * Connect/Read/Write: 1500ms, CallTimeout: 2000ms, retryOnConnectionFailure: false.
     */
    val pingClient: OkHttpClient by lazy {
        baseClient.newBuilder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(1500, TimeUnit.MILLISECONDS)
            .writeTimeout(1500, TimeUnit.MILLISECONDS)
            .callTimeout(2000, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    @Volatile
    private var cachedMediaCoilClient: OkHttpClient? = null

    /**
     * Specialized OkHttpClient for Coil image/poster/thumbnail loading.
     * Automatically injects Bearer authorization for Aaxion servers while skipping external domains.
     */
    fun getMediaCoilClient(context: Context): OkHttpClient {
        initialize(context)
        return cachedMediaCoilClient ?: synchronized(this) {
            cachedMediaCoilClient ?: baseClient.newBuilder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val host = request.url.host.lowercase()
                    if (AuthInterceptor.isExternalHost(host)) {
                        chain.proceed(request)
                    } else {
                        val token = try {
                            TokenManager.getInstance(context).accessTokenState.value
                        } catch (_: Throwable) {
                            null
                        }
                        val newRequest = if (!token.isNullOrBlank() && request.header("Authorization") == null) {
                            val cleanToken = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                            request.newBuilder()
                                .header("Authorization", cleanToken)
                                .build()
                        } else {
                            request
                        }
                        chain.proceed(newRequest)
                    }
                }
                .build()
                .also { cachedMediaCoilClient = it }
        }
    }
}
