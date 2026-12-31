package com.maskcast.sender

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.maskcast.core.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.security.SecureRandom

private fun qr(text: String): Bitmap {
    val bits = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 512, 512)
    val pixels = IntArray(512 * 512) { if (bits.get(it % 512, it / 512)) Color.BLACK else Color.WHITE }
    return Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.RGB_565)
}

@Composable
fun ReceiveScreen() {
    var diagnostic by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("maskcast", 0) }
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(store.getString("server", "")!!) }
    var status by remember { mutableStateOf("Abra o app no celular.") }
    var code by remember { mutableStateOf<Bitmap?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }

    var token by remember { mutableStateOf(store.getString("token", null)) }
    var link by remember { mutableStateOf("Ainda não conectada ao servidor.") }

    var request by remember { mutableStateOf<Pair<String, (Boolean) -> Unit>?>(null) }
    request?.let { (who, answer) ->
        AlertDialog(onDismissRequest = { answer(false) },
            title = { Text("Aceitar conexão?") }, text = { Text(who) },
            confirmButton = { Button({ answer(true) }) { Text("Aceitar") } },
            dismissButton = { TextButton({ answer(false) }) { Text("Recusar") } })
    }

    // Mantém a TV online e responde ao celular pareado, reconectando se cair.
    LaunchedEffect(server, token) {
        val saved = token ?: return@LaunchedEffect
        if (server.isBlank()) return@LaunchedEffect
        var wait = 1000L
        while (true) {
            delay(wait)
            var signal: Signal? = null
            try {
                val current = Signal(server, saved).also { signal = it }
                current.awaitReady()
                current.available(true)
                wait = 1000L
                link = "Online, aguardando o celular."
                val sessions = mutableMapOf<String, String>()
                while (true) {
                    val message = current.receive()
                    val id = message.optString("sessionId")
                    when (message.optString("type")) {
                        "session" -> {
                            val sender = message.optString("senderId")
                            sessions[id] = sender
                            val secret = store.getString("secret_$sender", null) ?: continue
                            val names = org.json.JSONArray(Api(server).call("/devices", token = saved))
                            val name = (0 until names.length()).map { names.getJSONObject(it) }
                                .firstOrNull { it.getString("id") == sender }?.getString("name") ?: sender
                            request = name to { ok: Boolean ->
                                request = null
                                if (ok) current.send("accept", id, "", secret)
                                else scope.launch { runCatching { Api(server).call("/sessions/$id", token = saved, method = "DELETE") } }
                                Unit
                            }
                        }
                        "offer" -> {
                            val secret = store.getString("secret_${sessions[id]}", null)
                            if (secret != null && message.signedBy(secret)) {
                                current.send("answer", id, message.optString("payload"), secret)
                                link = "Celular conectado e verificado."
                            } else {
                                link = "Conexão recusada: pareie o celular de novo."
                            }
                        }
                        "bye" -> { sessions.remove(id); request = null }
                    }
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                link = "O servidor não respondeu."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                link = "Sem conexão com o servidor."
            } finally {
                signal?.close()
            }
            wait = (wait * 2).coerceAtMost(15000L)
        }
    }

    DisposableEffect(Unit) {
        val publisher = Discovery(context).apply { advertise(TV_TYPE, Build.MODEL, 9001) }
        val finder = Discovery(context).apply {
            find(SERVER_TYPE) { _, host, port -> scope.launch { if (!store.getBoolean("manual", false)) server = "http://$host:$port" } }
        }
        onDispose { publisher.stop(); finder.stop() }
    }

    fun pair() {
        job?.cancel()
        job = scope.launch {
            code = null
            try {
                val api = Api(server)
                val auth = api.token(store, Build.MODEL, "device")
                token = auth
                val invite = JSONObject(api.call("/pairings/invites", JSONObject(), auth)).getString("code")
                val secret = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    .let { Base64.encodeToString(it, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) }
                code = qr("mcx:$invite:$secret")
                status = "Leia com o celular. O código vale 2 minutos."
                store.edit().putString("server", server).apply()
                val deadline = SystemClock.elapsedRealtime() + 120_000
                while (SystemClock.elapsedRealtime() < deadline) {
                    delay(2000)
                    // Uma falha passageira de rede não cancela o pareamento.
                    val sender = try {
                        JSONObject(api.call("/pairings/claim", token = auth)).optString("senderId")
                    } catch (e: java.io.IOException) {
                        status = "Rede instável, tentando de novo..."
                        continue
                    }
                    if (sender.isNotEmpty() && sender != "null") {
                        store.edit().putString("secret_$sender", secret).apply()
                        code = null
                        status = "Celular pareado."
                        return@launch
                    }
                }
                code = null
                status = "O código expirou."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Sem conexão com o servidor: ${e.message}"
            }
        }
    }

    if (diagnostic) {
        androidx.activity.compose.BackHandler { diagnostic = false }
        ReportScreen("Diagnóstico da TV", encoders = false, canCopy = false)
        return
    }
    MaterialTheme(colorScheme = MaskColors) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(32.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("MaskCast TV", style = MaterialTheme.typography.headlineMedium)
                Text(status)
                Text(link)
                Action("Gerar QR code", com.maskcast.core.R.drawable.ic_qr) {
                    if (server.isNotBlank()) { pair() } else { status = "Informe o endereço do servidor." }
                    Unit
                }
                code?.let { Image(it.asImageBitmap(), "QR code de pareamento", Modifier.size(240.dp)) }
                OutlinedTextField(server, {
                    server = it
                    store.edit().putString("server", it).putBoolean("manual", it.isNotBlank()).apply()
                }, label = { Text("Endereço do servidor") }, singleLine = true)
                Action("Diagnóstico", com.maskcast.core.R.drawable.ic_activity) { diagnostic = true }
            }
        }
    }
}
