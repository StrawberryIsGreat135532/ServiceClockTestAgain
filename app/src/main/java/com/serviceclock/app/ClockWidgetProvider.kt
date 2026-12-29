package com.serviceclock.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Process
import android.widget.RemoteViews

class ClockWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val ACTION_H = "com.serviceclock.app.TAP_H"
        private const val ACTION_M = "com.serviceclock.app.TAP_M"
        private const val ACTION_D = "com.serviceclock.app.TAP_D"
        private const val PREFS = "sc_prefs"
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_service_clock)
            views.setOnClickPendingIntent(R.id.clock_hour, tapIntent(context, ACTION_H, 1))
            views.setOnClickPendingIntent(R.id.clock_minute, tapIntent(context, ACTION_M, 2))
            views.setOnClickPendingIntent(R.id.clock_date, tapIntent(context, ACTION_D, 3))
            manager.updateAppWidget(id, views)
        }
    }

    private fun tapIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, ClockWidgetProvider::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val letter = when (intent.action) {
            ACTION_H -> "H"
            ACTION_M -> "M"
            ACTION_D -> "D"
            else -> return
        }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastMs = prefs.getLong("last_tap_ms", 0L)
        var seq = if (now - lastMs > 4000L) "" else (prefs.getString("seq", "") ?: "")
        seq = (seq + letter).takeLast(4)

        if (seq == "DDDD") {
            prefs.edit().putString("seq", "").putLong("last_tap_ms", 0L).apply()
            val setup = Intent(context, SetupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(setup)
            return
        }

        if (seq == "HMDH") {
            prefs.edit().putString("seq", "").putLong("last_tap_ms", 0L).apply()
            val currentUser = Process.myUid() / 100000
            val targetUser = prefs.getInt("target_user_id", 10)
            val pending = goAsync()
            Thread {
                try {
                    if (currentUser == 0) {
                        DaemonClient.send("SWITCH $targetUser")
                    } else {
                        DaemonClient.send("LOCK_EXIT $currentUser")
                    }
                } finally {
                    pending.finish()
                }
            }.start()
            return
        }

        prefs.edit().putString("seq", seq).putLong("last_tap_ms", now).apply()
    }
}
