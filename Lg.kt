package my.tvpult

import okhttp3.*
import org.json.JSONObject
import java.security.cert.X509Certificate
import javax.net.ssl.*

class Lg(private val host: String, private var key: String,
         private val say: (String) -> Unit, private val saveKey: (String) -> Unit) {
    // У телевизора LG самодельный сертификат: доверяем только для этого адреса
    private val trust = object : X509TrustManager {
        override fun checkClientTrusted(c: Array<X509Certificate>, a: String) {}
        override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {}
        override fun getAcceptedIssuers() = arrayOf<X509Certificate>()
    }
    private val client = OkHttpClient.Builder()
        .sslSocketFactory(SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }.socketFactory, trust)
        .hostnameVerifier { h, _ -> h == host }.build()
    private var main: WebSocket? = null
    private var pointer: WebSocket? = null
    private var closed = false

    fun connect(secure: Boolean = true) {
        val url = if (secure) "wss://$host:3001" else "ws://$host:3000"
        main = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            var opened = false
            override fun onOpen(ws: WebSocket, response: Response) {
                opened = true
                val perms = listOf("LAUNCH", "CONTROL_POWER", "CONTROL_AUDIO", "CONTROL_INPUT_TEXT",
                    "CONTROL_MOUSE_AND_KEYBOARD", "CONTROL_INPUT_MEDIA_PLAYBACK")
                val p = JSONObject().put("pairingType", "PROMPT").put("manifest",
                    JSONObject().put("manifestVersion", 1).put("permissions", org.json.JSONArray(perms)))
                if (key.isNotEmpty()) p.put("client-key", key)
                ws.send(JSONObject().put("type", "register").put("id", "reg").put("payload", p).toString())
            }
            override fun onMessage(ws: WebSocket, text: String) {
                val m = JSONObject(text)
                val p = m.optJSONObject("payload")
                if (m.optString("type") == "registered") {
                    key = p?.optString("client-key") ?: ""
                    saveKey(key)
                    say("LG подключён")
                    send("com.webos.service.networkinput/getPointerInputSocket", id = "ptr")
                } else if (m.optString("id") == "ptr" && p != null && p.has("socketPath")) {
                    pointer = client.newWebSocket(Request.Builder().url(p.getString("socketPath")).build(),
                        object : WebSocketListener() {})
                } else if (m.optString("type") == "error") say("LG: ${m.optString("error")}")
            }
            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (closed) return
                if (secure && !opened) connect(false) else say("LG: нет связи (${t.message})")
            }
        })
    }

    fun send(uri: String, payload: JSONObject = JSONObject(), id: String = "cmd") {
        main?.send(JSONObject().put("type", "request").put("id", id)
            .put("uri", "ssap://$uri").put("payload", payload).toString())
    }
    private fun raw(s: String) { if (pointer?.send(s) != true) say("LG: сначала подключись") }
    fun button(name: String) = raw("type:button\nname:$name\n\n")
    fun click() = raw("type:click\n\n")
    fun move(dx: Float, dy: Float) = raw("type:move\ndx:$dx\ndy:$dy\ndown:0\n\n")
    fun text(t: String) = send("com.webos.service.ime/insertText", JSONObject().put("text", t).put("replace", 0))
    fun close() { closed = true; main?.close(1000, null); pointer?.close(1000, null) }
}
