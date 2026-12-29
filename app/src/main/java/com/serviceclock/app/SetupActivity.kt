package com.serviceclock.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SetupActivity : Activity() {
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val currentUser = Process.myUid() / 100000
        val prefs = getSharedPreferences("sc_prefs", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val title = TextView(this).apply {
            text = "Service Clock Setup (Current User: $currentUser)"
            textSize = 18f
        }
        statusText = TextView(this).apply {
            text = "Tap 'Check Daemon' to test connection."
            setPadding(0, 20, 0, 20)
        }

        fun addBtn(label: String, onClick: () -> Unit) {
            root.addView(Button(this).apply {
                text = label
                setOnClickListener { onClick() }
            })
        }

        root.addView(title)
        root.addView(statusText)

        addBtn("1. Copy Daemon Start Command (for ADB / aShell)") {
            val apkPath = applicationInfo.sourceDir
            val cmd = "CLASSPATH=$apkPath setsid app_process /system/bin com.serviceclock.app.DaemonMain ${DaemonClient.SECRET_TOKEN} >/dev/null 2>&1 &"
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("daemon_cmd", cmd))
            statusText.text = "Copied!\nRun this in ADB or Shizuku shell:\n\n$cmd"
        }

        addBtn("2. Check Daemon (PING + Users)") {
            runBg { "${DaemonClient.send("PING")}\n${DaemonClient.send("MAX_USERS")}\n${DaemonClient.send("LIST_USERS")}" }
        }

        addBtn("3. Create Hidden User ('Amarok')") {
            runBg {
                val res = DaemonClient.send("CREATE_USER Amarok")
                val match = Regex("id\\s+(\\d+)").find(res)
                val uid = match?.groupValues?.get(1)?.toIntOrNull()
                if (uid != null) {
                    prefs.edit().putInt("target_user_id", uid).apply()
                    val inst = DaemonClient.send("INSTALL_SELF $uid")
                    "$res\nSaved user ID: $uid\nInstall self: $inst"
                } else res
            }
        }

        addBtn("4. Hide Quick-Settings User Icon (0)") {
            runBg { DaemonClient.send("HIDE_SWITCHER 0") }
        }

        addBtn("   Show Quick-Settings User Icon (1)") {
            runBg { DaemonClient.send("HIDE_SWITCHER 1") }
        }

        addBtn("5. Test Switch -> Hidden User") {
            val uid = prefs.getInt("target_user_id", 10)
            runBg { DaemonClient.send("SWITCH $uid") }
        }

        addBtn("Finish & Place Clock Widget") {
            val appWidgetId = intent?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, result)
            }
            finish()
        }

        setContentView(ScrollView(this).apply { addView(root) })
        Toast.makeText(this, "Tap Date x4 on widget to reopen Setup", Toast.LENGTH_SHORT).show()
    }

    private fun runBg(block: () -> String) {
        statusText.text = "Running..."
        Thread {
            val res = block()
            runOnUiThread { statusText.text = res }
        }.start()
    }
}
