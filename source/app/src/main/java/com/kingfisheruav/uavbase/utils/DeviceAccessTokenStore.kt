package com.kingfisheruav.uavbase.utils

/** Short-lived HTTP device token. It deliberately remains memory-only. */
object DeviceAccessTokenStore {
    @Volatile private var accessToken: String? = null
    @Volatile private var expiresAtMillis: Long = 0L
    @Volatile private var tokenType: String = "Bearer"

    fun update(token: String, type: String?, expiresInSeconds: Long) {
        accessToken = token
        tokenType = type?.takeIf { it.isNotBlank() } ?: "Bearer"
        expiresAtMillis = System.currentTimeMillis() + expiresInSeconds.coerceAtLeast(0) * 1_000L
    }

    fun authorizationValue(): String? = accessToken
        ?.takeIf { System.currentTimeMillis() < expiresAtMillis - REFRESH_SKEW_MS }
        ?.let { "$tokenType $it" }

    fun clear() {
        accessToken = null
        expiresAtMillis = 0L
        tokenType = "Bearer"
    }

    private const val REFRESH_SKEW_MS = 60_000L
}
