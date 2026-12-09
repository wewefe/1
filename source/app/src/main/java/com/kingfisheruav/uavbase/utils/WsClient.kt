package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.components.WebSocketClient
import okhttp3.WebSocketListener

object WsClient {

    /**
     * ai识别websocket客户端
     */
    var aiWebsocketClient: WebSocketClient? = null;


    fun initAiWsClient(url:String, listener: WebSocketListener) {
        if (aiWebsocketClient != null) {
            aiWebsocketClient?.close()
            aiWebsocketClient = null
        }
        aiWebsocketClient = WebSocketClient(url, listener)
    }

    fun closeAiWsClient() {
        if (aiWebsocketClient != null) {
            aiWebsocketClient?.close()
            aiWebsocketClient = null
        }
    }
}