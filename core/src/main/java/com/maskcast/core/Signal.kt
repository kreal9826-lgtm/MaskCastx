package com.maskcast.core

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val client by lazy { OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build() }

/** WebSocket de sinalização. Só trafega mensagens de controle, nunca mídia. */
class Signal(server: String, token: String) {
    private val inbox = Channel<JSONObject>(Channel.UNLIMITED)
    private val socket = client.newWebSocket(
        Request.Builder().url(server.trim().trimEnd('/') + "/ws").build(),
        object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(JSONObject().put("type", "auth").put("token", token).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { JSONObject(text) }.onSuccess { inbox.trySend(it) }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                inbox.close(IOException("conexão encerrada"))
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                inbox.close(IOException(t.message ?: "falha de conexão"))
            }
        })

    suspend fun receive(): JSONObject = inbox.receive()

    suspend fun awaitReady() {
        val first = withTimeout(8000) { receive() }
        if (first.optString("type") != "ready") throw IOException("servidor recusou a conexão")
    }

    fun send(type: String, sessionId: String, payload: String, secret: String) {
        socket.send(JSONObject().put("type", type).put("sessionId", sessionId).put("payload", payload)
            .put("mac", SignalMac.sign(secret, type, sessionId, payload)).toString())
    }

    /** Liga ou desliga o modo RECEBER no servidor. */
    fun available(value: Boolean) {
        socket.send(JSONObject().put("type", "available").put("payload", value.toString()).toString())
    }

    fun close() {
        socket.cancel()
    }
}

fun JSONObject.signedBy(secret: String): Boolean = SignalMac.verify(
    secret, optString("type"), optString("sessionId"), optString("payload"), optString("mac"))
