package app.coder

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private val roles = listOf("برنامه‌ریز", "کدنویس", "تستر", "بازبین")
    private var lines = listOf<String>()
    private var i = 0
    private var running = false
    private lateinit var idea: EditText
    private lateinit var bar: ProgressBar
    private lateinit var pct: TextView
    private lateinit var agents: TextView
    private lateinit var code: TextView
    private lateinit var pz: Button

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (i < lines.size) {
                i++
                render()
                h.postDelayed(this, 250)
            } else {
                running = false
                render()
            }
        }
    }

    // موتور موقت: در مرحله‌های بعد با مدل واقعی جایگزین می‌شود
    private fun demo(t: String) = listOf(
        "// ایده: $t",
        "// برنامه‌ریز: تقسیم کار",
        "class Main {",
        "    fun start() { println(\"$t\") }",
        "}",
        "// تستر: آزمون‌ها موفق",
        "// بازبین: مشکلی پیدا نشد"
    )

    private fun render() {
        val p = if (lines.isEmpty()) 0 else i * 100 / lines.size
        val stage = when { p < 20 -> 0; p < 65 -> 1; p < 88 -> 2; else -> 3 }
        bar.progress = p
        pct.text = "$p٪"
        agents.text = roles.mapIndexed { k, r ->
            val mark = if (p == 100 || k < stage) "✓ " else if (k == stage && running) "● " else "○ "
            mark + r
        }.joinToString("    ")
        code.text = lines.take(i).joinToString("\n")
    }

    private fun saveZip() {
        if (i == 0) { toast("هنوز کدی نوشته نشده"); return }
        val f = File(getExternalFilesDir(null), "project.zip")
        ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("Main.kt"))
            z.write(lines.take(i).joinToString("\n").toByteArray())
            z.closeEntry()
        }
        toast("ZIP ذخیره شد: " + f.absolutePath)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = resources.displayMetrics.density
        fun dp(x: Int) = (x * d).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(32), dp(16), dp(16))
        }
        root.addView(TextView(this).apply { text = "کدنویس هوشمند"; textSize = 20f })
        idea = EditText(this).apply { hint = "ایده‌ات را بنویس" }
        root.addView(idea)
        val go = Button(this).apply { text = "شروع" }
        pz = Button(this).apply { text = "مکث" }
        val r1 = LinearLayout(this)
        r1.addView(go, LinearLayout.LayoutParams(0, -2, 1f))
        r1.addView(pz, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(r1)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pct = TextView(this)
        agents = TextView(this)
        root.addView(bar)
        root.addView(pct)
        root.addView(agents)
        code = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            textDirection = View.TEXT_DIRECTION_LTR
        }
        root.addView(ScrollView(this).apply { addView(code) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val fs = Button(this).apply { text = "تمام‌صفحه" }
        val zip = Button(this).apply { text = "ذخیره ZIP" }
        val r2 = LinearLayout(this)
        r2.addView(fs, LinearLayout.LayoutParams(0, -2, 1f))
        r2.addView(zip, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(r2)
        setContentView(root)

        go.setOnClickListener {
            if (running) return@setOnClickListener
            if (lines.isEmpty() || i >= lines.size) {
                lines = demo(idea.text.toString().ifBlank { "بدون عنوان" })
                i = 0
            }
            running = true
            pz.text = "مکث"
            h.removeCallbacks(tick)
            h.post(tick)
        }
        pz.setOnClickListener {
            if (lines.isEmpty()) return@setOnClickListener
            running = !running
            pz.text = if (running) "مکث" else "ادامه"
            if (running) h.post(tick)
            render()
        }
        fs.setOnClickListener {
            val tv = TextView(this).apply {
                text = code.text
                typeface = Typeface.MONOSPACE
                setTextColor(0xFFCFE3FF.toInt())
                setPadding(dp(12), dp(12), dp(12), dp(12))
                textDirection = View.TEXT_DIRECTION_LTR
            }
            Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
                setContentView(ScrollView(this@MainActivity).apply { addView(tv) })
                show()
            }
        }
        zip.setOnClickListener { saveZip() }
        render()
    }
}
