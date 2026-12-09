package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.apis.AppApi
import com.kingfisheruav.uavbase.apis.AppDownloadApi
import com.kingfisheruav.uavbase.apis.AuthApi
import com.kingfisheruav.uavbase.apis.DeviceInitApi
import com.kingfisheruav.uavbase.apis.HistoryApi
import com.kingfisheruav.uavbase.apis.MediaApi
import com.kingfisheruav.uavbase.apis.ProjectApi
import com.kingfisheruav.uavbase.apis.ProjectDownloadApi
import com.kingfisheruav.uavbase.apis.WaylineApi
import com.kingfisheruav.uavbase.apis.ZkWaylineApi
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.Source
import okio.buffer
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

class ProgressInterceptor(private val progressListener: ProgressListener) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val originalResponse = chain.proceed(chain.request())
        return originalResponse.newBuilder()
            .body(ProgressResponseBody(originalResponse.body!!, progressListener))
            .build()
    }
}

interface ProgressListener {
    fun onProgress(progress: Int)
}

class ProgressResponseBody(
    private val responseBody: ResponseBody,
    private val progressListener: ProgressListener
) : ResponseBody() {

    private var bufferedSource: BufferedSource? = null

    override fun contentType(): MediaType? {
        return responseBody.contentType()
    }

    override fun contentLength(): Long {
        return responseBody.contentLength()
    }

    override fun source(): BufferedSource {
        if (bufferedSource == null) {
            bufferedSource = source(responseBody.source()).buffer()
        }
        return bufferedSource!!
    }

    private fun source(source: Source): Source {
        return object : ForwardingSource(source) {
            var totalBytesRead = 0L
            override fun read(sink: Buffer, byteCount: Long): Long {
                val bytesRead = super.read(sink, byteCount)
                totalBytesRead += if (bytesRead != -1L) bytesRead else 0
                val progress = if(responseBody.contentLength() > 0)
                        (totalBytesRead * 100 / responseBody.contentLength()).toInt()
                    else 0
                progressListener.onProgress(progress)
                return bytesRead
            }
        }
    }
}

val progressListener = object : ProgressListener {
    private var currentProgress: Int = 0

    override fun onProgress(progress: Int) {
        // 在这里处理下载进度更新
        if (progress < 0 || progress == currentProgress) {
            return
        }
        currentProgress = progress
        if (RetrofitClient.progressData != null) {
            RetrofitClient.progressData?.invoke(currentProgress)
        }
    }
}

class CustomLoggingInterceptor : Interceptor {
    private val httpLoggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY // 设置日志级别
    }

    @Throws(IOException::class)
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val response = chain.proceed(request)

        // 检查响应Header
        val contentType = response.header("Content-Type")

        // 假设我们不想打印application/json类型的响应体
        if (request.body is MultipartBody || contentType == null || !contentType.contains("application/json")) {
            return httpLoggingInterceptor.apply{
                level = HttpLoggingInterceptor.Level.HEADERS
            }.intercept(object : Interceptor.Chain {
                override fun request() = request

                @Throws(IOException::class)
                override fun proceed(request: okhttp3.Request): okhttp3.Response {
                    // 直接返回上面已经获取的response
                    return response
                }

                override fun connection() = chain.connection()
                override fun call() = chain.call()
                override fun connectTimeoutMillis() = chain.connectTimeoutMillis()
                override fun readTimeoutMillis() = chain.readTimeoutMillis()
                override fun writeTimeoutMillis() = chain.writeTimeoutMillis()
                override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
                override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
                override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            })
        } else {
            return httpLoggingInterceptor.apply{
                level = HttpLoggingInterceptor.Level.BODY
            }.intercept(object : Interceptor.Chain {
                override fun request() = request

                @Throws(IOException::class)
                override fun proceed(request: okhttp3.Request): okhttp3.Response {
                    // 直接返回上面已经获取的response
                    return response
                }

                override fun connection() = chain.connection()
                override fun call() = chain.call()
                override fun connectTimeoutMillis() = chain.connectTimeoutMillis()
                override fun readTimeoutMillis() = chain.readTimeoutMillis()
                override fun writeTimeoutMillis() = chain.writeTimeoutMillis()
                override fun withConnectTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
                override fun withReadTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
                override fun withWriteTimeout(timeout: Int, unit: java.util.concurrent.TimeUnit) = this
            })
        }
    }
}

// 网络请求客户端
object RetrofitClient {
    // 日志拦截器（判断content-type 只打印json）

//    // 拦截器 生产环境关闭
//    val interceptor = HttpLoggingInterceptor().apply {
//        // 设置日志级别
//        level = HttpLoggingInterceptor.Level.BODY // 可以选择 BASIC、HEADERS、BODY 等级别
//    }

    var progressData:DataProcessor? = null

    private var retrofit: Retrofit? = null
    private var appRetrofit: Retrofit? = null

    private val okHttpClient = OkHttpClient.Builder()
        .addNetworkInterceptor(ProgressInterceptor(progressListener))
        .addInterceptor(CustomLoggingInterceptor())
        .addInterceptor{chain ->
            // 获取原始请求
            val originalRequest = chain.request()

            val originalUrl = originalRequest.url
            val apiPrefix = ConfigConstant.apiPrefix.trimEnd('/')
            val newUrl = originalUrl.newBuilder().apply{
                // Download URLs returned by the cloud already include apiPrefix. Do not prefix them again.
                val alreadyPrefixed = apiPrefix.isNotEmpty() && (
                    originalUrl.encodedPath == apiPrefix ||
                        originalUrl.encodedPath.startsWith("$apiPrefix/")
                    )
                if (!alreadyPrefixed) {
                    encodedPath(apiPrefix + originalUrl.encodedPath)
                }
            }.build()
            // 创建新的请求并继续处理
            val newRequest = originalRequest.newBuilder().url(newUrl).apply {
                if (
                    newUrl.encodedPath.contains("/v1/app/waylines") ||
                    newUrl.encodedPath.contains("/v1/app/app/")
                ) {
                    DeviceAccessTokenStore.authorizationValue()?.let { header("Authorization", it) }
                }
            }.build()
            chain.proceed(newRequest)
        }
        .build()


    init {
        createRetrofit()
    }
    private fun createRetrofit() {
        var url = ConfigConstant.serviceBaseUrl.filterNot { it.isWhitespace() }.replace('／', '/')
        if (url.isBlank()) {
            // No HTTP call may use a local fallback while waiting for MQTT server_config_get.
            url = UNCONFIGURED_BASE_URL
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "http://$url"
        }
        if (!url.endsWith('/')) {
            url += '/'
        }
        retrofit = Retrofit.Builder()
            .baseUrl(url)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    fun updateRetrofit() {
        mAuthApi = null
        mHistoryApi = null
        mAppApi =null
        appRetrofit = null
        mProjectApi = null
        mAppDownloadApi = null
        mWaylineApi = null
        mZkWaylineApi = null
        mMediaApi = null
        mProjectDownloadApi=null
        createRetrofit()
    }

    private var mAuthApi:AuthApi? = null

    private var mHistoryApi:HistoryApi? = null

    private var mAppApi: AppApi? = null

    private var mDeviceInitApi: DeviceInitApi? = null

    private var mAppDownloadApi: AppDownloadApi? = null

    private var mProjectApi: ProjectApi? = null

    private var mProjectDownloadApi: ProjectDownloadApi? = null

    private var mWaylineApi: WaylineApi? = null
    private var mZkWaylineApi: ZkWaylineApi? = null

    private var mMediaApi: MediaApi?= null

    private const val UNCONFIGURED_BASE_URL = "http://127.0.0.1/"

    /**
     * 用户认证、登录service
     */
    fun getAuthApi():AuthApi {
        if (mAuthApi == null) {
            mAuthApi = retrofit!!.create(AuthApi::class.java)
        }
        return mAuthApi!!
    }

    fun getHistoryApi():HistoryApi {
        if (mHistoryApi == null) {
            mHistoryApi = retrofit!!.create(HistoryApi::class.java)
        }
        return mHistoryApi!!
    }

    fun getDeviceInitApi():DeviceInitApi {
        if (mDeviceInitApi == null) {
            mDeviceInitApi = retrofit!!.create(DeviceInitApi::class.java)
        }
        return mDeviceInitApi!!
    }

    fun getAppApi():AppApi {
        if (mAppApi == null) {
            // App-update verification must use the cloud endpoint delivered over MQTT,
            // never the local service_base_url fallback.
            mAppApi = appRetrofit().create(AppApi::class.java)
        }
        return mAppApi!!
    }

    private fun appRetrofit(): Retrofit {
        if (appRetrofit == null) {
            var url = ConfigConstant.cloudApiBaseUrl.filterNot { it.isWhitespace() }.replace('／', '/')
            require(url.isNotBlank()) { "cloud API base URL is unavailable" }
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "http://$url"
            }
            if (!url.endsWith('/')) url += '/'
            appRetrofit = Retrofit.Builder()
                .baseUrl(url)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return appRetrofit!!
    }

    fun getProjectApi():ProjectApi {
        if (mProjectApi == null) {
            mProjectApi = appRetrofit().create(ProjectApi::class.java)
        }
        return mProjectApi!!
    }
    fun getProjectDownloadApi():ProjectDownloadApi {
        if (mProjectDownloadApi == null) {
            mProjectDownloadApi = appRetrofit().create(ProjectDownloadApi::class.java)
        }
        return mProjectDownloadApi!!
    }

    fun getAppDownloadApi():AppDownloadApi {
        if (mAppDownloadApi == null) {
            mAppDownloadApi = appRetrofit().create(AppDownloadApi::class.java)
        }
        return mAppDownloadApi!!
    }

    fun getWaylineApi():WaylineApi {
        if (mWaylineApi == null) {
            mWaylineApi = retrofit!!.create(WaylineApi::class.java)
        }
        return mWaylineApi!!
    }

    fun getZkWaylineApi(): ZkWaylineApi {
        if (mZkWaylineApi == null) mZkWaylineApi = retrofit!!.create(ZkWaylineApi::class.java)
        return mZkWaylineApi!!
    }

    fun getMediaApi():MediaApi {
        if (mMediaApi == null) {
            mMediaApi = retrofit!!.create(MediaApi::class.java)
        }
        return mMediaApi!!
    }


//    /**
//     * 用户认证、登录service
//     */
//    val authApi: AuthApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .addConverterFactory(GsonConverterFactory.create())
//            .build()
//            .create(AuthApi::class.java)
//    }
//
//    val historyApi: HistoryApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .addConverterFactory(GsonConverterFactory.create())
//            .build()
//            .create(HistoryApi::class.java)
//    }
//
//    val appApi: AppApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .addConverterFactory(GsonConverterFactory.create())
//            .build()
//            .create(AppApi::class.java)
//    }
//
//    val appDownloadApi: AppDownloadApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .build()
//            .create(AppDownloadApi::class.java)
//    }
//
//    val waylineApi: WaylineApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .addConverterFactory(GsonConverterFactory.create())
//            .build()
//            .create(WaylineApi::class.java)
//    }
//
//    val mediaApi: MediaApi by lazy {
//        Retrofit.Builder()
//            .baseUrl(ConfigConstant.serviceBaseUrl)
//            .client(okHttpClient)
//            .addConverterFactory(GsonConverterFactory.create())
//            .build()
//            .create(MediaApi::class.java)
//    }

}

typealias DataProcessor = (Int) -> Unit
