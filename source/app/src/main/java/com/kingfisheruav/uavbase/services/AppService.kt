package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.AppCheckResp
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import javax.inject.Inject

class AppService @Inject constructor(
    private val serverConfigCoordinator: ServerConfigCoordinator,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator
) {
    /**
     * 检查更新
     */
    suspend fun checkUpdate() :ApiCommonResponse<AppCheckResp?> = withContext(Dispatchers.IO) {
        if (!serverConfigCoordinator.awaitValidHttpConfig()) {
            AppLog.w(TAG, "app update check skipped: cloud HTTP config unavailable")
            return@withContext ApiCommonResponse(false, null, errorMsg = "云端服务配置尚未获取，请稍后重试")
        }
        if (!deviceAccessTokenCoordinator.ensureValidToken()) {
            AppLog.w(TAG, "app update check skipped: device access token unavailable")
            return@withContext ApiCommonResponse(false, null, errorMsg = "设备访问令牌尚未获取，请稍后重试")
        }
        val requestObj = RequestFactory.appCheckReq()
            ?: return@withContext ApiCommonResponse(false, null, errorMsg = "请求数据为空")
        try {
            authorizedRequest { RetrofitClient.getAppApi().appCheck(requestObj) }
        } catch (e: Exception) {
            // 处理异常情况
            ApiCommonResponse(false, null, errorMsg = if (e.message == null) "发生异常" else e.message!!)
        }
    }

    /** Matches the wayline request token lifecycle, including one refresh after HTTP 401. */
    private suspend fun authorizedRequest(
        request: suspend () -> ApiCommonResponse<AppCheckResp?>
    ): ApiCommonResponse<AppCheckResp?> {
        return try {
            val response = request()
            if (response.code == "401" && deviceAccessTokenCoordinator.ensureValidToken(forceRefresh = true)) {
                request()
            } else {
                response
            }
        } catch (error: HttpException) {
            if (error.code() == 401 && deviceAccessTokenCoordinator.ensureValidToken(forceRefresh = true)) {
                request()
            } else {
                throw error
            }
        }
    }

    private companion object {
        const val TAG = "AppService"
    }

//    /**
//     * 文件下载
//     */
//    fun appGet(fileUrl:String, filePath:String, context:Context) {
//        val call = RetrofitClient.appApi.appGet(fileUrl)
//        call.enqueue(object : Callback<ResponseBody> {
//            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
//                if (response.isSuccessful) {
//                    // 使用协程来异步保存文件，避免阻塞UI线程
//                    CoroutineScope(Dispatchers.IO).launch {
//                        response.body()?.let { responseBody ->
//                            try {
//                                val file = File(filePath)
//                                file.outputStream().use { fileOutputStream ->
//                                    responseBody.byteStream().use { inputStream ->
//                                        inputStream.copyTo(fileOutputStream)
//                                    }
//                                }
//                                // 文件下载完成，可以在这里进行安装操作
//                                // 注意：安装APK的操作需要在主线程中执行
//                                CoroutineScope(Dispatchers.Main).launch {
//                                    installApk(file, context)
//                                }
//                            } catch (e: IOException) {
//                                e.printStackTrace()
//                                // 处理错误
//                            }
//                        }
//                    }
//                } else {
//                    // 处理错误
//                }
//            }
//
//            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
//                // 处理错误
//            }
//        })
//    }
//
//
//    fun installApk(file: File, context: Context) {
//        val intent = Intent(Intent.ACTION_VIEW).apply {
//            val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
//                FileProvider.getUriForFile(context, "${context.applicationContext.packageName}.provider", file)
//            } else {
//                Uri.fromFile(file)
//            }
//            setDataAndType(uri, "application/vnd.android.package-archive")
//            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
//        }
//        context.startActivity(intent)
//    }
}
