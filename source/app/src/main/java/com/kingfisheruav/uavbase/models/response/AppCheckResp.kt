package com.kingfisheruav.uavbase.models.response

data class AppCheckResp(
    val needUpgrade:Boolean,
    val forceUpgrade: Boolean,
    val appKey:String,
    val versionNu:String,
    val packageUrl:String,

    val releaseNotesEn:String,
    val releaseNotesCn:String,
)
