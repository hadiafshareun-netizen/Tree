package app.coder

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.MessageCallback
import java.util.concurrent.CountDownLatch
import java.io.File

class LocalLlm(private val ctx: Context) {
    private var engine: Engine? = null
    var backendName = ""

    val modelFile: File get() = File(ctx.filesDir, "model.litertlm")

    fun hasModel() = modelFile.exists() && modelFile.length() > 0

    @OptIn(ExperimentalApi::class)
    @Synchronized
    fun load() {
        if (engine != null) return
        val path = modelFile.absolutePath
        fun make(b: Backend): Engine {
            val e = Engine(EngineConfig(modelPath = path, backend = b, cacheDir = ctx.cacheDir.path))
            e.initialize()
            return e
        }
        try {
            ExperimentalFlags.enableSpeculativeDecoding = true
            engine = make(Backend.GPU())
            backendName = "GPU"
        } catch (t: Throwable) {
            ExperimentalFlags.enableSpeculativeDecoding = modelFile.length() > 3_200_000_000L
            engine = make(Backend.CPU())
            backendName = "CPU"
        }
    }

    @Synchronized
    fun ask(system: String, prompt: String): String {
        val e = engine ?: throw IllegalStateException("مدل بارگذاری نشده")
        val cfg = ConversationConfig(systemInstruction = Contents.of(system))
        return e.createConversation(cfg).use { it.sendMessage(prompt).toString() }
    }

    @Synchronized
    fun askStream(system: String, prompt: String, onChunk: (String) -> Unit): String {
        val e = engine ?: throw IllegalStateException("مدل بارگذاری نشده")
        val sb = StringBuilder()
        var err: Throwable? = null
        val latch = CountDownLatch(1)
        val conv = e.createConversation(ConversationConfig(systemInstruction = Contents.of(system), samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.3)))
        try {
            conv.sendMessageAsync(prompt, object : MessageCallback {
                override fun onMessage(message: Message) {
                    val t = message.toString()
                    sb.append(t)
                    onChunk(t)
                }
                override fun onDone() { latch.countDown() }
                override fun onError(throwable: Throwable) { err = throwable; latch.countDown() }
            })
            latch.await()
        } finally {
            conv.close()
        }
        val e2 = err
        if (e2 != null) throw e2
        return sb.toString()
    }

    @Synchronized
    fun close() {
        engine?.close()
        engine = null
    }
}
