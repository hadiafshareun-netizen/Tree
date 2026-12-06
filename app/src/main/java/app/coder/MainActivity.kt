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
import android.widget.*
import java.io.File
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
    private var running = false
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
        else "مدل آنلاین کار می‌کند؛ سریع‌تر و دقیق‌تر، به اینترنت نیاز دارد."
        render()
    }

    private fun render() {
        val total = lines.size
        val p = if (total == 0) 0 else i * 100 / total
        val done = total > 0 && i >= total && !running
        val stage = if (done) 4 else when { p < 20 -> 0; p < 65 -> 1; p < 88 -> 2; else -> 3 }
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
        code.text = if (i == 0) "// کدها اینجا نوشته می‌شوند" else lines.take(i).joinToString("\n")
        doneCard.visibility = if (done) View.VISIBLE else View.GONE
    }

    private fun reset() {
        h.removeCallbacks(tick)
        running = false; started = false; i = 0; lines = listOf(); lastStage = -1
        logs.clear(); alog.text = "هنوز کاری شروع نشده."
        pz.text = "مکث"
        render()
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

    private fun review() {
        val t = "سلام کلاد، لطفاً این پروژه را بازبینی کن.\n\n" +
            "پروژه: ${proj.selectedItem}\n" +
            "ایده‌ی اصلی: ${idea.text.toString().ifBlank { "(نوشته نشده)" }}\n" +
            "حالت کار: ${if (mode == 0) "آفلاین" else "آنلاین"}\n\n" +
            "کد نوشته‌شده:\n" + lines.take(i).joinToString("\n") + "\n\n" +
            "لطفاً بررسی کن:\n۱. آیا همه‌ی خواسته‌ها پوشش داده شده؟\n۲. خطا یا بخش ناقص کجاست؟\n" +
            "۳. مشکل امنیتی هست؟\n۴. برای اصلاح، یک دستور آماده بده که به اپ بدهم."
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, t)
        }, "ارسال برای کلاد"))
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
        root.addView(c2)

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
            if (lines.isEmpty() || i >= lines.size) {
                reset()
                lines = demo(idea.text.toString().ifBlank { "بدون عنوان" }, proj.selectedItem.toString())
            }
            started = true; running = true
            pz.text = "مکث"
            h.removeCallbacks(tick); h.post(tick)
        }
        pz.setOnClickListener {
            if (!started || i >= lines.size) return@setOnClickListener
            running = !running
            pz.text = if (running) "مکث" else "ادامه"
            if (running) h.post(tick)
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
    }
}
