package com.kingfisheruav.uavbase.models.dto

import dji.v5.manager.diagnostic.DJIDeviceHealthInfo
import dji.v5.manager.diagnostic.WarningLevel

class MyDeviceHealthInfo: DJIDeviceHealthInfo() {
    var myTitle: String = ""
    var myDescription: String = ""
    var myLevel: WarningLevel = WarningLevel.NORMAL

    override fun title(): String = myTitle
    override fun description(): String = myDescription
    override fun warningLevel(): WarningLevel = myLevel
}