package app.coder

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object CloudLlm {
    private const val MODEL = "claude-sonnet-5-5"

    fun ask(key: String, system: String, prompt: String): String {
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.doOutput = true
        c.setRequestProperty("x-api-key", key)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.setRequestProperty("content-type", "application/json")
        val body = JSONObject()
            .put("model", MODEL)
            .put("max_tokens", 2000)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val txt = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw RuntimeException("API " + code + ": " + txt.take(200))
        val arr = JSONObject(txt).getJSONArray("content")
        val sb = StringBuilder()
        for (k in 0 until arr.length()) {
            val o = arr.getJSONObject(k)
            if (o.optString("type") == "text") sb.append(o.optString("text"))
        }
        return sb.toString()
    }

    fun askStream(key: String, system: String, prompt: String, onChunk: (String) -> Unit): String {
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 120000
        c.doOutput = true
        c.setRequestProperty("x-api-key", key)
        c.setRequestProperty("anthropic-version", "2023-06-01")
        c.setRequestProperty("content-type", "application/json")
        val body = JSONObject()
            .put("model", MODEL)
            .put("max_tokens", 4000)
            .put("stream", true)
            .put("system", system)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        if (code !in 200..299) {
            val txt = c.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            throw RuntimeException("API " + code + ": " + txt.take(200))
        }
        val sb = StringBuilder()
        c.inputStream.bufferedReader().use { r ->
            var line = r.readLine()
            while (line != null) {
                if (line.startsWith("data:")) {
                    val d = line.substring(5).trim()
                    if (d.isNotEmpty() && d != "[DONE]") {
                        val o = JSONObject(d)
                        val type = o.optString("type")
                        if (type == "content_block_delta") {
                            val delta = o.optJSONObject("delta")
                            if (delta != null && delta.optString("type") == "text_delta") {
                                val t = delta.optString("text")
                                sb.append(t)
                                onChunk(t)
                            }
                        } else if (type == "error") {
                            throw RuntimeException(d.take(200))
                        }
                    }
                }
                line = r.readLine()
            }
        }
        return sb.toString()
    }
}
