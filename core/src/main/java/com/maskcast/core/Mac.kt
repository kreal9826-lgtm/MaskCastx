package com.maskcast.core

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** HMAC-SHA256 da sinalização. O segredo vem do QR code e nunca passa pelo servidor. */
object SignalMac {
    fun sign(secret: String, type: String, sessionId: String, payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
        return mac.doFinal("$type\n$sessionId\n$payload".toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun verify(secret: String, type: String, sessionId: String, payload: String, mac: String): Boolean =
        MessageDigest.isEqual(sign(secret, type, sessionId, payload).toByteArray(), mac.toByteArray())
}
