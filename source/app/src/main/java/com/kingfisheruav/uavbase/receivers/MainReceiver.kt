//package com.kingfisheruav.uavbase.receivers
//
//import android.content.BroadcastReceiver
//import android.content.Context
//import android.content.Intent
//import com.kingfisheruav.uavbase.utils.AppLog
//import dji.sdk.keyvalue.key.KeyTools
//import dji.sdk.keyvalue.key.ProductKey
//import dji.v5.et.get
//import dji.v5.ux.util.SharedPreferencesManager
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.SupervisorJob
//import kotlinx.coroutines.launch
//import java.io.File
//
//class MainReceiver : BroadcastReceiver() {
//    companion object {
//        private const val PREFS_NAME = "clean_prefs"
//        private const val KEY_LAST_CLEAN = "last_clean_time"
//        private const val CLEAN_INTERVAL_MILLIS = 30 * 60 * 1000L // 30分钟
//    }
//
//    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
//    override fun onReceive(context: Context?, intent: Intent?) {
//        if (context == null) return;
//        // 执行后台任务逻辑
//        AppLog.i("MainWorker", "MainWorker run")
//        AppLog.i("MainWorker", KeyTools.createKey(ProductKey.KeyConnection).get().toString())
//        AppLog.i("MainWorker", KeyTools.createKey(ProductKey.KeyProductType).get().toString())
//
//        scope.launch{
//            triggerClearLogFile(context);
//        }
//    }
//
//    /**
//     * 触发日志目录清理
//     */
//    private fun triggerClearLogFile(context: Context) {
//        var lastCleanTime = (SharedPreferencesManager.getStringData(KEY_LAST_CLEAN) ?: "0").toLong();
//        val currentTime = System.currentTimeMillis()
//        if (currentTime - lastCleanTime >= CLEAN_INTERVAL_MILLIS) {
//            // 执行清理
//            try {
//                val logsDir = File(context.getExternalFilesDir(null), "LOG/CSDK/Logs")
//                if (!logsDir.exists()) {
//                    return
//                }
//                logsDir.listFiles()?.forEach { file ->
//                    if (file.isFile) {
//                        file.delete()
//                    }
//                }
//            } catch (ignore:Exception){
//
//            }
//            SharedPreferencesManager.setStringData(KEY_LAST_CLEAN, currentTime.toString())
//        }
//    }
//}