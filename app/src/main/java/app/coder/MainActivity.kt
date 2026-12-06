package app.coder

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.webkit.WebView
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import android.content.Context
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import android.os.SystemClock
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private val BG = 0xFFEEF1F6.toInt()
    private val TX = 0xFF14213D.toInt()
    private val MUT = 0xFF5B6785.toInt()
    private val PRI = 0xFF1D3B8B.toInt()
    private val ACC = 0xFFE0A100.toInt()
    private val OK = 0xFF157F4B.toInt()
    private val BD = 0xFFD5DBE8.toInt()
    private val GREY = 0xFFE8ECF4.toInt()
    private val CODEBG = 0xFF0B1630.toInt()
    private val CODETX = 0xFFCFE3FF.toInt()

    private val h = Handler(Looper.getMainLooper())
    private val roles = listOf("تحلیلگر", "معمار", "طراح رابط", "کدنویس", "بازرس کد", "تستر", "امنیت", "رفع‌کننده", "کامپایل‌چک", "بازبین")
    private val msgs = listOf(
        "تحلیلگر: نیازها و حالت‌های خاص را فهرست می‌کند",
        "معمار: ساختار فایل‌ها را طراحی می‌کند",
        "طراح رابط: صفحه‌ها و دکمه‌ها را مشخص می‌کند",
        "کدنویس: کد هر فایل را می‌نویسد",
        "بازرس کد: منطق و خطاهای احتمالی را بررسی می‌کند",
        "تستر: خطاها را پیدا و آزمون می‌نویسد",
        "امنیت: مشکلات امنیتی را بررسی می‌کند",
        "رفع‌کننده: خطاها را اصلاح می‌کند",
        "کامپایل‌چک: مثل کامپایلر کد را وارسی می‌کند",
        "بازبین: نتیجه‌ی نهایی را بررسی می‌کند",
        "همه‌ی ایجنت‌ها: پروژه آماده است"
    )
    private var lines = listOf<String>()
    private var i = 0
    @Volatile private var running = false
    private var started = false
    private var mode = 0
    private var lastStage = -1
    private val logs = mutableListOf<String>()
    private val chips = mutableListOf<TextView>()

    private lateinit var status: TextView
    private lateinit var bar: ProgressBar
    private lateinit var pct: TextView
    private lateinit var eta: TextView
    private lateinit var proj: Spinner
    private lateinit var idea: EditText
    private lateinit var pz: Button
    private lateinit var mOff: Button
    private lateinit var mOn: Button
    private lateinit var mTxt: TextView
    private lateinit var alog: TextView
    private lateinit var als: ScrollView
    private lateinit var codeSv: ScrollView
    private lateinit var code: TextView
    private lateinit var doneCard: LinearLayout
    private lateinit var tvCpu: TextView
    private lateinit var tvRam: TextView
    private lateinit var tvTmp: TextView
    private lateinit var limV: TextView
    private lateinit var limT: TextView
    private var lim = 100
    private var lastCpu = 0L
    private var lastWall = 0L
    private val llm by lazy { LocalLlm(this) }
    @Volatile private var modelReady = false
    @Volatile private var runId = 0
    private var real = false
    private var realStage = 0
    private var realText = ""
    @Volatile private var finalCode = ""
    private val pendLog = StringBuilder()
    private val pendCode = StringBuilder()
    private var flushPosted = false
    private val logSb = StringBuilder()
    private lateinit var mdlT: TextView
    private lateinit var dlBtn: Button
    private lateinit var keyEt: EditText
    @Volatile private var building = false
    private lateinit var tmxT: TextView
    private lateinit var preciseSw: Switch
    private val projDirs = ArrayList<File?>()
    private val projNames = ArrayList<String>()
    private lateinit var projAdapter: ArrayAdapter<String>
    private var curFiles: Map<String, String> = emptyMap()
    private var attempt = 0
    @Volatile private var dl = false
    private val modelUrls = listOf(
        "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
    )
    private val modelSizes = listOf(3_700_000_000L, 2_700_000_000L)
    private val modelIds = listOf("E4B", "E2B")
    private lateinit var modelSp: Spinner
    @Volatile private var curAppId = ""
    @Volatile private var simBusy = false

    private val hw = object : Runnable {
        override fun run() {
            val cpuNow = Process.getElapsedCpuTime()
            val wall = SystemClock.elapsedRealtime()
            val cores = Runtime.getRuntime().availableProcessors()
            if (lastWall > 0L) {
                val c = ((cpuNow - lastCpu) * 100 / maxOf(1L, (wall - lastWall) * cores)).toInt().coerceIn(0, 100)
                tvCpu.text = "${c}٪"
            }
            lastCpu = cpuNow; lastWall = wall
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            tvRam.text = "${100 - (mi.availMem * 100 / mi.totalMem).toInt()}٪"
            val bi = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val t = (bi?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
            tvTmp.text = "${t}°"
            h.postDelayed(this, 1000)
        }
    }

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (i < lines.size) {
                i++
                render()
                if (i < lines.size) h.postDelayed(this, 60000L / lim) else { running = false; render() }
            }
        }
    }

    private fun demo(t: String, p: String) = listOf(
        "// پروژه: $p",
        "// ایده: $t",
        "// برنامه‌ریز: کار به ۳ قطعه تقسیم شد",
        "class Main {",
        "    fun start() {",
        "        println(\"$t\")",
        "    }",
        "}",
        "// کدنویس: قطعه ۱ نوشته شد",
        "// تستر: ۳ آزمون اجرا شد",
        "// تستر: همه موفق",
        "// بازبین: مشکلی پیدا نشد"
    )

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(Color.WHITE); cornerRadius = dp(14).toFloat(); setStroke(dp(1), BD)
        }
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
    }

    private fun label(t: String, size: Float = 14f, color: Int = TX, bold: Boolean = false) =
        TextView(this).apply {
            text = t; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun paint(b: Button, primary: Boolean) {
        b.isAllCaps = false
        b.setTextColor(if (primary) Color.WHITE else TX)
        b.background = GradientDrawable().apply {
            setColor(if (primary) PRI else GREY); cornerRadius = dp(10).toFloat()
        }
    }

    private fun btn(t: String, primary: Boolean = false) = Button(this).apply { text = t; paint(this, primary) }

    private fun row(vararg v: View) = LinearLayout(this).apply {
        v.forEach {
            addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) })
        }
    }

    private fun setMode(m: Int) {
        mode = m
        paint(mOff, m == 0); paint(mOn, m == 1)
        mTxt.text = if (m == 0) "مدل محلی روی گوشی کار می‌کند؛ بدون محدودیت مصرف."
        else "کلاد از طریق اینترنت کار می‌کند؛ دقیق‌تر ولی نیاز به کلید API دارد (هزینه‌ی مصرفی)."
        render()
    }

    private fun render() {
        val p: Int
        val done: Boolean
        if (real) {
            done = realStage >= roles.size && !running
            p = minOf(100, realStage * 100 / roles.size)
        } else {
            val total = lines.size
            p = if (total == 0) 0 else i * 100 / total
            done = total > 0 && i >= total && !running
        }
        val nr = roles.size
        val stage = if (done) nr else if (real) minOf(nr - 1, realStage) else minOf(nr - 1, p * nr / 100)
        bar.progress = p
        pct.text = "${p}٪"
        val base = if (mode == 0) 45 else 18
        val rem = maxOf(1, (base * 100 / lim) * (100 - p) / 100)
        limT.text = "با این حد، ساخت کل پروژه حدود ${base * 100 / lim} دقیقه طول می‌کشد."
        eta.text = if (done) "تمام شد" else "زمان تقریبی: $rem دقیقه"
        status.text = when { done -> "تمام شد"; running -> "در حال کار"; started -> "متوقف"; else -> "آماده" }
        for (k in roles.indices) {
            val mark: String; val col: Int
            if (done || k < stage) { mark = "✓ "; col = OK }
            else if (k == stage && started) { mark = "● "; col = ACC }
            else { mark = "○ "; col = MUT }
            chips[k].text = mark + roles[k]
            chips[k].setTextColor(col)
        }
        if (started && !real && stage != lastStage) {
            lastStage = stage
            logs.add(msgs[stage])
            alog.text = logs.joinToString("\n")
        }
        code.text = codeText().ifBlank { "// کدها اینجا نوشته می‌شوند" }
        doneCard.visibility = if (done) View.VISIBLE else View.GONE
    }

    private fun reset() {
        h.removeCallbacks(tick)
        runId++; real = false; realStage = 0; realText = ""; finalCode = ""
        synchronized(pendLog) { pendLog.setLength(0); pendCode.setLength(0) }
        logSb.setLength(0)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        running = false; started = false; i = 0; lines = listOf(); lastStage = -1
        logs.clear(); alog.text = "هنوز کاری شروع نشده."
        pz.text = "مکث"
        render()
    }

    private fun splitFiles(src: String): List<Pair<String, String>> {
        val clean = src.replace(Regex("```[a-zA-Z]*\n?"), "")
        val re = Regex("(?m)^//// FILE:\\s*(.+)$")
        val ms = re.findAll(clean).toList()
        if (ms.isEmpty()) return listOf("Main.kt" to clean.trim())
        return ms.mapIndexed { k, m ->
            val start = m.range.last + 1
            val end = if (k + 1 < ms.size) ms[k + 1].range.first else clean.length
            m.groupValues[1].trim().trimStart('/') to clean.substring(start, end).trim()
        }
    }

    private fun zipSource(): String =
        if (real) finalCode.ifBlank { realText } else lines.take(i).joinToString("\n")

    private fun saveZip() {
        if (zipSource().isBlank()) { toast("هنوز کدی نوشته نشده"); return }
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_TITLE, "project.zip")
        }, 78)
    }

    private fun writeZip(u: Uri) {
        try {
            val seen = HashSet<String>()
            contentResolver.openOutputStream(u)!!.use { os ->
                ZipOutputStream(os).use { z ->
                    for ((name, body) in splitFiles(zipSource())) {
                        val nm = name.replace("..", "").trimStart('/')
                        if (nm.isBlank() || !seen.add(nm)) continue
                        z.putNextEntry(ZipEntry(nm))
                        z.write(body.toByteArray())
                        z.closeEntry()
                    }
                }
            }
            toast("ZIP در مسیر انتخابی ذخیره شد")
        } catch (t: Throwable) {
            toast("ذخیره‌ی ZIP ناموفق: " + t.message)
        }
    }

    private fun review() {
        val t = "سلام کلاد، لطفاً این پروژه را بازبینی کن.\n\n" +
            "پروژه: ${proj.selectedItem}\n" +
            "ایده‌ی اصلی: ${idea.text.toString().ifBlank { "(نوشته نشده)" }}\n" +
            "حالت کار: ${if (mode == 0) "آفلاین" else "آنلاین"}\n\n" +
            "کد نوشته‌شده:\n" + codeText() + "\n\n" +
            "لطفاً بررسی کن:\n۱. آیا همه‌ی خواسته‌ها پوشش داده شده؟\n۲. خطا یا بخش ناقص کجاست؟\n" +
            "۳. مشکل امنیتی هست؟\n۴. برای اصلاح، یک دستور آماده بده که به اپ بدهم."
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, t)
        }, "ارسال برای کلاد"))
    }

    private fun codeText() = if (real) realText else lines.take(i).joinToString("\n")

    private fun push(t: String, code: Boolean) {
        val schedule = synchronized(pendLog) {
            pendLog.append(t)
            if (code) pendCode.append(t)
            if (flushPosted) false else { flushPosted = true; true }
        }
        if (schedule) h.postDelayed({ flush() }, 120)
    }

    private fun showLog() {
        if (logSb.length > 8000) logSb.delete(0, logSb.length - 6000)
        alog.text = logSb.toString()
        als.post { als.fullScroll(View.FOCUS_DOWN) }
    }

    private fun flush() {
        val pr = synchronized(pendLog) {
            val r = Pair(pendLog.toString(), pendCode.toString())
            pendLog.setLength(0); pendCode.setLength(0); flushPosted = false
            r
        }
        if (pr.first.isNotEmpty()) { logSb.append(pr.first); showLog() }
        if (pr.second.isNotEmpty()) {
            realText += pr.second
            code.text = realText
            codeSv.post { codeSv.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private val androidRules = "The result is one single Android app written in Java 8 syntax. Package: com.example.generated. Entry activity class: MainActivity extends android.app.Activity. Use only android.* and java.* APIs, no external libraries, no lambdas, no method references, no streams, no var. Build the UI in code (no XML resources). One public class per file; file path: src/com/example/generated/ClassName.java. "

    private fun curCode(r: Array<String>) = if (r[8].isNotBlank()) r[8] else if (r[7].isNotBlank()) r[7] else r[3]

    private fun agentPrompt(k: Int, topic: String, r: Array<String>, cap: Int): Pair<String, String> {
        fun c(s: String) = s.take(cap)
        return when (k) {
            0 -> Pair("You are a senior requirements analyst. Reply in Persian. List the key requirements and edge cases as short bullet points (max 6).", "Idea: $topic")
            1 -> Pair(androidRules + "You are an Android software architect. Reply in Persian, briefly. List the files to create and the job of each file.", "Idea: $topic\nRequirements:\n${c(r[0])}")
            2 -> Pair("You are a mobile UI designer. Reply in Persian, briefly. Describe the screens, widgets and their layout in code-friendly terms.", "Idea: $topic\nRequirements:\n${c(r[0])}\nArchitecture:\n${c(r[1])}")
            3 -> Pair(androidRules + "You are an expert Java Android developer. Output only code, no explanations. Start every file with a line exactly like: //// FILE: src/com/example/generated/ClassName.java", "Idea: $topic\nRequirements:\n${c(r[0])}\nArchitecture:\n${c(r[1])}\nUI:\n${c(r[2])}\nWrite all the files completely.")
            4 -> Pair("You are a meticulous code inspector. Reply in Persian. Find logic errors, missing imports, wrong Android API usage and Java 8 problems such as lambdas. List concrete problems.", "Code:\n${c(r[3])}")
            5 -> Pair("You are a strict QA engineer. Reply in Persian. Read the code, list concrete bugs and up to 5 test cases.", "Idea: $topic\nCode:\n${c(r[3])}")
            6 -> Pair("You are a security reviewer. Reply in Persian. List security or privacy problems in the code, briefly.", "Code:\n${c(r[3])}")
            7 -> Pair(androidRules + "You are an expert Java Android developer. Fix every problem listed. Output only the complete corrected files, each starting with a line exactly like: //// FILE: src/com/example/generated/ClassName.java", "Code:\n${c(r[3])}\nInspector:\n${c(r[4])}\nBugs and tests:\n${c(r[5])}\nSecurity:\n${c(r[6])}")
            8 -> Pair(androidRules + "Act as the Java compiler (ecj, Java 8, android.jar). Check the code for compile errors: syntax, missing imports, undefined symbols, lambdas. Output only the complete corrected files, each starting with a line exactly like: //// FILE: src/com/example/generated/ClassName.java", "Code:\n${c(if (r[7].isNotBlank()) r[7] else r[3])}")
            else -> Pair("You are the final reviewer. Reply in Persian. Say whether the code is ready to use and give a short summary.", "Final code:\n${c(curCode(r))}")
        }
    }

    private fun startAgents(topic: String, ideaText: String, dir: File?) {
        val id = ++runId
        val key = apiKey()
        val online = mode == 1 && key.isNotBlank()
        val cap = if (online) 12000 else 3000
        val precise = preciseSw.isChecked
        curAppId = if (dir != null) readAppId(dir).ifBlank { newAppId() } else newAppId()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        als.visibility = View.VISIBLE
        alog.text = ""
        Thread {
            try {
                val res = Array(roles.size) { "" }
                for (k in roles.indices) {
                    while (!running && id == runId) Thread.sleep(300)
                    if (id != runId) return@Thread
                    if (!precise && (k == 2 || k == 4 || k == 6 || k == 8)) continue
                    val isCode = k == 3 || k == 7 || k == 8
                    runOnUiThread {
                        realStage = k
                        render()
                        logSb.append("\n▶ " + roles[k] + "\n")
                        showLog()
                        if (isCode) { realText += "// " + roles[k] + "\n"; code.text = realText }
                    }
                    val (sys, prompt) = agentPrompt(k, topic, res, cap)
                    val onChunk: (String) -> Unit = { t ->
                        if (id == runId) push(t, isCode)
                        if (lim < 100) Thread.sleep(((100 - lim) / 2).toLong())
                    }
                    val out = if (online) CloudLlm.askStream(key, sys, prompt, onChunk) else llm.askStream(sys, prompt, onChunk)
                    res[k] = out
                    if (isCode && (finalCode.isBlank() || out.contains("//// FILE:"))) finalCode = out
                    if (id != runId) return@Thread
                    push("\n", isCode)
                }
                saveProject(ideaText, dir)
                runOnUiThread {
                    realStage = roles.size; running = false; pz.text = "مکث"
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    render()
                }
            } catch (t: Throwable) {
                runOnUiThread {
                    running = false
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    toast("خطا در مدل: " + t.message)
                    render()
                }
            }
        }.start()
    }

    private fun logLine(t: String) {
        runOnUiThread { logSb.append(t).append("\n"); als.visibility = View.VISIBLE; showLog() }
    }

    private fun normalize(fs: List<Pair<String, String>>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((n0, b0) in fs) {
            val base = n0.trim().substringAfterLast('/')
            if (!base.endsWith(".java")) continue
            var b = b0
            if (!Regex("(?m)^\\s*package\\s+").containsMatchIn(b)) b = "package com.example.generated;\n\n" + b
            out["src/com/example/generated/" + base] = b
        }
        return out
    }

    private fun askFix(files: Map<String, String>, err: String): Map<String, String>? {
        val key = apiKey()
        val online = mode == 1 && key.isNotBlank()
        if (!online && !modelReady) return null
        val cap = if (online) 12000 else 3000
        val code = files.entries.joinToString("\n") { "//// FILE: " + it.key + "\n" + it.value }.take(cap)
        val sys = androidRules + "You are an expert Java Android developer. The project failed to build. Fix the code. Output only the complete corrected files, each starting with a line exactly like: //// FILE: src/com/example/generated/ClassName.java"
        val prompt = "Code:\n" + code + "\nBuild errors:\n" + err.take(2500)
        val onChunk: (String) -> Unit = { t -> push(t, false) }
        val out = if (online) CloudLlm.askStream(key, sys, prompt, onChunk) else llm.askStream(sys, prompt, onChunk)
        return normalize(splitFiles(out))
    }

    private fun installApk(f: File) {
        try {
            val u = androidx.core.content.FileProvider.getUriForFile(this, "app.coder.fp", f)
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(u, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (t: Throwable) {
            toast("نصب خودکار نشد؛ فایل: " + f.absolutePath)
        }
    }

    // ---------- پروژه‌ها ----------
    private fun projRoot() = File(filesDir, "projects").apply { mkdirs() }

    private fun readMeta(d: File): Pair<String, String> = try {
        val j = JSONObject(File(d, "meta.json").readText())
        Pair(j.optString("name", "بدون نام"), j.optString("idea", ""))
    } catch (t: Throwable) {
        Pair("بدون نام", "")
    }

    private fun refreshProjects(select: Int) {
        projDirs.clear(); projNames.clear()
        projDirs.add(null); projNames.add("پروژه‌ی جدید")
        val ds = projRoot().listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.name } ?: emptyList()
        for (d in ds) { projDirs.add(d); projNames.add(readMeta(d).first) }
        projAdapter.notifyDataSetChanged()
        proj.setSelection(minOf(select, projNames.size - 1))
    }

    private fun projectText(d: File): String {
        val root = File(d, "files")
        val sb = StringBuilder()
        root.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach { f ->
            sb.append("//// FILE: ").append(f.relativeTo(root).path).append("\n").append(f.readText()).append("\n\n")
        }
        return sb.toString()
    }

    private fun newAppId(): String {
        val r = java.util.Random()
        return "com.coder.p" + (1..8).map { 'a' + r.nextInt(26) }.joinToString("")
    }

    private fun readAppId(d: File): String = try {
        JSONObject(File(d, "meta.json").readText()).optString("appid", "")
    } catch (t: Throwable) {
        ""
    }

    private fun nextVersionName(base0: String): String {
        val base = base0.replace(Regex(" \\(نسخه \\d+\\)\$"), "")
        var mx = 1
        val ds = projRoot().listFiles()?.filter { it.isDirectory } ?: emptyList()
        for (d in ds) {
            val n = readMeta(d).first
            val m = Regex("^" + Regex.escape(base) + " \\(نسخه (\\d+)\\)\$").find(n)
            if (m != null) mx = maxOf(mx, m.groupValues[1].toInt())
        }
        return base + " (نسخه " + (mx + 1) + ")"
    }

    private fun saveProject(ideaText: String, dir: File?) {
        val files = normalize(splitFiles(finalCode.ifBlank { realText }))
        if (files.isEmpty()) return
        val d = File(projRoot(), SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()))
        for ((p, b) in files) {
            val f = File(d, "files/" + p)
            f.parentFile?.mkdirs()
            f.writeText(b)
        }
        val name = if (dir != null) nextVersionName(readMeta(dir).first) else ideaText.take(40).ifBlank { "پروژه" }
        if (curAppId.isBlank()) curAppId = newAppId()
        File(d, "meta.json").writeText(JSONObject().put("name", name).put("idea", ideaText).put("appid", curAppId).toString())
        runOnUiThread { refreshProjects(1) }
    }

    private fun openProject() {
        val d = projDirs.getOrNull(proj.selectedItemPosition)
        if (d == null) { toast("پروژه‌ی جدید انتخاب شده؛ یکی از پروژه‌های ذخیره‌شده را انتخاب کن"); return }
        val text = projectText(d)
        reset()
        real = true; realStage = roles.size; started = true; running = false
        realText = text; finalCode = text
        curAppId = readAppId(d)
        idea.setText(readMeta(d).second)
        render()
    }

    private fun deleteProject() {
        val d = projDirs.getOrNull(proj.selectedItemPosition)
        if (d == null) { toast("پروژه‌ای برای حذف انتخاب نشده"); return }
        AlertDialog.Builder(this)
            .setMessage("«" + readMeta(d).first + "» برای همیشه حذف شود؟")
            .setPositiveButton("حذف") { _, _ -> d.deleteRecursively(); refreshProjects(0) }
            .setNegativeButton("انصراف", null)
            .show()
    }

    // ---------- شبیه‌ساز ----------
    private fun showSimulator() {
        val src = zipSource()
        if (src.isBlank()) { toast("هنوز کدی نوشته نشده"); return }
        val key = apiKey()
        val online = mode == 1 && key.isNotBlank()
        if (!online && !modelReady) { toast("برای شبیه‌ساز، مدل محلی یا کلید API لازم است"); return }
        if (simBusy) { toast("شبیه‌ساز در حال ساخت است"); return }
        simBusy = true
        logLine("◆ ساخت شبیه‌ساز برنامه (ممکن است چند دقیقه طول بکشد)...")
        Thread {
            try {
                val sys = "You are a UI prototyper. Output ONE complete self-contained HTML file (inline CSS and JS, no external resources, portrait phone layout about 360px wide) that simulates how the Android app defined by this Java code looks and behaves. Reproduce the screens, texts, buttons and their logic. Output only the HTML."
                val prompt = "Java code:\n" + src.take(if (online) 12000 else 3000)
                val noop: (String) -> Unit = { }
                val out = if (online) CloudLlm.askStream(key, sys, prompt, noop) else llm.askStream(sys, prompt, noop)
                val html = out.trim().replace(Regex("^```[a-zA-Z]*\\s*"), "").replace(Regex("```\\s*\$"), "")
                logLine("✓ شبیه‌ساز آماده شد.")
                runOnUiThread { openSim(html) }
            } catch (t: Throwable) {
                logLine("خطا در شبیه‌ساز: " + t.message)
            } finally {
                simBusy = false
            }
        }.start()
    }

    private fun openSim(html: String) {
        val wv = WebView(this)
        wv.settings.javaScriptEnabled = true
        wv.settings.blockNetworkLoads = true
        wv.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        val dlg = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val close = btn("بستن شبیه‌ساز")
        box.addView(close, LinearLayout.LayoutParams(-1, -2))
        box.addView(wv, LinearLayout.LayoutParams(-1, 0, 1f))
        close.setOnClickListener { dlg.dismiss() }
        dlg.setContentView(box)
        dlg.show()
    }

    // ---------- ساخت APK با Termux ----------
    private fun manifestXml(appId: String) = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
        "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"" + appId + "\">\n" +
        "    <application android:label=\"برنامه ساخته‌شده\" android:theme=\"@android:style/Theme.Material.Light.NoActionBar\">\n" +
        "        <activity android:name=\"com.example.generated.MainActivity\" android:exported=\"true\">\n" +
        "            <intent-filter>\n" +
        "                <action android:name=\"android.intent.action.MAIN\" />\n" +
        "                <category android:name=\"android.intent.category.LAUNCHER\" />\n" +
        "            </intent-filter>\n" +
        "        </activity>\n" +
        "    </application>\n" +
        "</manifest>\n"

    private fun buildScript(b64: String) = listOf(
        "set -e",
        "W=\"\$HOME/coder-build\"; rm -rf \"\$W\"; mkdir -p \"\$W\"; cd \"\$W\"",
        "echo '" + b64 + "' | base64 -d > p.zip",
        "unzip -q p.zip -d proj",
        "AJ=\"\$PREFIX/share/aapt/android.jar\"",
        "[ -f \"\$AJ\" ] || AJ=\"\$(find \"\$PREFIX\" -name android.jar 2>/dev/null | head -n 1)\"",
        "[ -n \"\$AJ\" ] || { echo 'android.jar not found; reinstall tools' >&2; exit 3; }",
        "mkdir -p classes",
        "ecj -source 1.8 -target 1.8 -nowarn -cp \"\$AJ\" -d classes \$(find proj/src -name '*.java')",
        "if command -v d8 >/dev/null 2>&1; then d8 --lib \"\$AJ\" --min-api 26 --output . \$(find classes -name '*.class'); else dx --dex --output=classes.dex classes; fi",
        "VC=\"\$(( \$(date +%s) / 60 ))\"",
        "aapt2 link -o base.apk -I \"\$AJ\" --manifest proj/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 29 --version-code \"\$VC\" --version-name \"1.\$VC\"",
        "zip -q -j base.apk classes.dex",
        "KS=\"\$HOME/.coder-ks.jks\"",
        "[ -f \"\$KS\" ] || keytool -genkeypair -keystore \"\$KS\" -storepass android -keypass android -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Coder' >/dev/null 2>&1",
        "apksigner sign --ks \"\$KS\" --ks-pass pass:android --key-pass pass:android --out app.apk base.apk",
        "cp app.apk /sdcard/Download/coder-app.apk 2>/dev/null || true",
        "echo APKB64:",
        "base64 -w0 app.apk",
        "echo"
    ).joinToString("\n")

    private val setupScript = listOf(
        "set -e",
        "export DEBIAN_FRONTEND=noninteractive",
        "apt-get update -y",
        "apt-get install -y -o Dpkg::Options::=--force-confold openjdk-17 aapt2 dx ecj apksigner zip unzip",
        "AJ=\"\$(find \"\$PREFIX\" -name android.jar 2>/dev/null | head -n 1)\"",
        "if [ -z \"\$AJ\" ]; then apt-get install -y -o Dpkg::Options::=--force-confold aapt; fi",
        "echo SETUP_OK"
    ).joinToString("\n")

    private fun hasTermuxPerm() = checkSelfPermission(TermuxBuilder.PERM) == PackageManager.PERMISSION_GRANTED

    private fun runTermux(script: String, tag: Int): Boolean {
        if (!TermuxBuilder.isInstalled(this)) { toast("Termux نصب نیست"); return false }
        if (!hasTermuxPerm()) {
            toast("اول دکمه‌ی «دسترسی اجرای دستور» را بزن و اجازه بده")
            return false
        }
        return try {
            TermuxBuilder.run(this, script, tag)
            true
        } catch (t: Throwable) {
            toast("اجرای Termux ناموفق: " + t.message)
            false
        }
    }

    private fun makeBuildZip(files: Map<String, String>): ByteArray {
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z ->
            z.putNextEntry(ZipEntry("AndroidManifest.xml"))
            z.write(manifestXml(curAppId).toByteArray())
            z.closeEntry()
            for ((p, b) in files) {
                z.putNextEntry(ZipEntry(p))
                z.write(b.toByteArray())
                z.closeEntry()
            }
        }
        return bo.toByteArray()
    }

    private fun sendBuild() {
        logLine("◆ ارسال پروژه به Termux (تلاش " + attempt + " از ۳)...")
        val b64 = Base64.encodeToString(makeBuildZip(curFiles), Base64.NO_WRAP)
        if (b64.length > 110000) { logLine("پروژه برای ساخت مستقیم بزرگ است."); building = false; return }
        if (!runTermux(buildScript(b64), 2)) building = false
    }

    private fun buildApk() {
        if (building) { toast("یک ساخت در حال انجام است"); return }
        val src = if (real) finalCode.ifBlank { realText } else lines.take(i).joinToString("\n")
        val files = normalize(splitFiles(src))
        if (files.values.none { it.contains("class MainActivity") }) {
            toast("کد پروژه کلاس MainActivity (جاوا) ندارد؛ APK ساخته نمی‌شود")
            return
        }
        curFiles = files
        if (curAppId.isBlank()) curAppId = newAppId()
        attempt = 1
        building = true
        sendBuild()
    }

    private fun onTermuxResult(tag: Int, code: Int, out: String, err: String, errmsg: String?) {
        if (tag == 1) {
            if (out.contains("SETUP_OK")) logLine("✓ ابزارهای ساخت نصب شدند.")
            else logLine("✗ نصب ابزار ناموفق:\n" + (err + "\n" + out + (errmsg ?: "")).trim().takeLast(700))
            return
        }
        if (tag != 2) return
        if (out.contains("APKB64:")) {
            try {
                val b = Base64.decode(out.substringAfter("APKB64:").trim(), Base64.DEFAULT)
                val f = File(getExternalFilesDir(null), "app-debug.apk")
                f.writeBytes(b)
                logLine("✓ APK ساخته شد (" + (b.size / 1024) + " کیلوبایت). یک کپی هم در Downloads به نام coder-app.apk هست.")
                building = false
                installApk(f)
                return
            } catch (t: Throwable) {
                logLine("خطا در خواندن APK: " + t.message)
            }
        }
        val e = (err + "\n" + out + "\n" + (errmsg ?: "")).trim().takeLast(1500)
        logLine("✗ ساخت ناموفق (کد " + code + "):\n" + e.take(900))
        if (attempt >= 3) { logLine("بعد از ۳ تلاش ساخت موفق نشد."); building = false; return }
        logLine("◆ ایجنت رفع‌کننده خطا را اصلاح می‌کند...")
        Thread {
            try {
                val fixed = askFix(curFiles, e)
                if (fixed == null || fixed.isEmpty()) {
                    logLine("اصلاح خودکار ممکن نشد؛ مدل محلی یا کلید API لازم است.")
                    building = false
                } else {
                    curFiles = curFiles + fixed
                    attempt++
                    runOnUiThread { sendBuild() }
                }
            } catch (t: Throwable) {
                logLine("خطا در اصلاح: " + t.message)
                building = false
            }
        }.start()
    }

    private fun apiKey(): String = getSharedPreferences("cfg", MODE_PRIVATE).getString("key", "") ?: ""

    private fun toggleDownload() {
        if (dl) { dl = false; return }
        val sel = modelSp.selectedItemPosition
        val id = modelIds[sel]
        val installed = getSharedPreferences("cfg", MODE_PRIVATE).getString("model_id", "") ?: ""
        if (modelReady && installed == id) { toast("این مدل از قبل آماده است"); return }
        val part = File(filesDir, "model-" + id + ".part")
        val need = modelSizes[sel] + 300_000_000L - (if (part.exists()) part.length() else 0L)
        if (filesDir.usableSpace < need) { toast("فضای خالی کافی نیست؛ حدود " + (need shr 30) + " گیگ لازم است"); return }
        dl = true
        dlBtn.text = "توقف دانلود"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Thread {
            try {
                download(part, modelUrls[sel], id)
            } catch (t: Throwable) {
                runOnUiThread { mdlT.text = "دانلود قطع شد: " + t.message + " (دوباره بزن تا ادامه پیدا کند)" }
            } finally {
                dl = false
                runOnUiThread {
                    dlBtn.text = "دانلود مدل انتخاب‌شده"
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }.start()
    }

    private fun download(part: File, url: String, id: String) {
        var have = if (part.exists()) part.length() else 0L
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 30000
        if (have > 0L) c.setRequestProperty("Range", "bytes=$have-")
        c.connect()
        val code = c.responseCode
        if (code == 416) { finishDownload(part, id); return }
        if (code != 200 && code != 206) throw RuntimeException("پاسخ سرور: $code")
        if (code == 200) have = 0L
        val total = have + c.contentLengthLong
        c.inputStream.use { inp ->
            FileOutputStream(part, code == 206).use { out ->
                val buf = ByteArray(1 shl 16)
                var n = 0
                var got = have
                var last = 0L
                while (dl && inp.read(buf).also { n = it } > 0) {
                    out.write(buf, 0, n)
                    got += n
                    val now = SystemClock.elapsedRealtime()
                    if (now - last > 700) {
                        last = now
                        val pc = if (total > 0) (got * 100 / total).toInt() else 0
                        val mb = got shr 20
                        val tm = total shr 20
                        runOnUiThread { mdlT.text = "دانلود: " + pc + "٪ (" + mb + " از " + tm + " مگابایت)" }
                    }
                }
            }
        }
        if (!dl) {
            runOnUiThread { mdlT.text = "دانلود متوقف شد؛ دوباره بزن تا ادامه پیدا کند." }
            return
        }
        if (total > 0 && part.length() < total) throw RuntimeException("فایل ناقص است")
        finishDownload(part, id)
    }

    private fun finishDownload(part: File, id: String) {
        llm.close()
        modelReady = false
        llm.modelFile.delete()
        part.renameTo(llm.modelFile)
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putString("model_id", id).apply()
        loadModel()
    }

    private fun pickModel() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
        }, 77)
    }

    override fun onActivityResult(r: Int, c: Int, d: Intent?) {
        super.onActivityResult(r, c, d)
        val u = d?.data ?: return
        if (c != RESULT_OK) return
        if (r == 78) { writeZip(u); return }
        if (r != 77) return
        mdlT.text = "در حال کپی مدل..."
        Thread {
            try {
                modelReady = false
                llm.close()
                contentResolver.openInputStream(u)!!.use { inp ->
                    llm.modelFile.outputStream().use { out ->
                        val buf = ByteArray(1 shl 20)
                        var n = 0
                        var tot = 0L
                        var shown = 0L
                        while (inp.read(buf).also { n = it } > 0) {
                            out.write(buf, 0, n)
                            tot += n
                            if (tot - shown > (100L shl 20)) {
                                shown = tot
                                val m = tot shr 20
                                runOnUiThread { mdlT.text = "کپی مدل: " + m + " مگابایت" }
                            }
                        }
                    }
                }
                loadModel()
            } catch (t: Throwable) {
                llm.modelFile.delete()
                runOnUiThread { mdlT.text = "خطا در کپی مدل: " + t.message }
            }
        }.start()
    }

    private fun loadModel() {
        runOnUiThread { mdlT.text = "در حال بارگذاری مدل..." }
        Thread {
            try {
                llm.load()
                modelReady = true
                runOnUiThread { mdlT.text = "مدل آماده است (آفلاین، " + llm.backendName + ")." }
            } catch (t: Throwable) {
                modelReady = false
                runOnUiThread { mdlT.text = "خطا در بارگذاری مدل: " + t.message }
            }
        }.start()
    }

    override fun onRequestPermissionsResult(rc: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(rc, perms, res)
        if (rc == 5 && (res.isEmpty() || res[0] != PackageManager.PERMISSION_GRANTED)) {
            toast("از تنظیمات برنامه، دسترسی «اجرای دستور در Termux» را روشن کن")
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName)))
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(30), dp(14), dp(14))
        }

        val head = card()
        val hr = LinearLayout(this)
        hr.gravity = Gravity.CENTER_VERTICAL
        hr.addView(ImageView(this).apply { setImageResource(R.drawable.logo) }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(8) })
        hr.addView(label("کدنویس هوشمند", 18f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        status = label("آماده", 13f, MUT)
        hr.addView(status)
        head.addView(hr)
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ACC)
            max = 100
        }
        head.addView(bar, LinearLayout.LayoutParams(-1, dp(12)).apply { topMargin = dp(8); bottomMargin = dp(4) })
        val pr = LinearLayout(this)
        pct = label("0٪", 13f, MUT)
        eta = label("زمان تقریبی: —", 13f, MUT)
        pr.addView(pct, LinearLayout.LayoutParams(0, -2, 1f))
        pr.addView(eta)
        head.addView(pr)
        root.addView(head)

        val c1 = card()
        c1.addView(label("پروژه", 14f, TX, true))
        projAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, projNames)
        proj = Spinner(this).apply { adapter = projAdapter }
        c1.addView(proj)
        val openB = btn("باز کردن پروژه")
        val delB = btn("حذف پروژه")
        c1.addView(row(openB, delB))
        openB.setOnClickListener { openProject() }
        delB.setOnClickListener { deleteProject() }
        idea = EditText(this).apply { hint = "ایده‌ات را بنویس"; minLines = 2; gravity = Gravity.TOP or Gravity.START }
        c1.addView(idea)
        val go = btn("شروع", true)
        pz = btn("مکث")
        val rs = btn("از نو")
        c1.addView(row(go, pz, rs))
        root.addView(c1)

        val c2 = card()
        c2.addView(label("حالت کار", 14f, TX, true))
        mOff = btn("آفلاین"); mOn = btn("آنلاین")
        c2.addView(row(mOff, mOn))
        mTxt = label("", 12f, MUT)
        c2.addView(mTxt)
        keyEt = EditText(this).apply {
            hint = "کلید API کلاد (اختیاری)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(this@MainActivity.getSharedPreferences("cfg", MODE_PRIVATE).getString("key", ""))
        }
        c2.addView(keyEt)
        val saveKey = btn("ذخیره کلید")
        c2.addView(row(saveKey))
        saveKey.setOnClickListener {
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putString("key", keyEt.text.toString().trim()).apply()
            toast("کلید ذخیره شد")
        }
        root.addView(c2)

        val ct = card()
        ct.addView(label("ساخت APK روی گوشی (با Termux)", 14f, TX, true))
        tmxT = label("یک‌بار این دستور را داخل Termux بزن، بعد Termux را ببند و دوباره باز کن:\nmkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties\nسپس دو دکمه‌ی زیر را به ترتیب بزن. برنامه‌های ساخته‌شده با جاوا هستند.", 12f, MUT)
        ct.addView(tmxT)
        val permB = btn("۱. دسترسی اجرای دستور در Termux")
        val setupB = btn("۲. آماده‌سازی ابزارها (یک‌بار، چند دقیقه)")
        ct.addView(row(permB))
        ct.addView(row(setupB))
        root.addView(ct)
        permB.setOnClickListener {
            if (hasTermuxPerm()) toast("دسترسی قبلاً داده شده")
            else requestPermissions(arrayOf(TermuxBuilder.PERM), 5)
        }
        setupB.setOnClickListener {
            if (runTermux(setupScript, 1)) logLine("◆ نصب ابزارها در Termux شروع شد؛ چند دقیقه صبر کن...")
        }

        val cm = card()
        cm.addView(label("مدل هوش مصنوعی محلی", 14f, TX, true))
        mdlT = label("مدلی انتخاب نشده؛ حالت نمایشی فعال است.", 12f, MUT)
        cm.addView(mdlT)
        modelSp = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Gemma 4 E4B ـ پیشرفته‌تر (حدود ۳.۷ گیگ)", "Gemma 4 E2B ـ سبک‌تر (حدود ۲.۶ گیگ)"))
        }
        cm.addView(modelSp)
        dlBtn = btn("دانلود مدل انتخاب‌شده", true)
        cm.addView(row(dlBtn))
        val pick = btn("انتخاب فایل مدل از حافظه (.litertlm)")
        cm.addView(row(pick))
        root.addView(cm)
        pick.setOnClickListener { pickModel() }
        dlBtn.setOnClickListener { toggleDownload() }

        val c5 = card()
        c5.addView(label("پردازنده‌ی گوشی", 14f, TX, true))
        tvCpu = label("—", 20f, TX, true); tvRam = label("—", 20f, TX, true); tvTmp = label("—", 20f, TX, true)
        fun stat(v: TextView, n: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(v); addView(label(n, 12f, MUT))
        }
        val gr = LinearLayout(this)
        gr.addView(stat(tvCpu, "CPU اپ"), LinearLayout.LayoutParams(0, -2, 1f))
        gr.addView(stat(tvRam, "حافظه"), LinearLayout.LayoutParams(0, -2, 1f))
        gr.addView(stat(tvTmp, "دما"), LinearLayout.LayoutParams(0, -2, 1f))
        c5.addView(gr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        val lr = LinearLayout(this)
        lr.addView(label("حد مصرف گوشی", 13f, MUT), LinearLayout.LayoutParams(0, -2, 1f))
        limV = label("100٪", 14f, TX, true)
        lr.addView(limV)
        c5.addView(lr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        val sk = SeekBar(this).apply { min = 30; max = 100; progress = 100 }
        sk.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { lim = p; limV.text = "${p}٪"; render() }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        c5.addView(sk)
        limT = label("", 12f, MUT)
        c5.addView(limT)
        root.addView(c5)

        val c3 = card()
        val ar = LinearLayout(this)
        ar.addView(label("ایجنت‌ها", 14f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        val ta = btn("دیدن کار ایجنت‌ها")
        ar.addView(ta)
        c3.addView(ar)
        preciseSw = Switch(this).apply { text = "حالت دقیق (همه‌ی ۱۰ ایجنت)"; isChecked = true }
        c3.addView(preciseSw)
        val cr = LinearLayout(this)
        val cr2 = LinearLayout(this)
        for (k in roles.indices) {
            val c = label("○ " + roles[k], 12f, MUT)
            chips.add(c)
            (if (k < 4) cr else cr2).addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        c3.addView(cr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        c3.addView(cr2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        alog = label("هنوز کاری شروع نشده.", 11f, CODETX).apply {
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        als = ScrollView(this).apply {
            background = GradientDrawable().apply { setColor(CODEBG); cornerRadius = dp(10).toFloat() }
            visibility = View.GONE
            addView(alog)
        }
        c3.addView(als, LinearLayout.LayoutParams(-1, dp(220)).apply { topMargin = dp(8) })
        root.addView(c3)

        val c4 = card()
        val kr = LinearLayout(this)
        kr.addView(label("کدها", 14f, TX, true), LinearLayout.LayoutParams(0, -2, 1f))
        val fs = btn("تمام‌صفحه")
        kr.addView(fs)
        c4.addView(kr)
        code = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f; setTextColor(CODETX)
            textDirection = View.TEXT_DIRECTION_LTR
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        val cs = ScrollView(this).apply {
            background = GradientDrawable().apply { setColor(CODEBG); cornerRadius = dp(10).toFloat() }
            addView(code)
        }
        codeSv = cs
        c4.addView(cs, LinearLayout.LayoutParams(-1, dp(320)).apply { topMargin = dp(8) })
        root.addView(c4)

        doneCard = card()
        doneCard.visibility = View.GONE
        doneCard.addView(label("پروژه آماده است", 14f, TX, true))
        val zip = btn("ذخیره ZIP", true)
        val rv = btn("بازبینی با کلاد")
        val apkB = btn("ساخت APK", true)
        doneCard.addView(row(zip, rv))
        doneCard.addView(row(apkB))
        val simB = btn("شبیه‌ساز برنامه")
        doneCard.addView(row(simB))
        simB.setOnClickListener { showSimulator() }
        apkB.setOnClickListener { buildApk() }
        root.addView(doneCard)

        setContentView(ScrollView(this).apply { setBackgroundColor(BG); addView(root) })

        go.setOnClickListener {
            if (running) return@setOnClickListener
            val resume = started && (if (real) realStage < roles.size else i < lines.size)
            if (!resume) {
                reset()
                val t = idea.text.toString().ifBlank { "بدون عنوان" }
                val key = apiKey()
                if (mode == 1 && key.isBlank()) toast("کلید API نداری؛ از مدل محلی استفاده می‌شود.")
                val pd = projDirs.getOrNull(proj.selectedItemPosition)
                val existing = if (pd != null) projectText(pd) else ""
                val topic = if (existing.isNotBlank()) "Existing project files:\n" + existing.take(if (mode == 1 && key.isNotBlank()) 8000 else 2500) + "\nChange request: " + t else t
                if (modelReady || (mode == 1 && key.isNotBlank())) { real = true; startAgents(topic, t, pd) }
                else lines = demo(t, proj.selectedItem.toString())
            }
            started = true; running = true
            pz.text = "مکث"
            if (!real) { h.removeCallbacks(tick); h.post(tick) }
            render()
        }
        pz.setOnClickListener {
            if (!started || (!real && i >= lines.size) || (real && realStage >= roles.size)) return@setOnClickListener
            running = !running
            pz.text = if (running) "مکث" else "ادامه"
            if (running && !real) h.post(tick)
            render()
        }
        rs.setOnClickListener { reset() }
        mOff.setOnClickListener { setMode(0) }
        mOn.setOnClickListener { setMode(1) }
        ta.setOnClickListener {
            als.visibility = if (als.visibility == View.GONE) View.VISIBLE else View.GONE
        }
        fs.setOnClickListener {
            val tv = TextView(this).apply {
                text = code.text
                typeface = Typeface.MONOSPACE
                setTextColor(CODETX)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                textDirection = View.TEXT_DIRECTION_LTR
            }
            Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
                setContentView(ScrollView(this@MainActivity).apply { addView(tv) })
                show()
            }
        }
        zip.setOnClickListener { saveZip() }
        rv.setOnClickListener { review() }

        setMode(0)
        h.post(hw)
        refreshProjects(0)
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                val b = i?.getBundleExtra("result")
                onTermuxResult(
                    i?.getIntExtra("tag", 0) ?: 0,
                    b?.getInt("exitCode", -1) ?: -1,
                    b?.getString("stdout") ?: "",
                    b?.getString("stderr") ?: "",
                    b?.getString("errmsg")
                )
            }
        }, IntentFilter(TermuxBuilder.ACTION_RESULT), Context.RECEIVER_NOT_EXPORTED)
        if (llm.hasModel()) loadModel()
        else if (filesDir.listFiles()?.any { it.name.endsWith(".part") } == true)
            mdlT.text = "یک دانلود نیمه‌کاره هست؛ دکمه‌ی دانلود را بزن تا ادامه پیدا کند."
    }
}
