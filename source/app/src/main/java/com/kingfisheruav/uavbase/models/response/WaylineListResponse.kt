package com.kingfisheruav.uavbase.models.response

import com.kingfisheruav.uavbase.models.dto.WaylineCloudDTO

data class WaylineListResponse(
    var total:Long,
    var dataList: List<WaylineCloudDTO>
)