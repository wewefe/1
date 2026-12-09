package com.kingfisheruav.uavbase.models.response

data class ProjectCheckResp(
    val needUpgrade:Boolean,
    val forceUpgrade: Boolean,
    val projectKey:String,
    val versionNu:String,
    val packageUrl:String,

    val releaseNotesEn:String,
    val releaseNotesCn:String,
)
