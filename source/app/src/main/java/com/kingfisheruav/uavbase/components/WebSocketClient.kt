package com.kingfisheruav.uavbase.components

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

class WebSocketClient(url:String, private val listener:WebSocketListener) {
    private var webSocket: WebSocket? = null
    private val client = OkHttpClient()

    init {
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, listener)
    }

    fun send(text: String) {
        webSocket?.send(text)
    }

    fun send(bytes: ByteString) {
        webSocket?.send(bytes)
    }

    fun close() {
        webSocket?.close(1000, "Goodbye !")
    }
}