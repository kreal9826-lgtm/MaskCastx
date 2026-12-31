package com.maskcast.sender

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.maskcast.core.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = MaskColors) { Surface(Modifier.fillMaxSize()) { Root() } } }
    }
}

@Composable
private fun Root() {
    var mode by rememberSaveable { mutableStateOf("") }
    if (mode.isNotEmpty()) BackHandler { mode = "" }
    when (mode) {
        "send" -> SendScreen()
        "receive" -> ReceiveScreen()
        else -> Column(Modifier.systemBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("MaskCastx", style = MaterialTheme.typography.headlineMedium)
            Button({ mode = "send" }, Modifier.fillMaxWidth()) { Text("TRANSMITIR") }
            Text("Compartilhar a tela deste dispositivo com outro dispositivo.")
            Button({ mode = "receive" }, Modifier.fillMaxWidth()) { Text("RECEBER") }
            Text("Exibir neste dispositivo a tela transmitida por outro dispositivo.")
        }
    }
}
