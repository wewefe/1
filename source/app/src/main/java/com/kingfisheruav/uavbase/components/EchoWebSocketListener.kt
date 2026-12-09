package com.kingfisheruav.uavbase.components

import com.kingfisheruav.uavbase.utils.AppLog
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

class EchoWebSocketListener(private val handleMessage: (mesg:String) -> Unit,

                            private val handleByteMessage: (mesg:ByteString) -> Unit) : WebSocketListener(){
    override fun onOpen(webSocket: WebSocket, response: Response) {
//        webSocket.send("Hello, it's android !")
//        webSocket.send("deadbeef".decodeHex())
//        webSocket.close(1000, "Goodbye, World!")
    }

    override fun onMessage(webSocket: WebSocket, text: String) {
        handleMessage(text)
    }

    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
        handleByteMessage(bytes)

    }

    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
        webSocket.close(1000, null)
        println("Closing : $code / $reason")
    }

    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        AppLog.e("EchoWebSocketListener", "onFailure", t)
        println("Error : " + t.message)
    }
}