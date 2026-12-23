package com.aravind.stepulse

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.PowerManager
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.media.AudioManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var permissionStatus: TextView
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var intervalInput: EditText
    private lateinit var unitSpinner: Spinner
    private val prefs by lazy { getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE) }

    private val units = listOf("Seconds", "Minutes", "Hours", "Days")
    private val multipliers = listOf(1_000L, 60_000L, 3_600_000L, 86_400_000L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(143, 23, 63)
        window.navigationBarColor = Color.rgb(255, 241, 245)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        ReminderReceiver.ensureNotificationChannel(this)
        createScreen()
        loadSavedInterval()
        refreshState()
    }

    private fun createScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(28))
            setBackgroundColor(Color.rgb(255, 241, 245))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scroll.addView(content)

        val logo = TextView(this).apply {
            text = "♥"
            textSize = 40f
            setTextColor(Color.rgb(232, 62, 112))
            gravity = Gravity.CENTER
        }
        content.addView(logo, matchWrap())
        val title = TextView(this).apply {
            text = "StepPulse"
            textSize = 32f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.rgb(143, 23, 63))
            gravity = Gravity.CENTER
        }
        content.addView(title, matchWrap())
        val subtitle = TextView(this).apply {
            text = "A little movement, a lot of love."
            textSize = 16f
            setTextColor(Color.rgb(143, 82, 103))
            gravity = Gravity.CENTER
        }
        content.addView(subtitle, LinearLayout.LayoutParams(-1, dp(42)))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(20))
            setBackgroundColor(Color.WHITE)
        }
        val intervalTitle = TextView(this).apply {
            text = "REMIND ME EVERY"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(143, 23, 63))
        }
        card.addView(intervalTitle, matchWrap())

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        intervalInput = EditText(this).apply {
            setText("20")
            textSize = 20f
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            hint = "10"
            setPadding(dp(12), 0, dp(12), 0)
            contentDescription = "Reminder interval amount"
        }
        controls.addView(intervalInput, LinearLayout.LayoutParams(0, dp(54), 1f))
        unitSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, units)
            setSelection(1)
        }
        controls.addView(unitSpinner, LinearLayout.LayoutParams(0, dp(54), 1.4f).apply {
            marginStart = dp(10)
        })
        card.addView(controls, LinearLayout.LayoutParams(-1, dp(60)).apply {
            topMargin = dp(8)
        })
        val rangeHint = TextView(this).apply {
            text = "Choose from 10 seconds up to 200 days."
            textSize = 13f
            setTextColor(Color.rgb(143, 82, 103))
        }
        card.addView(rangeHint, matchWrap())
        content.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(24)
            bottomMargin = dp(18)
        })

        status = TextView(this).apply {
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(143, 23, 63))
            gravity = Gravity.CENTER
        }
        content.addView(status, LinearLayout.LayoutParams(-1, dp(44)))

        permissionStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(Color.rgb(143, 23, 63))
            gravity = Gravity.CENTER
        }
        content.addView(permissionStatus, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(12)
        })

        startButton = makeButton("START REMINDERS", Color.rgb(232, 62, 112), Color.WHITE) {
            validateAndStart()
        }
        content.addView(startButton, LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(4)
        })

        stopButton = makeButton("Stop reminders", Color.rgb(255, 213, 226), Color.rgb(143, 23, 63)) {
            stopReminders()
        }
        content.addView(stopButton, LinearLayout.LayoutParams(-1, dp(50)).apply {
            topMargin = dp(10)
        })

        val testButton = makeButton("Test notification (sound + vibration)", Color.rgb(255, 228, 237), Color.rgb(143, 23, 63)) {
            testAlert()
        }
        content.addView(testButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(10)
        })

        val vibrationTestButton = makeButton("Test device vibration", Color.rgb(255, 228, 237), Color.rgb(143, 23, 63)) {
            testDeviceVibration()
        }
        content.addView(vibrationTestButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        })

        val settingsButton = makeButton("Open walking reminder sound & vibration settings", Color.rgb(255, 228, 237), Color.rgb(143, 23, 63)) {
            openReminderChannelSettings()
        }
        content.addView(settingsButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(10)
        })
        val batteryButton = makeButton("Open battery settings", Color.rgb(255, 228, 237), Color.rgb(143, 23, 63)) {
            openBatterySettings()
        }
        content.addView(batteryButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        })

        val diagnosticsButton = makeButton("Copy sound & vibration diagnostics", Color.rgb(255, 228, 237), Color.rgb(143, 23, 63)) {
            copyVibrationDiagnostics()
        }
        content.addView(diagnosticsButton, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(8)
        })

        val footer = TextView(this).apply {
            text = "For reliable delivery on Samsung, allow notifications and Alarms & reminders. Set StepPulse battery use to Unrestricted if reminders are being stopped by the phone."
            textSize = 12f
            setTextColor(Color.rgb(143, 82, 103))
            gravity = Gravity.CENTER
        }
        content.addView(footer, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(18)
        })
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun makeButton(label: String, background: Int, foreground: Int, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            setTextColor(foreground)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(background))
            setOnClickListener { action() }
        }

    private fun loadSavedInterval() {
        val millis = prefs.getLong(ReminderReceiver.KEY_INTERVAL, AlarmScheduler.DEFAULT_INTERVAL_MILLIS)
        val index = when {
            millis % 86_400_000L == 0L -> 3
            millis % 3_600_000L == 0L -> 2
            millis % 60_000L == 0L -> 1
            else -> 0
        }
        intervalInput.setText((millis / multipliers[index]).toString())
        unitSpinner.setSelection(index)
    }

    private fun validateAndStart() {
        val amount = intervalInput.text.toString().toLongOrNull()
        if (amount == null || amount <= 0L) {
            Toast.makeText(this, "Enter a valid reminder interval.", Toast.LENGTH_LONG).show()
            return
        }
        val millis = try {
            Math.multiplyExact(amount, multipliers[unitSpinner.selectedItemPosition])
        } catch (_: ArithmeticException) {
            Long.MAX_VALUE
        }
        if (millis !in AlarmScheduler.MIN_INTERVAL_MILLIS..AlarmScheduler.MAX_INTERVAL_MILLIS) {
            Toast.makeText(this, "Choose between 10 seconds and 200 days.", Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit().putLong(ReminderReceiver.KEY_INTERVAL, millis).apply()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(intervalInput.windowToken, 0)
        requestPermissionsAndStart()
    }

    private fun requestPermissionsAndStart() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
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
            Toast.makeText(this, "Allow StepPulse under Alarms & reminders, then return.", Toast.LENGTH_LONG).show()
            return
        }
        activateReminders()
    }

    private fun activateReminders() {
        try {
            prefs.edit().putBoolean(ReminderReceiver.KEY_ACTIVE, true).remove(ReminderReceiver.KEY_LAST_ERROR).apply()
            AlarmScheduler.scheduleNext(this)
            Toast.makeText(this, "Reminders started! First alert is scheduled.", Toast.LENGTH_LONG).show()
            refreshState()
        } catch (_: SecurityException) {
            prefs.edit().putBoolean(ReminderReceiver.KEY_ACTIVE, false)
                .putString(ReminderReceiver.KEY_LAST_ERROR, "Exact alarm access is required").apply()
            Toast.makeText(this, "Allow StepPulse in Alarms & reminders, then try again.", Toast.LENGTH_LONG).show()
            refreshState()
        }
    }

    private fun testAlert() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Allow notifications first, then test again.", Toast.LENGTH_LONG).show()
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_TEST_NOTIFICATIONS)
            return
        }
        try {
            ReminderReceiver.ensureNotificationChannel(this)
            ReminderReceiver().testNow(this)
            val channel = getSystemService(android.app.NotificationManager::class.java)
                .getNotificationChannel(ReminderReceiver.CHANNEL_ID)
            val channelState = VibrationPatterns.channelStatus(
                channelExists = channel != null,
                importance = channel?.importance ?: android.app.NotificationManager.IMPORTANCE_NONE,
                shouldVibrate = channel?.shouldVibrate() == true,
                hasSound = channel?.sound != null
            )
            val message = when (channelState) {
                VibrationPatterns.ChannelStatus.READY ->
                    "Test notification sent. Android channel sound and vibration are enabled."
                VibrationPatterns.ChannelStatus.VIBRATION_DISABLED ->
                    "Notification sent, but channel vibration is OFF. Open reminder settings."
                VibrationPatterns.ChannelStatus.SOUND_DISABLED ->
                    "Notification sent, but channel sound is OFF. Open reminder settings."
                VibrationPatterns.ChannelStatus.SOUND_AND_VIBRATION_DISABLED ->
                    "Notification sent, but channel sound and vibration are OFF. Open reminder settings."
                VibrationPatterns.ChannelStatus.BLOCKED ->
                    "The walking reminder notification channel is blocked."
                VibrationPatterns.ChannelStatus.LOW_IMPORTANCE ->
                    "Notification channel importance is low. Open reminder settings."
                VibrationPatterns.ChannelStatus.NOT_CREATED ->
                    "Walking reminder notification channel is not available."
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        } catch (_: RuntimeException) {
            Toast.makeText(this, "Test notification failed. Check app notification settings.", Toast.LENGTH_LONG).show()
        }
    }

    private fun testDeviceVibration() {
        val vibrator = ReminderReceiver.getVibrator(this)
        if (vibrator == null || !vibrator.hasVibrator()) {
            Toast.makeText(this, "This device does not expose a working vibrator.", Toast.LENGTH_LONG).show()
            return
        }
        if (checkSelfPermission(Manifest.permission.VIBRATE) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Vibration permission is unavailable.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(VibrationPatterns.manualTest(), -1))
            Toast.makeText(this, "Device vibration test requested.", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android blocked the vibration request.", Toast.LENGTH_LONG).show()
        } catch (_: RuntimeException) {
            Toast.makeText(this, "Device vibration test failed.", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopReminders() {
        prefs.edit().putBoolean(ReminderReceiver.KEY_ACTIVE, false).apply()
        AlarmScheduler.cancel(this)
        ReminderReceiver.getVibrator(this)?.cancel()
        getSystemService(android.app.NotificationManager::class.java)
            .cancel(ReminderReceiver.NOTIFICATION_ID)
        Toast.makeText(this, "Reminders stopped.", Toast.LENGTH_SHORT).show()
        refreshState()
    }

    private fun openReminderChannelSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, ReminderReceiver.CHANNEL_ID)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                )
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun openBatterySettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun copyVibrationDiagnostics() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("StepPulse alert diagnostics", buildVibrationDiagnostics()))
        Toast.makeText(this, "Sound and vibration diagnostics copied.", Toast.LENGTH_LONG).show()
    }

    private fun buildVibrationDiagnostics(): String {
        val manager = getSystemService(android.app.NotificationManager::class.java)
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.getNotificationChannel(ReminderReceiver.CHANNEL_ID)
        } else null
        val vibrator = ReminderReceiver.getVibrator(this)
        val powerManager = getSystemService(PowerManager::class.java)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        val channelPattern = channel?.vibrationPattern?.joinToString(",") ?: "unavailable"
        val audioAttributes = channel?.audioAttributes
        val audioManager = getSystemService(AudioManager::class.java)
        val ringerMode = audioManager?.ringerMode ?: -1
        val ringerModeName = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> "NORMAL"
            AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
            AudioManager.RINGER_MODE_SILENT -> "SILENT"
            else -> "UNAVAILABLE"
        }
        val interruptionFilter = try {
            manager.currentInterruptionFilter
        } catch (_: SecurityException) {
            -1
        }
        val dnd = when (interruptionFilter) {
            android.app.NotificationManager.INTERRUPTION_FILTER_ALL -> "ALL"
            android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "PRIORITY"
            android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS -> "ALARMS"
            android.app.NotificationManager.INTERRUPTION_FILTER_NONE -> "NONE"
            else -> "UNAVAILABLE"
        }
        return listOf(
            "StepPulse diagnostic report",
            "Device=${Build.MANUFACTURER} ${Build.MODEL}",
            "Android=${Build.VERSION.RELEASE} api=${Build.VERSION.SDK_INT} build=${Build.DISPLAY}",
            "AppVersion=${packageInfo.versionName} ($versionCode)",
            "NotificationsAllowed=${NotificationManagerCompat.from(this).areNotificationsEnabled()}",
            "ExactAlarmAllowed=${AlarmScheduler.canSchedule(this)}",
            "ReminderActive=${prefs.getBoolean(ReminderReceiver.KEY_ACTIVE, false)}",
            "IntervalMillis=${prefs.getLong(ReminderReceiver.KEY_INTERVAL, AlarmScheduler.DEFAULT_INTERVAL_MILLIS)}",
            "NextTrigger=${formatDiagnosticTime(prefs.getLong(ReminderReceiver.KEY_NEXT_TRIGGER_AT, 0L))}",
            "DeviceVibratorPresent=${vibrator?.hasVibrator() == true}",
            "ChannelId=${ReminderReceiver.CHANNEL_ID}",
            "ChannelExists=${channel != null}",
            "ChannelImportance=${channel?.importance ?: -1}",
            "ChannelShouldVibrate=${channel?.shouldVibrate() ?: false}",
            "ChannelVibrationPattern=$channelPattern",
            "ChannelHasSound=${channel?.sound != null}",
            "ChannelSound=${channel?.sound?.toString() ?: if (channel == null) "unavailable" else "none"}",
            "ChannelAudioUsage=${audioAttributes?.usage ?: -1}",
            "ChannelAudioContentType=${audioAttributes?.contentType ?: -1}",
            "RingerMode=$ringerModeName ($ringerMode)",
            "InterruptionFilter=$dnd",
            "DeviceIdle=${powerManager.isDeviceIdleMode}",
            "LastReceiverAt=${formatDiagnosticTime(prefs.getLong(ReminderReceiver.KEY_LAST_RECEIVER_AT, 0L))}",
            "LastScheduleResult=${prefs.getString(ReminderReceiver.KEY_LAST_SCHEDULE_RESULT, "not recorded")}",
            "LastNotificationAt=${formatDiagnosticTime(prefs.getLong(ReminderReceiver.KEY_LAST_NOTIFICATION_POSTED_AT, 0L))}",
            "LastScheduledNotificationAt=${formatDiagnosticTime(prefs.getLong(ReminderReceiver.KEY_LAST_SCHEDULED_NOTIFICATION_AT, 0L))}",
            "LastManualNotificationTestAt=${formatDiagnosticTime(prefs.getLong(ReminderReceiver.KEY_LAST_MANUAL_NOTIFICATION_AT, 0L))}",
            "LastNotificationSource=${prefs.getString(ReminderReceiver.KEY_LAST_NOTIFICATION_SOURCE, "not recorded")}",
            "LastNotificationChannel=${prefs.getString(ReminderReceiver.KEY_LAST_NOTIFICATION_CHANNEL, "not recorded")}",
            "LastNotificationCategory=${prefs.getString(ReminderReceiver.KEY_LAST_NOTIFICATION_CATEGORY, "not recorded")}",
            "LastNotificationPostResult=${prefs.getString(ReminderReceiver.KEY_LAST_NOTIFICATION_RESULT, "not recorded")}",
            "LastError=${prefs.getString(ReminderReceiver.KEY_LAST_ERROR, "none") ?: "none"}"
        ).joinToString("\n")
    }

    private fun formatDiagnosticTime(timestamp: Long): String =
        if (timestamp <= 0L) "never"
        else java.text.DateFormat.getDateTimeInstance().format(java.util.Date(timestamp))

    private fun refreshState() {
        if (!::status.isInitialized) return
        val active = prefs.getBoolean(ReminderReceiver.KEY_ACTIVE, false)
        val notificationEnabled = NotificationManagerCompat.from(this).areNotificationsEnabled()
        val exactEnabled = AlarmScheduler.canSchedule(this)
        status.text = if (active) "●  Your reminders are ON" else "○  Ready when you are"
        startButton.isEnabled = !active
        startButton.alpha = if (active) 0.55f else 1f
        stopButton.isEnabled = active
        stopButton.alpha = if (active) 1f else 0.55f
        intervalInput.isEnabled = !active
        unitSpinner.isEnabled = !active
        val messages = mutableListOf<String>()
        messages.add(if (notificationEnabled) "✓ Notifications allowed" else "⚠ Notifications are blocked")
        messages.add(if (exactEnabled) "✓ Exact alarms allowed" else "⚠ Alarms & reminders access needed")
        val notificationManager = getSystemService(android.app.NotificationManager::class.java)
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            notificationManager.getNotificationChannel(ReminderReceiver.CHANNEL_ID)
        else null
        val vibrator = ReminderReceiver.getVibrator(this)
        messages.add(
            if (vibrator?.hasVibrator() == true) "✓ Device vibrator detected"
            else "⚠ Device vibrator unavailable"
        )
        val channelState = VibrationPatterns.channelStatus(
            channelExists = channel != null,
            importance = channel?.importance ?: android.app.NotificationManager.IMPORTANCE_NONE,
            shouldVibrate = channel?.shouldVibrate() == true,
            hasSound = channel?.sound != null
        )
        messages.add(
            when (channelState) {
                VibrationPatterns.ChannelStatus.READY -> "✓ Walking reminder channel sound + vibration enabled"
                VibrationPatterns.ChannelStatus.VIBRATION_DISABLED -> "⚠ Walking reminder channel vibration is OFF"
                VibrationPatterns.ChannelStatus.SOUND_DISABLED -> "⚠ Walking reminder channel sound is OFF"
                VibrationPatterns.ChannelStatus.SOUND_AND_VIBRATION_DISABLED -> "⚠ Walking reminder channel sound + vibration are OFF"
                VibrationPatterns.ChannelStatus.BLOCKED -> "⚠ Walking reminder notifications are blocked"
                VibrationPatterns.ChannelStatus.LOW_IMPORTANCE -> "⚠ Walking reminder channel importance is low"
                VibrationPatterns.ChannelStatus.NOT_CREATED -> "⚠ Walking reminder notification channel is missing"
            }
        )
        val ringerMode = getSystemService(AudioManager::class.java)?.ringerMode ?: -1
        messages.add(
            when (ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> "Ringer mode: normal"
                AudioManager.RINGER_MODE_VIBRATE -> "Ringer mode: vibrate only"
                AudioManager.RINGER_MODE_SILENT -> "Ringer mode: silent"
                else -> "Ringer mode: unavailable"
            }
        )
        val dndFilter = try {
            notificationManager.currentInterruptionFilter
        } catch (_: SecurityException) {
            -1 // Reading DND state requires notification policy access on some builds.
        }
        val dndText = when (dndFilter) {
            android.app.NotificationManager.INTERRUPTION_FILTER_ALL -> "DND off"
            android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "DND priority only"
            android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS -> "DND alarms only"
            android.app.NotificationManager.INTERRUPTION_FILTER_NONE -> "DND total silence"
            else -> "DND state unavailable (policy access not granted)"
        }
        messages.add(dndText)
        val lastReceiver = prefs.getLong(ReminderReceiver.KEY_LAST_RECEIVER_AT, 0L)
        messages.add(if (lastReceiver > 0L) "Last scheduled receiver: " + formatDiagnosticTime(lastReceiver) else "No scheduled receiver run recorded")
        permissionStatus.text = messages.joinToString("\n")
        if (active && !exactEnabled) {
            prefs.edit().putString(ReminderReceiver.KEY_LAST_ERROR, "Exact alarm permission is disabled").apply()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                continueStart()
            } else {
                Toast.makeText(this, "Notifications are required for walking reminders.", Toast.LENGTH_LONG).show()
            }
        } else if (requestCode == REQUEST_TEST_NOTIFICATIONS) {
            if (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                testAlert()
            } else {
                Toast.makeText(this, "Allow notifications before testing alerts.", Toast.LENGTH_LONG).show()
            }
        }
    }

    @Deprecated("Uses the system exact-alarm permission screen")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_EXACT_ALARM) {
            if (AlarmScheduler.canSchedule(this)) activateReminders()
            else Toast.makeText(this, "Exact alarm access is needed. Enable it and try again.", Toast.LENGTH_LONG).show()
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
        private const val REQUEST_TEST_NOTIFICATIONS = 3003
    }
}
