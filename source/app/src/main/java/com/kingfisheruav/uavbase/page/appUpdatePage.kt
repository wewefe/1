package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.MsdkInfoVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.KeyManager
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun appUpdatePage(paramKey:String? = null) {
    val mainVm = MainVmLocal.current;
    val baseInfoVM = BaseInfoVmLocal.current

    val navController = NavControllerAmbient.current;
    // 当前信息页 app /  payload
    var currentInfoType by remember { mutableStateOf("app") }
    // 是否有甲烷负载
    val payloadWithCh4 by baseInfoVM.ch4Payload

    val payloadSyncStatus by mainVm.payloadSyncStatus.observeAsState(initial = null)

    LaunchedEffect(paramKey) {
        if (paramKey == "payload") {
            currentInfoType = "payload"
        } else {
            currentInfoType = "app"
        }
    }

    LaunchedEffect(payloadWithCh4) {
        if (payloadWithCh4 == null) {
            if (currentInfoType == "payload") {
                currentInfoType = "app"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(8.dp)
    ) {

        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(54.dp, 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ff404040"))))
            Row(modifier =Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                Image(modifier = Modifier.height(28.dp),painter = painterResource(id = R.drawable.logo), contentDescription = "logo")
            }
            Spacer(modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ff404040"))))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(Color(0xff101214))
                .padding(4.dp)
        ) {
            Row(modifier = Modifier
                .fillMaxSize()
                .background(Color(0xff1b1d21))) {
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        navController.navigate("mainPage")
                    }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回", tint = Color.White)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column() {
                        if (currentInfoType == "app") {
                            Text(stringResource(id = R.string.appUpdateAppInfoTitle),color = Color.White, fontWeight = FontWeight.Bold)
                        } else {
                            Text(stringResource(id = R.string.appUpdateAppInfoTitle),color = Color.White.copy(alpha=0.8f),modifier = Modifier.clickable{
                                currentInfoType = "app"
                            })
                        }

                    }
                    if (payloadWithCh4 != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Spacer(modifier = Modifier
                            .height(20.dp)
                            .width(1.dp)
                            .background(Color(0xff696a6f)))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column() {
                            if (currentInfoType == "payload") {
                                Text(stringResource(id = R.string.appUpdatePayloadInfoTitle),color = Color.White, fontWeight = FontWeight.Bold)
                            } else {
                                Text(stringResource(id = R.string.appUpdatePayloadInfoTitle),color = Color.White.copy(alpha=0.8f),modifier = Modifier.clickable{
                                    currentInfoType = "payload"
                                })
                            }

                        }
                    }

//                    Text(stringResource(id = R.string.appUpdateSystemInfo), modifier = Modifier.align(Alignment.Center), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Box(modifier = Modifier.size(48.dp)) {

                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        Box(modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .background(Color(0xff101214))
            .padding(4.dp)) {
            if (currentInfoType == "app" ) {
                appUpdateComponent()
            } else {
                payloadUpdateComponent()
            }
        }
    }
    // 负载升级中不允许操作其他，增加遮罩层
    if (payloadSyncStatus == "uploading") {
        Box(modifier = Modifier.fillMaxSize().zIndex(10f).background(Color.Black.copy(alpha=0.1f)).clickable(enabled = false){}) {
        }
    }
}

/**
 * 负载升级页面
 */
@Composable
fun payloadUpdateComponent() {
    val mainVm = MainVmLocal.current;
    val context = LocalContext.current;
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val baseInfoVM = BaseInfoVmLocal.current

    val payloadInfoVm = PayloadInfoVmLocal.current

//    // psdk版本号
//    val psdkVersion by payloadInfoVm.psdkVersion.observeAsState()
    // 是否有甲烷负载
    val payloadWithCh4 by baseInfoVM.ch4Payload
    // 当前psdk序列号版本号
    var psdkSerialNum by remember { mutableStateOf("") }
//    var psdkVersion by remember { mutableStateOf("") }
    // 负载位置
    var payloadPosition by remember { mutableStateOf("") }

    val payloadNeedUpdate by mainVm.payloadNeedUpdate.observeAsState(initial = false)
    val payloadUpdateVersion by mainVm.payloadUpdateVersion.observeAsState(initial = "")
    val payloadUpdateVersionReleaseNote by mainVm.payloadUpdateVersionReleaseNote.observeAsState(initial = "")
    val payloadIsDownloading by mainVm.payloadIsDownloading.observeAsState(initial = false)
    val payloadDownloadProgress by mainVm.payloadDownloadProgress.observeAsState(initial = 0f)
    // 负载版本是否已下载
    val payloadVersionDownloaded by mainVm.payloadVersionDownloaded.observeAsState(initial = false)
    // 显示更新payload确认框
    var payloadUpdateConfirmShow by remember { mutableStateOf(false) }
    // 升级成功确认框
    var payloadUpgradeSuccessShow by remember { mutableStateOf(false) }
    // 升级失败确认框
    var payloadUPgradeFailedShow by remember { mutableStateOf(false) }

    // 负载升级状态
    val payloadSyncStatus by mainVm.payloadSyncStatus.observeAsState(initial = null)
    // 负载升级进度
    val payloadSyncProgress by mainVm.payloadSyncProgress.observeAsState(initial = 0f)

    val simulateMethaneData by payloadInfoVm.simulateMethaneData.observeAsState(false)


    LaunchedEffect(payloadWithCh4, psdkSerialNum) {
        if (payloadWithCh4?.payloadVersion?.isNotBlank() == true && psdkSerialNum.isNotBlank()) {
            mainVm.checkPayloadUpdate(
                ConstantUtil.PROJECT_KEY_CH4_V2,
                payloadWithCh4?.payloadVersion!!,
                psdkSerialNum,context
            )
        }
    }

    LaunchedEffect(payloadSyncStatus) {
        // 软件升级失败，重新下载、更新
        if (payloadSyncStatus == "upgradeFailure" && payloadWithCh4?.payloadVersion?.isNotBlank() == true && psdkSerialNum.isNotBlank()) {
            mainVm.checkPayloadUpdate(ConstantUtil.PROJECT_KEY_CH4_V2,
                payloadWithCh4?.payloadVersion!!,
                psdkSerialNum,context)
        }
    }

    LaunchedEffect(payloadUpdateVersion) {
        mainVm.payloadVersionDownloaded.postValue(false)
        if (payloadUpdateVersion?.isNotBlank() == true) {
            // 有更新版本，则查询数据库判断是否有更新
            mainVm.checkPayloadUpdateLocal(payloadUpdateVersion!!)
        }
    }

    DisposableEffect(Unit) {


        if (payloadWithCh4 != null) {

            scope.launch(Dispatchers.IO) {
                if (payloadWithCh4?.payloadVersion?.isNotBlank() == true && psdkSerialNum.isNotBlank()) {
                    mainVm.checkPayloadUpdate(
                        ConstantUtil.PROJECT_KEY_CH4_V2,
                        payloadWithCh4?.payloadVersion!!,
                        psdkSerialNum,context
                    )
                }
                when (payloadWithCh4?.componentIndexType) {
                    ComponentIndexType.FPV -> payloadPosition =
                        context.getString(R.string.positionFpv)

                    ComponentIndexType.LEFT_OR_MAIN -> payloadPosition =
                        context.getString(R.string.positionLeftMain)

                    ComponentIndexType.UP -> payloadPosition =
                        context.getString(R.string.positionUp)

                    ComponentIndexType.RIGHT -> payloadPosition =
                        context.getString(R.string.positionRight)
                    ComponentIndexType.PORT_1 -> payloadPosition = "PORT-1"
                    ComponentIndexType.PORT_2 -> payloadPosition = "PORT-2"
                    ComponentIndexType.PORT_3 -> payloadPosition = "PORT-3"
                    ComponentIndexType.PORT_4 -> payloadPosition = "PORT-4"
                    else -> payloadPosition = context.getString(R.string.positionUnknow)
                }
                KeyManager.getInstance()
                    .listen(
                        KeyTools.createKey(
                            PayloadKey.KeyPayloadSerialNumber,
                            payloadWithCh4?.componentIndexType!!
                        ), this
                    ) { _, v1 ->
                        psdkSerialNum = if (v1 != null) {
                            v1.trim('\u0000')
                        } else {
                            ""
                        }

                    }
            }
        }
            onDispose {
                payloadWithCh4?.let {
                    KeyManager.getInstance().cancelListen(
                        KeyTools.createKey(
                            PayloadKey.KeyPayloadSerialNumber,
                            it.componentIndexType!!
                        )
                    )
                }
            }
        }

    if (payloadUpgradeSuccessShow) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { },
            title = {
                Text(
                    stringResource(id = R.string.appUpdateUpgradeSuccess),
                    color = Color.White
                )
            },
            text = {
                Column() {
                    Text(
                        stringResource(id = R.string.commonVersion)+"：${payloadUpdateVersion}",
                        color = Color(0xff207aff)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        stringResource(id = R.string.appUpdateUpgradeSuccessRemind),
                        color = Color(0xff207aff)
                    )
                }



            },
            confirmButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe")),
                        contentColor = Color.White
                    ),

                    onClick = {
                        // 执行确认操作
                        payloadUpgradeSuccessShow = false
                        mainVm.resetPayloadUpdateField(context)
                    }
                ) {
                    Text(stringResource(id = R.string.commonConfirm))
                }
            },
        )
    }

    if (payloadUPgradeFailedShow) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { },
            title = {
                Text(
                    stringResource(id = R.string.appUpdateUpgradeFailed),
                    color = Color.White
                )
            },
            text = {
                Column() {
                    Text(
                        stringResource(id = R.string.commonVersion)+"：${payloadUpdateVersion}",
                        color = Color(0xff207aff)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        stringResource(id = R.string.appUpdateUpgradeFailedRemind),
                        color = Color(0xff207aff)
                    )
                }



            },
            confirmButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe")),
                        contentColor = Color.White
                    ),

                    onClick = {
                        // 执行确认操作
                        payloadUPgradeFailedShow = false
                        mainVm.payloadSyncStatus.postValue(null)
                        mainVm.payloadSyncProgress.postValue(0f)
                    }
                ) {
                    Text(stringResource(id = R.string.commonConfirm))
                }
            },
        )
    }

    if(payloadUpdateConfirmShow) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { },
            title = {
                Text(
                    stringResource(id = R.string.appUpdatePayloadUpdateConfirm),
                    color = Color.White
                )
            },
            text = {
                Column() {
                    Text(
                        stringResource(id = R.string.commonVersion)+"：${payloadWithCh4?.payloadVersion} -> ${payloadUpdateVersion}",
                        color = Color(0xff207aff)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        stringResource(id = R.string.appUpdatePayloadUpdateConfirmRemind),
                        color = Color(0xff207aff)
                    )
                }


            },
            confirmButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe")),
                        contentColor = Color.White
                    ),

                    onClick = {
                        // 执行确认操作
                        payloadUpdateConfirmShow = false
                        scope.launch(Dispatchers.IO) {
                            payloadWithCh4?.let {
                                val result = mainVm.payloadUpgrade(context, ConstantUtil.PROJECT_KEY_CH4_V2,
                                    payloadUpdateVersion!!, it
                                )
                                if (!result.isSuccess) {
                                    // 升级失败
                                    ViewUtil.showToast(context, result.errorMsg)
                                    scope.launch(Dispatchers.Main) {
                                        payloadUPgradeFailedShow = true
                                    }

                                } else {
                                    // 升级成功
                                    scope.launch(Dispatchers.Main) {
                                        payloadUpgradeSuccessShow = true
                                    }

                                }
                            }
                        }
                    }
                ) {
                    Text(stringResource(id = R.string.appUpdateStartUpdate))
                }
            },
            dismissButton = {

                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent, contentColor = Color.White
                    ),
                    onClick = {
                        // 关闭弹窗
                        payloadUpdateConfirmShow = false
                    }
                ) {
                    Text(stringResource(id = R.string.appUpdateReturnNoUpdate))
                }
            }
        )
    }

    val baseTextColor = Color(0xffeeeeee)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xff1b1d21))
            .padding(10.dp)
            .verticalScroll(scrollState)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            var productNameStr = payloadWithCh4?.productName
//            if (productNameStr?.startsWith("甲烷") == true) {
//                productNameStr =
//                    stringResource(id = R.string.mainPageProductNameCh4)
//            }
            Text(productNameStr ?: "", style = MaterialTheme.typography.headlineMedium,
                color = Color.White,modifier = Modifier.height(40.dp))

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Row(
                    Modifier
                        .height(20.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff3f4045")))
                        .padding(4.dp, 0.dp),
                    verticalAlignment = Alignment.CenterVertically){
                    Text(text = "•", color = Color(android.graphics.Color.parseColor("#ff1f79ff")),
                        fontSize = 16.sp, lineHeight = 20.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text ="${stringResource(id = R.string.commonPosition)}：${payloadPosition}", fontSize = 8.sp, color = Color.White, lineHeight = 20.sp)
                }
                Spacer(Modifier.width(16.dp))
                Row(
                    Modifier
                        .height(20.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff3f4045")))
                        .padding(4.dp, 0.dp),
                    verticalAlignment = Alignment.CenterVertically){
                    Text(text = "•", color = Color(android.graphics.Color.parseColor("#ff1f79ff")),
                        fontSize = 16.sp, lineHeight = 20.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text ="${stringResource(id = R.string.commonVersion)}：${payloadWithCh4?.payloadVersion}", fontSize = 8.sp, color = Color.White, lineHeight = 20.sp)
                }
                Spacer(Modifier.width(16.dp))
                Row(
                    Modifier
                        .height(20.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff3f4045")))
                        .padding(4.dp, 0.dp),
                    verticalAlignment = Alignment.CenterVertically){
                    Text(text = "•", color = Color(android.graphics.Color.parseColor("#ff1f79ff")),
                        fontSize = 16.sp, lineHeight = 20.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text ="${stringResource(id = com.kingfisheruav.uavbase.R.string.commonSerialNumber)}：${psdkSerialNum}", fontSize = 8.sp, color = Color.White, lineHeight = 20.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xff696a6f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clickable {
                    scope.launch {
                        val psdkSerialNumStr = if (psdkSerialNum.isBlank() && simulateMethaneData) "SN13579ZK" else psdkSerialNum
                        if (payloadWithCh4?.payloadVersion.isNullOrBlank() || psdkSerialNumStr.isNullOrBlank()) {
                            ViewUtil.showToast(context, context.getString(R.string.appUpdatePayloadNotValid))
                            return@launch
                        }
                        mainVm.checkPayloadUpdate(
                            ConstantUtil.PROJECT_KEY_CH4_V2,
                            payloadWithCh4?.payloadVersion ?: "",
                            psdkSerialNumStr,
                            context
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(id = R.string.appUpdateCheckUpdate), color = Color(0xff2196F3))

            Box(modifier = Modifier.weight(1f)) {

            }
            Icon(
                Icons.Default.KeyboardArrowRight,
                tint = Color(0xff2196F3),
                contentDescription = null
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xff696a6f))
        )

        if (payloadNeedUpdate) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text("${stringResource(id = R.string.commonNewVersion)}：${payloadUpdateVersion}",color = baseTextColor)
                if (!payloadIsDownloading && (payloadDownloadProgress == 1f || payloadVersionDownloaded)) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(id = R.string.appUpdateDownloaded), color = baseTextColor,
                        fontSize = 10.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(id = R.string.clearDownloaded), color = Color(0xff2196F3), fontSize = 10.sp,modifier = Modifier.clickable{
                        scope.launch(Dispatchers.IO) {
                            mainVm.cleanPayloadUpdatePackage(context)
                        }
                    })
                }
                Box(modifier = Modifier.weight(1f)) {

                }
                FilledTonalButton(
                    onClick = {
                        // 开始下载程序代码包
                        if(payloadVersionDownloaded) {
                            // 更新数据（弹出确认框）
                            payloadUpdateConfirmShow = true
                        } else {
                            mainVm.payloadSyncStatus.postValue(null)
                            mainVm.payloadSyncProgress.postValue(0f)
                            // 下载处理
                            if (payloadUpdateVersion.isNullOrBlank()) {
                                ViewUtil.showToast(context, context.getString(R.string.NotValideProjectVersion))
                                return@FilledTonalButton
                            }
                            scope.launch(Dispatchers.IO){
                                mainVm.downloadProjectPackage(context,
                                    ConstantUtil.PROJECT_KEY_CH4_V2, payloadUpdateVersion!!)
                            }
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.Blue,
                        contentColor = Color.White
                    )
                ) {

                    if(payloadVersionDownloaded) {
                        // 开始更新
                        Text(if(payloadSyncStatus == "uploading") stringResource(R.string.appUpdating) else stringResource(id = R.string.appUpdateUpdateNow), color = Color.White)
                    } else {
                        // 开始下载
                        Text(stringResource(id = R.string.appUpdateDownloadNow), color = Color.White)

                    }
                }
            }
            if (payloadIsDownloading) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(id = R.string.appUpdateProgress), color = baseTextColor)
                    val downloadProgressShow = Math.round(payloadDownloadProgress * 100)
                    Text("${downloadProgressShow}%", color = baseTextColor)
                    LinearProgressIndicator(
                        progress = { payloadDownloadProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color.Green,
                        trackColor = Color.Black,
                    )
                }
            }
//            上传负载进度，状态：上传中、上传错误、上传完成、负载升级成功
            if (payloadSyncStatus != null) {
                Column(modifier = Modifier.fillMaxWidth()) {

                    val paylodSyncProgressShow = Math.round(payloadSyncProgress * 100)
                    Text("${paylodSyncProgressShow}%", color = baseTextColor)
                    LinearProgressIndicator(
                        progress = { payloadSyncProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color.Green,
                        trackColor = Color.Black,
                    )
                    Text("${stringResource(id = R.string.appUpdatePayloadSyncProgress)}: ${stringResource(
                        id = context.resources.getIdentifier(
                            "appUpdate${payloadSyncStatus}",
                            "string",
                            context.packageName
                        )
                    )}", color = baseTextColor)
                }
            }
            // 判断显示更新提醒内容
            if (payloadUpdateVersionReleaseNote != null) {
                Row() {
                    Text("${stringResource(id = R.string.commonUpdateReleaseNote)}：",color = baseTextColor)
                    Text(payloadUpdateVersionReleaseNote!!, color = baseTextColor)
                }
            }

        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(id = R.string.appUpdateNoUpdate), color = baseTextColor)
            }
        }
    }
}

/**
 * app升级页面
 */
@Composable
fun appUpdateComponent() {
    val baseInfoVm = BaseInfoVmLocal.current
    val msdkVm = MsdkInfoVmLocal.current;
    val mainVm = MainVmLocal.current;
    val sdkVersion by baseInfoVm.msdkVersion
//    val sdkVersion by msdkVm.sdkVersion.observeAsState(initial = ProductType.UNKNOWN)

    val appNeedUpdate by mainVm.appNeedUpdate.observeAsState(initial = false)
    val appUpdateVersion by mainVm.appUpdateVersion.observeAsState(initial = "")
    val appUpdateVersionReleaseNote by mainVm.appUpdateVersionReleaseNote.observeAsState(initial = "")


    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val appIsDownloading by mainVm.appIsDownloading.observeAsState(initial = false)
    val downloadProgress by mainVm.downloadProgress.observeAsState(initial = 0f)
    val mediaSyncInProgress by mainVm.mediaSyncInProgress.collectAsState()
    var showMediaSyncUpgradeConfirm by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    val baseTextColor = Color(0xffeeeeee)

    LaunchedEffect(Unit) {
        mainVm.checkAppUpdate(context)
    }

    if (showMediaSyncUpgradeConfirm) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { showMediaSyncUpgradeConfirm = false },
            title = { Text(stringResource(R.string.mediaSyncUpgradePauseTitle), color = Color.White) },
            text = { Text(stringResource(R.string.mediaSyncUpgradePauseContent), color = Color.White) },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        showMediaSyncUpgradeConfirm = false
                        scope.launch {
                            // 等待已开始的同步任务退出，避免升级和媒体传输竞争设备/网络资源。
                            mainVm.pauseMediaSyncForUpgrade()
                            mainVm.getAppAndInstall(context)
                        }
                    }
                ) { Text(stringResource(R.string.mediaSyncPauseAndUpgrade)) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMediaSyncUpgradeConfirm = false }) {
                    Text(stringResource(R.string.commonCancel))
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xff1b1d21))
            .padding(10.dp)
            .verticalScroll(scrollState)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(ConfigConstant.appName, style = MaterialTheme.typography.headlineMedium, color = Color.White,
                modifier = Modifier.height(40.dp))

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Row(
                    Modifier
                        .height(20.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff3f4045")))
                        .padding(4.dp, 0.dp),
                    verticalAlignment = Alignment.CenterVertically){
                    Text(text = "•", color = Color(android.graphics.Color.parseColor("#ff1f79ff")),
                        fontSize = 16.sp, lineHeight = 20.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text ="${stringResource(id = R.string.commonVersion)}：${ConfigConstant.appVersion}", fontSize = 8.sp, color = Color.White, lineHeight = 20.sp)
                }
                Spacer(Modifier.width(16.dp))
                Row(
                    Modifier
                        .height(20.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff3f4045")))
                        .padding(4.dp, 0.dp),
                    verticalAlignment = Alignment.CenterVertically){
                    Text(text = "•", color = Color(android.graphics.Color.parseColor("#ff1f79ff")),
                        fontSize = 16.sp, lineHeight = 20.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text ="MSDK：${sdkVersion}", fontSize = 8.sp, color = Color.White, lineHeight = 20.sp)
                }
            }

        }

        Spacer(modifier = Modifier.height(20.dp))

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xff696a6f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clickable {
                    scope.launch {
                        mainVm.checkAppUpdate(context)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(id = R.string.appUpdateCheckUpdate), color = Color(0xff2196F3))

            Box(modifier = Modifier.weight(1f)) {

            }
            Icon(
                Icons.Default.KeyboardArrowRight,
                tint = Color(0xff2196F3),
                contentDescription = null
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xff696a6f))
        )

        if (appNeedUpdate) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text("${stringResource(id = R.string.commonNewVersion)}：${appUpdateVersion}",color = baseTextColor)
                if (!appIsDownloading && downloadProgress == 1f) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(id = R.string.appUpdateDownloaded), color = baseTextColor, fontSize = 10.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(id = R.string.clearDownloaded), color = Color(0xff2196F3), fontSize = 10.sp, modifier = Modifier.clickable{
                        scope.launch(Dispatchers.IO){
                            mainVm.cleanAppUpdatePackage(context)
                        }
                    })
                }
                Box(modifier = Modifier.weight(1f)) {

                }
                if (appIsDownloading) {
                    Text(stringResource(id = R.string.commonCancel), color = Color(0xff2196F3), fontSize = 10.sp, modifier = Modifier.clickable{
                        scope.launch(Dispatchers.IO){
                            mainVm.stopAppUpdate(context)
                        }
                    })
                }
                FilledTonalButton(
                    onClick = {
                        if (appIsDownloading) {
                            return@FilledTonalButton
                        }
                        if (mediaSyncInProgress) {
                            showMediaSyncUpgradeConfirm = true
                        } else {
                            // 同步空闲时无需暂停，直接开始下载。
                            mainVm.getAppAndInstall(context)
                        }
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color.Blue,
                        contentColor = Color.White
                    )
                ) {
                    Text(stringResource(id = R.string.appUpdateUpdateNow), color = Color.White)
                }
            }
            if (appIsDownloading) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(id = R.string.appUpdateProgress), color = baseTextColor)
                    val downloadProgressShow = Math.round(downloadProgress * 100)
                    Text("${downloadProgressShow}%", color = baseTextColor)
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color.Green,
                        trackColor = Color.Black,
                    )
                }
            }
            // 判断显示更新提醒内容
            if (appUpdateVersionReleaseNote != null) {
                Row() {
                    Text("${stringResource(id = R.string.commonUpdateReleaseNote)}：",color = baseTextColor)
                    Text(appUpdateVersionReleaseNote!!, color = baseTextColor)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(id = R.string.appUpdateNoUpdate), color = baseTextColor)
            }
        }
    }
}
