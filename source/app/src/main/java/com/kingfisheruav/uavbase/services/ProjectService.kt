package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.FileUploadProgressConverters
import com.kingfisheruav.uavbase.db.entity.ProjectUpdateDO
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.ProjectCheckResp
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import javax.inject.Inject

class ProjectService @Inject constructor(
    private val uavDatabase: UavDatabase,
    private val serverConfigCoordinator: ServerConfigCoordinator,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator
) {
    /**
     * 检查更新
     */
    suspend fun checkUpdate(projectKey:String, projectVersion:String,payloadSerialNum:String) :ApiCommonResponse<ProjectCheckResp?> = withContext(Dispatchers.IO) {
        if (!serverConfigCoordinator.awaitValidHttpConfig()) {
            AppLog.w(TAG, "project update check skipped: cloud HTTP config unavailable")
            return@withContext ApiCommonResponse(false, null, errorMsg = "云端服务配置尚未获取，请稍后重试")
        }
        if (!deviceAccessTokenCoordinator.ensureValidToken()) {
            AppLog.w(TAG, "project update check skipped: device access token unavailable")
            return@withContext ApiCommonResponse(false, null, errorMsg = "设备访问令牌尚未获取，请稍后重试")
        }
        val requestObj = RequestFactory.projectCheckReq(projectKey = projectKey, projectVersion = projectVersion, payloadSerialNum = payloadSerialNum)
            ?: return@withContext ApiCommonResponse(false, null, errorMsg = "请求数据为空")
        try {
            authorizedRequest { RetrofitClient.getProjectApi().projectCheck(requestObj) }
        } catch (e: Exception) {
            // 处理异常情况
            ApiCommonResponse(false, null, errorMsg = if (e.message == null) "发生异常" else e.message!!)
        }
    }

    /** Matches the wayline request token lifecycle, including one refresh after HTTP 401. */
    private suspend fun authorizedRequest(
        request: suspend () -> ApiCommonResponse<ProjectCheckResp?>
    ): ApiCommonResponse<ProjectCheckResp?> {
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
        const val TAG = "ProjectService"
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

    /**
     * 工程下载完成后，将初始化进度保存到数据库
     */
    suspend fun saveInitProject(projectUploadDO: ProjectUpdateDO) {
        uavDatabase.projectUpdateDao().deleteVersion(projectUploadDO.projectKey!!,
            projectUploadDO.projectVersion!!)
        uavDatabase.projectUpdateDao().saveVersion(projectUploadDO)
    }

    suspend fun getVersion(projectKey: String, projectVersion: String): ProjectUpdateDO? {
        return uavDatabase.projectUpdateDao().getVersion(projectKey, projectVersion)
    }

    suspend fun removeVersion(projectKey: String, projectVersion: String){
        uavDatabase.projectUpdateDao().deleteVersion(projectKey,
            projectVersion)
    }

    suspend fun removeAllVersion(projectKey: String) {
        uavDatabase.projectUpdateDao().removeAllVersion(projectKey)
    }

    suspend fun updateProgress(projectUploadDO: ProjectUpdateDO) {

        FileUploadProgressConverters().fromOffsetData(projectUploadDO.uploadProgress)?.let{
            uavDatabase.projectUpdateDao().updateProgress(projectUploadDO.id!!, it)
        }
    }
}
