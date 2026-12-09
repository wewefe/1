package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.models.request.BaseRequest
import dji.v5.utils.common.MD5Utils
import kotlin.reflect.full.memberProperties
import kotlin.reflect.jvm.isAccessible

object Md5Utils {

    /**
     * 生成请求对象的请求token
     */
    fun generateMd5Token(keyMap: MutableMap<String, Any?>):String {
        if (keyMap.isEmpty()) {
            return ""
        }
        if (keyMap.containsKey("requestToken")) {
            keyMap.remove("requestToken");
        }
        if (keyMap.isEmpty()) {
            return ""
        }

        val deviceId = keyMap.getOrDefault("deviceId", "sn001");
        val result = StringBuilder()

        val sortedKeys = keyMap.keys.sorted();
        sortedKeys.forEachIndexed { index, key ->
            val value = keyMap[key]
            if (value == null) {
                return@forEachIndexed
            }
            result.append(key+":"+value.toString())
            if (index < sortedKeys.size - 1) {
                result.append(";") // 添加逗号分隔符
            }
        }
        AppLog.i("Md5Util", "source string $result")
        return MD5Utils.getMD5(MD5Utils.getMD5(result.toString())+deviceId);
    }

    fun generateRequestToken(dataClass:BaseRequest):String {
        var requestToken = ""
        val dataClassMap = mutableMapOf<String, Any?>()
        dataClass::class.memberProperties.forEach{
            it.isAccessible = true
            dataClassMap[it.name] = it.getter.call(dataClass)
        }

        requestToken = generateMd5Token(dataClassMap)
        dataClass.requestToken = requestToken
        return requestToken
    }
}