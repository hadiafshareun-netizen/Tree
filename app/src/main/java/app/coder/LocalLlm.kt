package app.coder

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File

class LocalLlm(private val ctx: Context) {
    private var engine: Engine? = null

    val modelFile: File get() = File(ctx.filesDir, "model.litertlm")

    fun hasModel() = modelFile.exists() && modelFile.length() > 0

    @Synchronized
    fun load() {
        if (engine != null) return
        val path = modelFile.absolutePath
        fun make(b: Backend): Engine {
            val e = Engine(EngineConfig(modelPath = path, backend = b, cacheDir = ctx.cacheDir.path))
            e.initialize()
            return e
        }
        engine = try { make(Backend.GPU()) } catch (t: Throwable) { make(Backend.CPU()) }
    }

    @Synchronized
    fun ask(system: String, prompt: String): String {
        val e = engine ?: throw IllegalStateException("مدل بارگذاری نشده")
        val cfg = ConversationConfig(systemInstruction = Contents.of(system))
        return e.createConversation(cfg).use { it.sendMessage(prompt).toString() }
    }

    @Synchronized
    fun close() {
        engine?.close()
        engine = null
    }
}
