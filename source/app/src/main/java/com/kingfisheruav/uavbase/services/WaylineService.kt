package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.WaylineDO
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.models.request.WaylineListRequest
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.ZkWaylineDetail
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

class WaylineService @Inject constructor(
    private val uavDatabase: UavDatabase,
    private val serverConfigCoordinator: ServerConfigCoordinator,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator
) {

    /**
     * 云端航线列表查询
     */
    suspend fun waylineList(
        waylineListRequest: WaylineListRequest,
        routeName: String? = null
    ): ApiCommonResponse<List<WaylineDTO>> {
        if (!serverConfigCoordinator.hasValidHttpConfig()) {
            AppLog.w(TAG, "cloud wayline list skipped: HTTP config unavailable")
            return ApiCommonResponse(false, null, errorMsg = "云端服务配置尚未获取，请稍后重试")
        }
        AppLog.i(
            TAG,
            "request cloud wayline list baseUrl=${ConfigConstant.serviceBaseUrl} " +
                "apiPrefix=${ConfigConstant.apiPrefix} pageNo=${waylineListRequest.pageNum}"
        )
        val response = try {
            authorizedRequestWithConfigRefresh {
                RetrofitClient.getZkWaylineApi().list(
                    pageNo = waylineListRequest.pageNum.coerceAtLeast(1),
                    pageSize = waylineListRequest.pageSize.coerceIn(1, 100),
                    routeName = routeName?.takeIf { it.isNotBlank() }
                )
            }
        } catch (error: IOException) {
            AppLog.w(TAG, "cloud wayline list connection failed: ${error.message}")
            return ApiCommonResponse(false, null, errorMsg = "无法连接云航线服务，请检查服务地址和网络")
        } ?: return ApiCommonResponse(false, null, errorMsg = "设备访问 Token 获取失败")
        if (!response.isSuccessful) {
            AppLog.w(TAG, "cloud wayline list failed httpCode=${response.code()}")
            return ApiCommonResponse(false, null, errorMsg = httpErrorMessage(response.code()))
        }
        val page = response.body()?.data ?: return ApiCommonResponse(false, null, errorMsg = "航线列表响应为空")
        AppLog.i(TAG, "cloud wayline list succeeded count=${page.dataList.size} total=${page.total}")
        return ApiCommonResponse(true, page.dataList.map { it.toWaylineDTO() }, message = response.body()?.message.orEmpty())
    }

    /**
     * 航线删除
     */
    suspend fun waylineDelete(waylineId: String): ApiCommonResponse<Any> {
        return ApiCommonResponse(false, null, errorMsg = "云端航线仅支持读取，未开放删除接口")
    }

    suspend fun waylineLocalDelete(waylineId: String): ApiCommonResponse<Any> {
            // 删除本地航线数据（如果有的话）
            uavDatabase.waylineDao().deleteWayline(waylineId)
            return ApiCommonResponse(true, null, message = "航线已删除")
    }

    suspend fun waylineLocalList(waylineListRequest: WaylineListRequest): ApiCommonResponse<List<WaylineDTO>> {
        val page = (waylineListRequest.pageNum - 1).coerceAtLeast(0)
        val rows = uavDatabase.waylineDao().waylineList(page, waylineListRequest.pageSize)
        return ApiCommonResponse(true, rows.map { it.toWaylineDTO() })
    }

    fun observeLocalWaylines(limit: Int) = uavDatabase.waylineDao().observeLocalWaylines(limit)
        .map { rows -> rows.map { it.toWaylineDTO() } }

        /**
     * 从本地数据库查询航线对象
     */
    suspend fun waylineInDB(waylineId: String): WaylineDTO? {
        return uavDatabase.waylineDao().getWayline(waylineId)?.toWaylineDTO()
    }

    private fun WaylineDO.toWaylineDTO() = WaylineDTO(
        waylineID = waylineID, waylineName = waylineName, waylineType = waylineType,
        uavType = uavType, payloadType = payloadType, objectKey = objectKey,
        createTime = createTime, updateTime = updateTime, favorited = favorited,
        localFile = localFile, waylineHighMode = waylineHighMode, waylineSource = waylineSource ?: 1
    )

    suspend fun countWaylineName(waylineName:String): Int {
        return uavDatabase.waylineDao().countWaylineName(waylineName)
    }

    suspend fun countWaylineName(waylineName:String, waylineId: String): Int {
        return uavDatabase.waylineDao().countWaylineName(waylineName, waylineId)
    }

    /**
     * 保存数据到数据库
     */
    suspend fun waylineSaveDB(waylineDTO:WaylineDTO): Boolean {
        val waylineDO = WaylineDO(
            waylineID = waylineDTO.waylineID,
            waylineName = waylineDTO.waylineName,
            waylineType = waylineDTO.waylineType,
            uavType = waylineDTO.uavType,
            payloadType = waylineDTO.payloadType,
            objectKey = waylineDTO.objectKey,
            createTime = waylineDTO.createTime,
            updateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
            favorited = waylineDTO.favorited,
            localFile = waylineDTO.localFile,
            waylineHighMode = waylineDTO.waylineHighMode,
            waylineSource = waylineDTO.waylineSource ?: 1
        )
        val existingWayline = uavDatabase.waylineDao().getWayline(waylineDTO.waylineID)
        if (existingWayline == null) {
            uavDatabase.waylineDao().saveWayline(waylineDO)
        } else {
            uavDatabase.waylineDao().updateWayline(waylineDO.copy(id = existingWayline.id))
        }
        return true
    }

    /**
     * 更新航线数据到数据库
     */
    suspend fun waylineUpdateDB(waylineId: String, waylineName: String, waylineHighMode:String?):Boolean {
        val waylineDO = uavDatabase.waylineDao().getWayline(waylineId)
        if (waylineDO == null) {
            return false
        }
        waylineDO.waylineName = waylineName
        waylineDO.waylineHighMode = waylineHighMode
        waylineDO.updateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        uavDatabase.waylineDao().updateWayline(waylineDO)
        return true
    }

    /**
     * 从云端下载航线文件数据
     */
    suspend fun getWaylineFile(waylineId: String, saveFile: File): String? {
        if (!serverConfigCoordinator.hasValidHttpConfig()) {
            AppLog.w("downloadWayline", "skip download until cloud server config is available")
            return null
        }
        val detail = waylineDetail(waylineId).data ?: return null
        val expectedMd5 = detail.routeMd5 ?: return null
        val response = try {
            authorizedFileRequestWithConfigRefresh { RetrofitClient.getZkWaylineApi().file(waylineId).execute() }
        } catch (error: IOException) {
            AppLog.w("downloadWayline", "wayline download connection failed: ${error.message}")
            return null
        } ?: return null
        if (!response.isSuccessful || response.body() == null) {
            AppLog.w("downloadWayline", "download failed code=${response.code()}")
            return null
        }
        return withContext(Dispatchers.IO) {
            val tempFile = File(saveFile.parentFile, "${saveFile.name}.download")
            runCatching {
                val digest = MessageDigest.getInstance("MD5")
                response.body()!!.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                    }
                }
                val actualMd5 = digest.digest().joinToString("") { "%02x".format(it) }
                require(actualMd5.equals(expectedMd5, ignoreCase = true)) { "KMZ MD5 mismatch" }
                if (saveFile.exists()) saveFile.delete()
                require(tempFile.renameTo(saveFile)) { "unable to save KMZ" }
                saveFile.absolutePath
            }.onFailure {
                tempFile.delete()
                AppLog.e("downloadWayline", "wayline download failed: ${it.message}")
            }.getOrNull()
        }
    }

    suspend fun waylineDetail(routeCode: String): ApiCommonResponse<WaylineDTO> {
        if (!serverConfigCoordinator.hasValidHttpConfig()) return ApiCommonResponse(false, null, errorMsg = "云端服务配置尚未获取，请稍后重试")
        val response = try {
            authorizedRequestWithConfigRefresh { RetrofitClient.getZkWaylineApi().detail(routeCode) }
        } catch (error: IOException) {
            AppLog.w(TAG, "cloud wayline detail connection failed: ${error.message}")
            return ApiCommonResponse(false, null, errorMsg = "无法连接云航线服务，请检查服务地址和网络")
        } ?: return ApiCommonResponse(false, null, errorMsg = "设备访问 Token 获取失败")
        if (!response.isSuccessful) return ApiCommonResponse(false, null, errorMsg = httpErrorMessage(response.code()))
        return response.body()?.data?.let { ApiCommonResponse(true, it.toWaylineDTO()) }
            ?: ApiCommonResponse(false, null, errorMsg = "航线详情响应为空")
    }

    private suspend fun <T> authorizedRequest(request: suspend () -> retrofit2.Response<T>): retrofit2.Response<T>? {
        if (!deviceAccessTokenCoordinator.ensureValidToken()) return null
        var response = request()
        if (response.code() == 401 && deviceAccessTokenCoordinator.ensureValidToken(forceRefresh = true)) response = request()
        return response
    }

    private suspend fun <T> authorizedRequestWithConfigRefresh(
        request: suspend () -> retrofit2.Response<T>
    ): retrofit2.Response<T>? = try {
        authorizedRequest(request)
    } catch (error: ConnectException) {
        AppLog.w(TAG, "HTTP connection refused; refresh server config before retry: ${error.message}")
        if (!serverConfigCoordinator.refreshAfterHttpConnectionRefused()) throw error
        authorizedRequest(request)
    }

    private suspend fun authorizedFileRequest(request: () -> retrofit2.Response<okhttp3.ResponseBody>): retrofit2.Response<okhttp3.ResponseBody>? {
        if (!deviceAccessTokenCoordinator.ensureValidToken()) return null
        var response = withContext(Dispatchers.IO) { request() }
        if (response.code() == 401 && deviceAccessTokenCoordinator.ensureValidToken(forceRefresh = true)) {
            response = withContext(Dispatchers.IO) { request() }
        }
        return response
    }

    private suspend fun authorizedFileRequestWithConfigRefresh(
        request: () -> retrofit2.Response<okhttp3.ResponseBody>
    ): retrofit2.Response<okhttp3.ResponseBody>? = try {
        authorizedFileRequest(request)
    } catch (error: ConnectException) {
        AppLog.w("downloadWayline", "HTTP connection refused; refresh server config before retry: ${error.message}")
        if (!serverConfigCoordinator.refreshAfterHttpConnectionRefused()) throw error
        authorizedFileRequest(request)
    }

    private fun ZkWaylineDetail.toWaylineDTO() = WaylineDTO(
        waylineID = routeCode, waylineName = routeName, updateTime = updateTime,
        routeMd5 = routeMd5, remark = remark, flightTime = flightTime,
        flightMileage = flightMileage, kmlInfo = kmlInfo
    )

    private fun httpErrorMessage(code: Int): String = when (code) {
        401 -> "设备访问 Token 无效，请重试"
        403 -> "无权访问航线"
        404 -> "航线不存在"
        in 500..599 -> "服务端异常，请稍后手动重试"
        else -> "航线服务请求失败（HTTP $code）"
    }

    private companion object {
        const val TAG = "WaylineService"
    }
}
