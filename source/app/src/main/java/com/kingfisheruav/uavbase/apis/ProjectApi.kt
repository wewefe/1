package com.kingfisheruav.uavbase.apis

import com.kingfisheruav.uavbase.models.request.ProjectCheckReq
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.models.response.ProjectCheckResp
import retrofit2.http.Body
import retrofit2.http.POST

interface ProjectApi {
    // server_config_get supplies /api/v1/app; the project-update API adds its own /app level.
    @POST("/app/project/check")
    suspend fun projectCheck(@Body projectCheck: ProjectCheckReq): ApiCommonResponse<ProjectCheckResp?>
}
