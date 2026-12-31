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
import org.json.JSONArray
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

private data class Tv(val id: String, val name: String, val online: Boolean, val available: Boolean)

/** Abre uma sessão, troca um desafio assinado com a TV e encerra. */
private suspend fun testLink(api: Api, server: String, token: String, tvId: String, secret: String): String {
    val signal = Signal(server, token)
    var session: String? = null
    try {
        signal.awaitReady()
        val id = JSONObject(api.call("/sessions", JSONObject().put("receiverId", tvId), token)).getString("id")
        session = id
        withTimeout(30000) {
            var m = signal.receive()
            while (m.optString("type") != "accept" || m.optString("sessionId") != id || !m.signedBy(secret)) {
                if (m.optString("type") == "bye") throw IOException("pedido recusado")
                m = signal.receive()
            }
        }
        val challenge = UUID.randomUUID().toString()
        val start = SystemClock.elapsedRealtime()
        signal.send("offer", id, challenge, secret)
        val reply = withTimeout(8000) {
            var message = signal.receive()
            while (message.optString("type") != "answer" || message.optString("sessionId") != id) {
                if (message.optString("type") == "error") throw IOException(message.optString("error"))
                message = signal.receive()
            }
            message
        }
        if (!reply.signedBy(secret) || reply.optString("payload") != challenge) {
            return "Resposta inválida. Pareie de novo."
        }
        return "TV verificada. Ida e volta: ${SystemClock.elapsedRealtime() - start} ms."
    } finally {
        session?.let { runCatching { api.call("/sessions/$it", token = token, method = "DELETE") } }
        signal.close()
    }
}

@Composable
fun SendScreen() {
    var diagnostic by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("maskcast", 0) }
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(store.getString("server", "http://127.0.0.1:9000")!!) }
    var status by remember { mutableStateOf("Abra o app na TV e leia o QR code.") }
    var tvs by remember { mutableStateOf(emptySet<String>()) }

    var paired by remember { mutableStateOf(emptyList<Tv>()) }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(server, refresh) {
        val token = store.getString("token", null) ?: return@LaunchedEffect
        delay(500)
        while (true) {
            try {
                val list = JSONArray(Api(server).call("/devices", token = token))
                paired = (0 until list.length()).map { list.getJSONObject(it) }
                    .map { Tv(it.getString("id"), it.getString("name"), it.getBoolean("online"), it.optBoolean("available")) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                paired = paired.map { it.copy(online = false, available = false) }
            }
            delay(3000)
        }
    }

    fun connect(tv: Tv) {
        val secret = store.getString("secret_${tv.id}", null)
        val token = store.getString("token", null)
        if (secret == null || token == null) {
            status = "Pareie esta TV de novo."
            return
        }
        busy = true
        status = "Conectando a ${tv.name}..."
        scope.launch {
            status = try {
                testLink(Api(server), server, token, tv.id, secret)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                "A TV não respondeu."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                "Falha na conexão: ${e.message}"
            }
            busy = false
        }
    }

    fun forget(tv: Tv) {
        scope.launch {
            try {
                Api(server).call("/pairings/${tv.id}", token = store.getString("token", null), method = "DELETE")
                store.edit().remove("secret_${tv.id}").apply()
                paired = paired - tv
                status = "TV removida."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Não foi possível remover: ${e.message}"
            }
        }
    }

    // Se o servidor roda neste aparelho, anuncia o endereço para os outros.
    DisposableEffect(server) {
        val host = if ("127.0.0.1" in server) Discovery(context).apply { advertise(SERVER_TYPE, "MaskCast", 9000) } else null
        onDispose { host?.stop() }
    }

    DisposableEffect(Unit) {
        val finder = Discovery(context).apply {
            find(TV_TYPE, { gone -> scope.launch { tvs = tvs.filterNot { it.startsWith("$gone (") }.toSet() } }) { name, host, _ ->
                scope.launch { tvs = tvs + "$name ($host)" }
            }
        }
        onDispose { finder.stop() }
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val parts = result.contents?.split(":") ?: return@rememberLauncherForActivityResult
        if (parts.size != 3 || parts[0] != "mcx") {
            status = "Esse QR code não é do MaskCast."
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            status = "Pareando..."
            status = try {
                val api = Api(server)
                val token = api.token(store, Build.MODEL, "device")
                val id = JSONObject(api.call("/pairings", JSONObject().put("code", parts[1]), token))
                    .getString("receiverId")
                store.edit().putString("secret_$id", parts[2]).putString("server", server).apply()
                refresh++
                "TV pareada."
            } catch (e: Exception) {
                "Não foi possível parear: ${e.message}"
            }
        }
    }

    if (diagnostic) {
        androidx.activity.compose.BackHandler { diagnostic = false }
        ReportScreen("Diagnóstico", encoders = true, canCopy = true)
        return
    }
    MaterialTheme(colorScheme = MaskColors) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("MaskCast", style = MaterialTheme.typography.headlineMedium)
                Text(status)
                Action("Ler QR code da TV", com.maskcast.core.R.drawable.ic_qr) {
                    scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Aponte para o QR code da TV").setBeepEnabled(false).setOrientationLocked(false))
                }
                paired.filter { it.available }.forEach { tv ->
                    Column {
                        Text("${tv.name}: ${"pronto para receber"}")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({ connect(tv) }, enabled = !busy) { Text("Testar conexão") }
                            TextButton({ forget(tv) }, enabled = !busy) { Text("Remover") }
                        }
                    }
                }
                Text(if (tvs.isEmpty()) "Procurando TVs na rede..." else "Na rede:\n" + tvs.joinToString("\n"))
                OutlinedTextField(server, {
                    server = it
                    store.edit().putString("server", it).apply()
                }, label = { Text("Endereço do servidor") }, singleLine = true)
                Action("Diagnóstico", com.maskcast.core.R.drawable.ic_activity) { diagnostic = true }
            }
        }
    }
}
