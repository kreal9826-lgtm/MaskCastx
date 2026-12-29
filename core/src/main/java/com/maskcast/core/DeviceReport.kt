package com.maskcast.core

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

object DeviceReport {
    fun build(encoders: Boolean): String = buildString {
        appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android informado: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("API confirmada por classes: ${detectedApi()}")
        appendLine("Hardware: ${Build.HARDWARE} / ${Build.BOARD}")
        appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("Firmware: ${Build.FINGERPRINT}")
        appendLine()
        appendLine(if (encoders) "Codificadores de vídeo" else "Decodificadores de vídeo")
        val codecs = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        for (mime in listOf("video/avc", "video/x-vnd.on2.vp8")) {
            appendLine()
            appendLine(if (mime == "video/avc") "H.264" else "VP8")
            codecs.filter { it.isEncoder == encoders && it.supportedTypes.any { t -> t.equals(mime, true) } }
                .forEach { appendLine(describe(it, mime)) }
        }
    }

    // Indício, não prova: firmware falso pode informar uma versão que não tem.
    private fun detectedApi(): String {
        val probes = listOf(
            30 to "android.view.WindowMetrics",
            29 to "android.app.role.RoleManager",
            28 to "android.graphics.ImageDecoder",
            26 to "android.app.NotificationChannel",
            24 to "java.util.Optional",
        )
        val found = probes.firstOrNull { runCatching { Class.forName(it.second) }.isSuccess }
        return found?.let { "${it.first} ou superior" } ?: "abaixo de 24"
    }

    private fun describe(info: MediaCodecInfo, mime: String): String {
        val hardware = if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated
            else !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")
        val video = runCatching { info.getCapabilitiesForType(mime).videoCapabilities }.getOrNull()
        fun test(w: Int, h: Int, fps: Double) =
            if (runCatching { video?.areSizeAndRateSupported(w, h, fps) }.getOrNull() == true) "sim" else "não"
        return "- ${info.name} (${if (hardware) "hardware" else "software"}): " +
            "720p30 ${test(1280, 720, 30.0)}, 1080p30 ${test(1920, 1080, 30.0)}, 1080p60 ${test(1920, 1080, 60.0)}"
    }
}
