package com.aravind.stepulse

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private val prefs by lazy {
        getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(143, 23, 63)
        window.navigationBarColor = Color.rgb(255, 241, 245)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        createScreen()
        refreshState()
    }

    private fun createScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(34), dp(28), dp(28))
            setBackgroundColor(Color.rgb(255, 241, 245))
        }

        val logo = TextView(this).apply {
            text = "♥"
            textSize = 42f
            setTextColor(Color.rgb(232, 62, 112))
            gravity = Gravity.CENTER
        }
        root.addView(logo, matchWrap())

        val title = TextView(this).apply {
            text = "StepPulse"
            textSize = 34f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.rgb(143, 23, 63))
            gravity = Gravity.CENTER
        }
        root.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "A little movement, a lot of love."
            textSize = 16f
            setTextColor(Color.rgb(143, 82, 103))
            gravity = Gravity.CENTER
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, dp(42)))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(26), dp(20), dp(26))
            setBackgroundColor(Color.WHITE)
        }
        val interval = TextView(this).apply {
            text = "20"
            textSize = 64f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.rgb(232, 62, 112))
            gravity = Gravity.CENTER
        }
        card.addView(interval, matchWrap())
        val minutes = TextView(this).apply {
            text = "MINUTES BETWEEN WALKS"
            textSize = 12f
            letterSpacing = 0.12f
            setTextColor(Color.rgb(143, 82, 103))
            gravity = Gravity.CENTER
        }
        card.addView(minutes, LinearLayout.LayoutParams(-1, dp(30)))
        val hint = TextView(this).apply {
            text = "A gentle reminder to stand up, stretch, and take a short walk."
            textSize = 15f
            setTextColor(Color.rgb(92, 65, 76))
            gravity = Gravity.CENTER
        }
        card.addView(hint, LinearLayout.LayoutParams(-1, dp(58)))
        val cardParams = LinearLayout.LayoutParams(-1, dp(230)).apply {
            topMargin = dp(28)
            bottomMargin = dp(24)
        }
        root.addView(card, cardParams)

        status = TextView(this).apply {
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(143, 23, 63))
            gravity = Gravity.CENTER
        }
        root.addView(status, LinearLayout.LayoutParams(-1, dp(48)))

        startButton = Button(this).apply {
            text = "START MY DAY"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(232, 62, 112)))
            setOnClickListener { requestPermissionsAndStart() }
        }
        root.addView(startButton, LinearLayout.LayoutParams(-1, dp(56)).apply {
            topMargin = dp(8)
        })

        stopButton = Button(this).apply {
            text = "Stop reminders"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.rgb(143, 23, 63))
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(255, 213, 226)))
            setOnClickListener { stopReminders() }
        }
        root.addView(stopButton, LinearLayout.LayoutParams(-1, dp(52)).apply {
            topMargin = dp(12)
        })

        val footer = TextView(this).apply {
            text = "Silencing a notification won't stop your next reminder. ❤️"
            textSize = 12f
            setTextColor(Color.rgb(143, 82, 103))
            gravity = Gravity.CENTER
        }
        root.addView(footer, LinearLayout.LayoutParams(-1, dp(56)).apply {
            topMargin = dp(18)
        })
        setContentView(root)
    }

    private fun requestPermissionsAndStart() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
            return
        }
        continueStart()
    }

    private fun continueStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !AlarmScheduler.canSchedule(this)) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivityForResult(intent, REQUEST_EXACT_ALARM)
            Toast.makeText(this, "Allow StepPulse under Alarms & reminders, then return here.", Toast.LENGTH_LONG).show()
            return
        }
        activateReminders()
    }

    private fun activateReminders() {
        prefs.edit().putBoolean(ReminderReceiver.KEY_ACTIVE, true).apply()
        AlarmScheduler.scheduleNext(this)
        Toast.makeText(this, "You're all set! First reminder in 20 minutes. 💗", Toast.LENGTH_LONG).show()
        refreshState()
    }

    private fun stopReminders() {
        prefs.edit().putBoolean(ReminderReceiver.KEY_ACTIVE, false).apply()
        AlarmScheduler.cancel(this)
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(android.os.VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
        }
        vibrator.cancel()
        getSystemService(android.app.NotificationManager::class.java)
            .cancel(ReminderReceiver.NOTIFICATION_ID)
        Toast.makeText(this, "Reminders stopped.", Toast.LENGTH_SHORT).show()
        refreshState()
    }

    private fun refreshState() {
        val active = prefs.getBoolean(ReminderReceiver.KEY_ACTIVE, false)
        status.text = if (active) "●  Your walking reminders are ON" else "○  Ready when you are"
        startButton.isEnabled = !active
        startButton.alpha = if (active) 0.55f else 1f
        stopButton.isEnabled = active
        stopButton.alpha = if (active) 1f else 0.55f
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) continueStart()
            else Toast.makeText(this, "Please allow notifications for walking reminders.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Uses the system exact-alarm permission screen")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_EXACT_ALARM) {
            if (AlarmScheduler.canSchedule(this)) activateReminders()
            else Toast.makeText(this, "Exact alarm access is needed for reliable 20-minute reminders.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshState()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)

    companion object {
        private const val REQUEST_NOTIFICATIONS = 3001
        private const val REQUEST_EXACT_ALARM = 3002
    }
}
