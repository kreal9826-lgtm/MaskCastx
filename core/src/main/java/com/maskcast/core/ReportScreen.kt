package com.maskcast.core

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

val MaskColors = darkColorScheme(
    primary = Color(0xFF5EE6C8), onPrimary = Color(0xFF00201A),
    background = Color(0xFF0C1116), onBackground = Color(0xFFE6EDF3),
)

@Composable
fun ReportScreen(title: String, encoders: Boolean, canCopy: Boolean) {
    var report by remember { mutableStateOf(DeviceReport.build(encoders)) }
    val clipboard = LocalClipboardManager.current
    MaterialTheme(colorScheme = MaskColors) {
        Surface(Modifier.fillMaxSize(), color = MaskColors.background) {
            Column(Modifier.systemBarsPadding().padding(24.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Action("Atualizar", R.drawable.ic_refresh) { report = DeviceReport.build(encoders) }
                    if (canCopy) Action("Copiar relatório", R.drawable.ic_copy) {
                        clipboard.setText(AnnotatedString(report))
                    }
                }
                // Cada linha é focável para o controle remoto conseguir rolar a lista.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    report.lines().forEach { Text(it, Modifier.fillMaxWidth().focusable().padding(vertical = 2.dp)) }
                }
            }
        }
    }
}

@Composable
fun Action(label: String, icon: Int, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick,
        Modifier.onFocusChanged { focused = it.isFocused },
        border = BorderStroke(if (focused) 3.dp else 1.dp, if (focused) Color.White else MaskColors.primary),
    ) {
        Icon(painterResource(icon), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
