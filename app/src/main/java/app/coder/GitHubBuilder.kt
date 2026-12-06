package app.coder

import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class GitHubBuilder(private val tok: String) {
    private val api = "https://api.github.com"

    private fun conn(method: String, url: String, follow: Boolean, auth: Boolean): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.instanceFollowRedirects = follow
        c.connectTimeout = 20000
        c.readTimeout = 120000
        if (auth) {
            c.setRequestProperty("Authorization", "Bearer " + tok)
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        return c
    }

    private fun call(method: String, path: String, body: JSONObject? = null): Pair<Int, String> {
        val c = conn(method, api + path, true, true)
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
        }
        val code = c.responseCode
        val st = if (code in 200..399) c.inputStream else c.errorStream
        return Pair(code, st?.bufferedReader()?.use { it.readText() } ?: "")
    }

    private fun redirectBytes(path: String): ByteArray {
        val c = conn("GET", api + path, false, true)
        val code = c.responseCode
        val loc = c.getHeaderField("Location")
        if (code !in 300..399 || loc == null) throw RuntimeException("دریافت فایل ناموفق: " + code)
        val d = conn("GET", loc, true, false)
        if (d.responseCode !in 200..299) throw RuntimeException("دانلود ناموفق: " + d.responseCode)
        return d.inputStream.use { it.readBytes() }
    }

    fun login(): String {
        val (c, s) = call("GET", "/user")
        if (c != 200) throw RuntimeException("توکن نامعتبر است (" + c + ")")
        return JSONObject(s).getString("login")
    }

    fun createRepo(name: String) {
        val (c, s) = call("POST", "/user/repos", JSONObject().put("name", name).put("private", true))
        if (c != 201 && c != 422) throw RuntimeException("ساخت مخزن ناموفق: " + c + " " + s.take(150))
    }

    fun putFile(user: String, repo: String, path: String, bytes: ByteArray) {
        val p = "/repos/" + user + "/" + repo + "/contents/" + path
        var last = 0
        for (t in 1..3) {
            val (gc, gs) = call("GET", p)
            val body = JSONObject().put("message", "update").put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
            if (gc == 200) body.put("sha", JSONObject(gs).getString("sha"))
            val (c, _) = call("PUT", p, body)
            if (c == 200 || c == 201) return
            last = c
            if (c == 409 || c == 422) Thread.sleep(1500) else throw RuntimeException("آپلود ناموفق: " + path + " (" + c + ")")
        }
        if (last != 422) throw RuntimeException("آپلود ناموفق: " + path + " (" + last + ")")
    }

    private fun defaultBranch(user: String, repo: String): String {
        val (c, s) = call("GET", "/repos/" + user + "/" + repo)
        return if (c == 200) JSONObject(s).optString("default_branch", "main") else "main"
    }

    fun dispatch(user: String, repo: String) {
        val ref = defaultBranch(user, repo)
        for (t in 1..6) {
            val (c, _) = call("POST", "/repos/" + user + "/" + repo + "/actions/workflows/build.yml/dispatches", JSONObject().put("ref", ref))
            if (c == 204) return
            Thread.sleep(4000)
        }
        throw RuntimeException("شروع ساخت ناموفق (توکن باید دسترسی workflow داشته باشد)")
    }

    fun latestRunId(user: String, repo: String): Long {
        val (c, s) = call("GET", "/repos/" + user + "/" + repo + "/actions/runs?per_page=1")
        if (c != 200) return 0L
        val a = JSONObject(s).optJSONArray("workflow_runs") ?: return 0L
        return if (a.length() > 0) a.getJSONObject(0).getLong("id") else 0L
    }

    fun waitRun(user: String, repo: String, before: Long, log: (String) -> Unit): Pair<Long, String> {
        val t0 = System.currentTimeMillis()
        var n = 0
        while (System.currentTimeMillis() - t0 < 30 * 60 * 1000L) {
            Thread.sleep(8000)
            n++
            val (c, s) = call("GET", "/repos/" + user + "/" + repo + "/actions/runs?per_page=1")
            if (c != 200) continue
            val a = JSONObject(s).optJSONArray("workflow_runs")
            if (a == null || a.length() == 0) continue
            val r = a.getJSONObject(0)
            val id = r.getLong("id")
            if (id <= before) continue
            if (r.optString("status") == "completed") return Pair(id, r.optString("conclusion"))
            if (n % 4 == 0) log("… هنوز در حال ساخت (" + (n * 8) + " ثانیه)")
        }
        throw RuntimeException("ساخت بیش از ۳۰ دقیقه طول کشید")
    }

    fun apkBytes(user: String, repo: String, runId: Long): ByteArray {
        val (c, s) = call("GET", "/repos/" + user + "/" + repo + "/actions/runs/" + runId + "/artifacts")
        if (c != 200) throw RuntimeException("دریافت artifact ناموفق: " + c)
        val arts = JSONObject(s).getJSONArray("artifacts")
        if (arts.length() == 0) throw RuntimeException("artifact پیدا نشد")
        val aid = arts.getJSONObject(0).getLong("id")
        val z = redirectBytes("/repos/" + user + "/" + repo + "/actions/artifacts/" + aid + "/zip")
        ZipInputStream(ByteArrayInputStream(z)).use { zi ->
            var e = zi.nextEntry
            while (e != null) {
                if (e.name.endsWith(".apk")) return zi.readBytes()
                e = zi.nextEntry
            }
        }
        throw RuntimeException("فایل APK داخل artifact نبود")
    }

    fun failureLog(user: String, repo: String, runId: Long): String {
        val (c, s) = call("GET", "/repos/" + user + "/" + repo + "/actions/runs/" + runId + "/jobs")
        if (c != 200) return "(لاگ در دسترس نیست)"
        val jobs = JSONObject(s).getJSONArray("jobs")
        if (jobs.length() == 0) return "(کاری پیدا نشد)"
        val jid = jobs.getJSONObject(0).getLong("id")
        val raw = String(redirectBytes("/repos/" + user + "/" + repo + "/actions/jobs/" + jid + "/logs"))
        val all = raw.lines()
        val re = Regex("e: |error:|What went wrong|Unresolved|Execution failed|FAILED|Caused by")
        val hit = all.filter { re.containsMatchIn(it) }.map { it.substringAfter("Z ").take(300) }
        return (if (hit.isNotEmpty()) hit else all.takeLast(40)).take(40).joinToString("\n")
    }
}
