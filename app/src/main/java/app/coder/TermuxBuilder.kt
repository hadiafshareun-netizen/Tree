package app.coder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object TermuxBuilder {
    const val TERMUX = "com.termux"
    const val ACTION_RESULT = "app.coder.TERMUX_RESULT"
    const val PERM = "com.termux.permission.RUN_COMMAND"
    private const val HOME = "/data/data/com.termux/files/home"
    private const val BASH = "/data/data/com.termux/files/usr/bin/bash"

    fun isInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(TERMUX, 0)
        true
    } catch (e: Exception) {
        false
    }

    fun run(ctx: Context, script: String, tag: Int) {
        val resultIntent = Intent(ACTION_RESULT).setPackage(ctx.packageName).putExtra("tag", tag)
        val pi = PendingIntent.getBroadcast(ctx, tag, resultIntent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val i = Intent("com.termux.RUN_COMMAND")
        i.setClassName(TERMUX, "com.termux.app.RunCommandService")
        i.putExtra("com.termux.RUN_COMMAND_PATH", BASH)
        i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script))
        i.putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
        i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        i.putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pi)
        ctx.startService(i)
    }
}
