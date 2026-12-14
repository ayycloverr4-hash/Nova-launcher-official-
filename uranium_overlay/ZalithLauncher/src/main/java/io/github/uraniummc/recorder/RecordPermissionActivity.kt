package io.github.uraniummc.recorder

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/** Asks for screen capture permission, then hands the result to [RecorderService]. */
class RecordPermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        showSettings()
    }

    private val prefs by lazy { getSharedPreferences("uranium_recorder", MODE_PRIVATE) }

    /** Recorder settings, shown before every recording and remembered. */
    private fun showSettings() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val theme = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        val column = LinearLayout(theme).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }

        fun choice(title: String, key: String, default: Int, options: List<Pair<String, Int>>) {
            column.addView(TextView(theme).apply { text = title })
            val group = RadioGroup(theme).apply { orientation = RadioGroup.HORIZONTAL }
            val saved = prefs.getInt(key, default)
            for ((label, value) in options) {
                val button = RadioButton(theme).apply {
                    id = View.generateViewId()
                    text = label
                    setOnClickListener { prefs.edit().putInt(key, value).apply() }
                }
                group.addView(button)
                if (value == saved) group.check(button.id)
            }
            column.addView(group)
        }

        choice("Resolution", KEY_HEIGHT, 720, listOf("480p" to 480, "720p" to 720, "1080p" to 1080))
        choice("Frame rate (up to your screen's)", KEY_FPS, 60, listOf("30" to 30, "60" to 60, "90" to 90, "120" to 120))
        choice("Quality", KEY_QUALITY, 2, listOf("Low" to 1, "Medium" to 2, "High" to 3))
        val mic = CheckBox(theme).apply {
            text = "Record microphone"
            isChecked = prefs.getBoolean(KEY_MIC, false)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean(KEY_MIC, on).apply() }
        }
        column.addView(mic)

        var starting = false
        AlertDialog.Builder(theme)
            .setTitle("Screen recorder")
            .setView(ScrollView(theme).apply { addView(column) })
            .setPositiveButton("Start recording") { _, _ ->
                starting = true
                askPermissions()
            }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener { if (!starting) finish() }
            .show()
    }

    private fun askPermissions() {
        val wanted = mutableListOf<String>()
        // The notification holds the Stop button.
        if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
        if (prefs.getBoolean(KEY_MIC, false)) wanted += Manifest.permission.RECORD_AUDIO
        val missing = wanted.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) askForCapture() else requestPermissions(missing.toTypedArray(), REQUEST_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        askForCapture()
    }

    private fun askForCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CAPTURE && resultCode == RESULT_OK && data != null) {
            val refresh = windowManager.defaultDisplay.refreshRate.toInt()
            startForegroundService(
                Intent(this, RecorderService::class.java)
                    .putExtra(RecorderService.EXTRA_CODE, resultCode)
                    .putExtra(RecorderService.EXTRA_DATA, data)
                    .putExtra(RecorderService.EXTRA_REFRESH, refresh)
                    .putExtra(RecorderService.EXTRA_HEIGHT, prefs.getInt(KEY_HEIGHT, 720))
                    .putExtra(RecorderService.EXTRA_FPS, prefs.getInt(KEY_FPS, 60))
                    .putExtra(RecorderService.EXTRA_QUALITY, prefs.getInt(KEY_QUALITY, 2))
                    .putExtra(
                        RecorderService.EXTRA_MIC,
                        prefs.getBoolean(KEY_MIC, false) &&
                            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    )
            )
        }
        finish()
    }

    companion object {
        private const val REQUEST_PERMISSIONS = 1
        private const val KEY_HEIGHT = "height"
        private const val KEY_FPS = "fps"
        private const val KEY_QUALITY = "quality"
        private const val KEY_MIC = "mic"
        private const val REQUEST_CAPTURE = 2

        /** Starts a recording, or stops the one that is running. */
        @JvmStatic
        fun toggle(context: Context) {
            @Suppress("DEPRECATION")
            val running = context.getSystemService(ActivityManager::class.java)
                .getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == RecorderService::class.java.name }
            if (running) {
                context.startService(Intent(context, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
            } else {
                context.startActivity(Intent(context, RecordPermissionActivity::class.java))
            }
        }
    }
}
