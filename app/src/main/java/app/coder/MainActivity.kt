package app.coder

import android.app.Activity
import android.app.ActivityManager
import android.app.Dialog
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
    private val roles = listOf("برنامه‌ریز", "کدنویس", "تستر", "بازبین")
    private val msgs = listOf(
        "برنامه‌ریز: ایده را به کارهای کوچک تقسیم می‌کند",
        "کدنویس: کد هر قطعه را می‌نویسد",
        "تستر: آزمون‌ها را اجرا می‌کند",
        "بازبین: خطا و امنیت را بررسی می‌کند",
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
    private lateinit var code: TextView
    private lateinit var doneCard: LinearLayout
    private lateinit var tvCpu: TextView
    private lateinit var tvRam: TextView
    private lateinit var tvTmp: TextView
    private lateinit var limV: TextView
    private lateinit var limT: TextView
    private var lim = 70
    private var lastCpu = 0L
    private var lastWall = 0L
    private val llm by lazy { LocalLlm(this) }
    @Volatile private var modelReady = false
    @Volatile private var runId = 0
    private var real = false
    private var realStage = 0
    private var realText = ""
    private lateinit var mdlT: TextView
    private lateinit var dlBtn: Button
    private lateinit var keyEt: EditText
    @Volatile private var dl = false
    private val modelUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"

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
            done = realStage >= 4 && !running
            p = minOf(100, realStage * 25)
        } else {
            val total = lines.size
            p = if (total == 0) 0 else i * 100 / total
            done = total > 0 && i >= total && !running
        }
        val stage = if (done) 4 else if (real) minOf(3, realStage) else when { p < 20 -> 0; p < 65 -> 1; p < 88 -> 2; else -> 3 }
        bar.progress = p
        pct.text = "${p}٪"
        val base = if (mode == 0) 45 else 18
        val rem = maxOf(1, (base * 100 / lim) * (100 - p) / 100)
        limT.text = "با این حد، ساخت کل پروژه حدود ${base * 100 / lim} دقیقه طول می‌کشد."
        eta.text = if (done) "تمام شد" else "زمان تقریبی: $rem دقیقه"
        status.text = when { done -> "تمام شد"; running -> "در حال کار"; started -> "متوقف"; else -> "آماده" }
        for (k in 0..3) {
            val mark: String; val col: Int
            if (done || k < stage) { mark = "✓ "; col = OK }
            else if (k == stage && started) { mark = "● "; col = ACC }
            else { mark = "○ "; col = MUT }
            chips[k].text = mark + roles[k]
            chips[k].setTextColor(col)
        }
        if (started && stage != lastStage) {
            lastStage = stage
            logs.add(msgs[stage])
            alog.text = logs.joinToString("\n")
        }
        code.text = codeText().ifBlank { "// کدها اینجا نوشته می‌شوند" }
        doneCard.visibility = if (done) View.VISIBLE else View.GONE
    }

    private fun reset() {
        h.removeCallbacks(tick)
        runId++; real = false; realStage = 0; realText = ""
        running = false; started = false; i = 0; lines = listOf(); lastStage = -1
        logs.clear(); alog.text = "هنوز کاری شروع نشده."
        pz.text = "مکث"
        render()
    }

    private fun saveZip() {
        if (codeText().isBlank()) { toast("هنوز کدی نوشته نشده"); return }
        val f = File(getExternalFilesDir(null), "project.zip")
        ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("Main.kt"))
            z.write(codeText().toByteArray())
            z.closeEntry()
        }
        toast("ZIP ذخیره شد: " + f.absolutePath)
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

    private fun startAgents(topic: String) {
        val id = ++runId
        val key = apiKey()
        val online = mode == 1 && key.isNotBlank()
        Thread {
            try {
                var plan = ""; var codeOut = ""; var test = ""
                for (k in 0..3) {
                    while (!running && id == runId) Thread.sleep(300)
                    if (id != runId) return@Thread
                    runOnUiThread { realStage = k; render() }
                    val (sys, prompt) = when (k) {
                        0 -> "You are a software planner. Reply in Persian. Split the idea into at most 3 short tasks." to "Idea: $topic"
                        1 -> "You are an expert Kotlin Android developer. Output only code." to "Idea: $topic\nPlan:\n$plan\nWrite the code."
                        2 -> "You are a tester. Reply in Persian. List up to 3 test cases and any bug you see." to "Idea: $topic\nCode:\n$codeOut"
                        else -> "You are a code reviewer. Reply in Persian. Report bugs and security issues briefly." to "Idea: $topic\nCode:\n$codeOut\nTests:\n$test"
                    }
                    val out = if (online) CloudLlm.ask(key, sys, prompt) else llm.ask(sys, prompt)
                    when (k) { 0 -> plan = out; 1 -> codeOut = out; 2 -> test = out }
                    if (id != runId) return@Thread
                    runOnUiThread { realText += "// " + roles[k] + "\n" + out + "\n\n"; render() }
                }
                runOnUiThread { realStage = 4; running = false; pz.text = "مکث"; render() }
            } catch (t: Throwable) {
                runOnUiThread { running = false; toast("خطا در مدل: " + t.message); render() }
            }
        }.start()
    }

    private fun apiKey(): String = getSharedPreferences("cfg", MODE_PRIVATE).getString("key", "") ?: ""

    private fun toggleDownload() {
        if (dl) { dl = false; return }
        if (modelReady) { toast("مدل از قبل آماده است"); return }
        val part = File(filesDir, "model.litertlm.part")
        val need = 2_800_000_000L - (if (part.exists()) part.length() else 0L)
        if (filesDir.usableSpace < need) { toast("فضای خالی کافی نیست؛ حدود ۳ گیگ لازم است"); return }
        dl = true
        dlBtn.text = "توقف دانلود"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Thread {
            try {
                download(part)
            } catch (t: Throwable) {
                runOnUiThread { mdlT.text = "دانلود قطع شد: " + t.message + " (دوباره بزن تا ادامه پیدا کند)" }
            } finally {
                dl = false
                runOnUiThread {
                    dlBtn.text = "دانلود خودکار مدل (حدود ۲.۶ گیگ)"
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }.start()
    }

    private fun download(part: File) {
        var have = if (part.exists()) part.length() else 0L
        val c = URL(modelUrl).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 30000
        if (have > 0L) c.setRequestProperty("Range", "bytes=$have-")
        c.connect()
        val code = c.responseCode
        if (code == 416) { finishDownload(part); return }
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
        finishDownload(part)
    }

    private fun finishDownload(part: File) {
        llm.modelFile.delete()
        part.renameTo(llm.modelFile)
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
        if (r != 77 || c != RESULT_OK) return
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
                runOnUiThread { mdlT.text = "مدل آماده است (آفلاین)." }
            } catch (t: Throwable) {
                modelReady = false
                runOnUiThread { mdlT.text = "خطا در بارگذاری مدل: " + t.message }
            }
        }.start()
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
        proj = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("پروژه‌ی جدید", "فروشگاه آنلاین (به‌روزرسانی)", "دفترچه یادداشت (به‌روزرسانی)"))
        }
        c1.addView(proj)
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

        val cm = card()
        cm.addView(label("مدل هوش مصنوعی محلی", 14f, TX, true))
        mdlT = label("مدلی انتخاب نشده؛ حالت نمایشی فعال است.", 12f, MUT)
        cm.addView(mdlT)
        dlBtn = btn("دانلود خودکار مدل (حدود ۲.۶ گیگ)", true)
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
        limV = label("70٪", 14f, TX, true)
        lr.addView(limV)
        c5.addView(lr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        val sk = SeekBar(this).apply { min = 30; max = 100; progress = 70 }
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
        val cr = LinearLayout(this)
        for (k in 0..3) {
            val c = label("○ " + roles[k], 12f, MUT)
            chips.add(c)
            cr.addView(c, LinearLayout.LayoutParams(0, -2, 1f))
        }
        c3.addView(cr, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        alog = label("هنوز کاری شروع نشده.", 12f, TX).apply { visibility = View.GONE }
        c3.addView(alog, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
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
        c4.addView(cs, LinearLayout.LayoutParams(-1, dp(220)).apply { topMargin = dp(8) })
        root.addView(c4)

        doneCard = card()
        doneCard.visibility = View.GONE
        doneCard.addView(label("پروژه آماده است", 14f, TX, true))
        val zip = btn("ذخیره ZIP", true)
        val rv = btn("بازبینی با کلاد")
        doneCard.addView(row(zip, rv))
        root.addView(doneCard)

        setContentView(ScrollView(this).apply { setBackgroundColor(BG); addView(root) })

        go.setOnClickListener {
            if (running) return@setOnClickListener
            val resume = started && (if (real) realStage < 4 else i < lines.size)
            if (!resume) {
                reset()
                val t = idea.text.toString().ifBlank { "بدون عنوان" }
                val key = apiKey()
                if (mode == 1 && key.isBlank()) toast("کلید API نداری؛ از مدل محلی استفاده می‌شود.")
                if (modelReady || (mode == 1 && key.isNotBlank())) { real = true; startAgents(t) }
                else lines = demo(t, proj.selectedItem.toString())
            }
            started = true; running = true
            pz.text = "مکث"
            if (!real) { h.removeCallbacks(tick); h.post(tick) }
            render()
        }
        pz.setOnClickListener {
            if (!started || (!real && i >= lines.size) || (real && realStage >= 4)) return@setOnClickListener
            running = !running
            pz.text = if (running) "مکث" else "ادامه"
            if (running && !real) h.post(tick)
            render()
        }
        rs.setOnClickListener { reset() }
        mOff.setOnClickListener { setMode(0) }
        mOn.setOnClickListener { setMode(1) }
        ta.setOnClickListener {
            alog.visibility = if (alog.visibility == View.GONE) View.VISIBLE else View.GONE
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
        if (llm.hasModel()) loadModel()
        else if (File(filesDir, "model.litertlm.part").exists())
            mdlT.text = "یک دانلود نیمه‌کاره هست؛ دکمه‌ی دانلود را بزن تا ادامه پیدا کند."
    }
}
