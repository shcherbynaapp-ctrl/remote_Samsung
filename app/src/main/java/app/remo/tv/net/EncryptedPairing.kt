package app.remo.tv.net

import app.remo.tv.util.tr

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

/**
 * H and J series (2014–2015) pair with a 4-digit PIN shown on the TV, over port 8080.
 *
 * Best effort. Showing and hiding the PIN page and the first handshake step are implemented.
 * The rest of the handshake needs Samsung's proprietary "SmartCrypto" key exchange (white-box
 * AES tables that are not public), so a PIN pairing cannot finish yet. Before asking for a PIN,
 * the app tries the unencrypted 55000 protocol, which many 2014 H-series models still accept,
 * and offers the IR remote otherwise.
 */
class EncryptedPairing(private val ip: String) {
    private val deviceId = UUID.nameUUIDFromBytes("remo-$ip".toByteArray()).toString()
    private val base get() = "http://$ip:8080"

    fun showPin(): Boolean = call(
        Request.Builder().url("$base/ws/apps/CloudPINPage").post(ByteArray(0).toRequestBody(null)).build()
    )

    fun hidePin(): Boolean = call(Request.Builder().url("$base/ws/apps/CloudPINPage/run").delete().build())

    /** Step 0 of the handshake: tells the TV a pairing session starts. */
    fun startSession(): Boolean = call(
        Request.Builder()
            .url("$base/ws/pairing?step=0&app_id=$APP_ID&device_id=$deviceId&type=1")
            .build()
    )

    /**
     * Sends the PIN. Throws [UnsupportedOperationException] until a SmartCrypto implementation is
     * available, so the UI can say so honestly instead of failing silently.
     */
    fun pair(pin: String): Nothing {
        require(pin.length == 4)
        startSession()
        val crypto = SmartCrypto.instance
            ?: throw UnsupportedOperationException(
                tr("Шифрованное сопряжение 2014–2015 пока не поддерживается: нет ключей SmartCrypto")
            )
        val hello = crypto.serverHello(pin)
        val body = """{"auth_Data":{"auth_type":"SPC","GeneratorServerHello":"$hello"}}"""
        call(
            Request.Builder()
                .url("$base/ws/pairing?step=1&app_id=$APP_ID&device_id=$deviceId")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
        )
        throw UnsupportedOperationException(tr("Шаги 2–3 сопряжения требуют SmartCrypto"))
    }

    private fun call(req: Request): Boolean = try {
        Http.probe.newCall(req).execute().use { it.isSuccessful }
    } catch (e: IOException) {
        false
    }

    /** Extension point for a SmartCrypto implementation. */
    interface SmartCrypto {
        fun serverHello(pin: String): String

        companion object {
            var instance: SmartCrypto? = null
        }
    }

    companion object {
        const val APP_ID = "12345"

        /** H/J sets answer on port 8001 with the "ms/1.0" API. */
        fun isEncryptedTv(ip: String): Boolean = try {
            Http.probe.newCall(Request.Builder().url("http://$ip:8001/ms/1.0/").build()).execute()
                .use { it.isSuccessful }
        } catch (e: IOException) {
            false
        }
    }
}
