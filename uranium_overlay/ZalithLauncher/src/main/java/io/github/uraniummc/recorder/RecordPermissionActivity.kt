package io.github.uraniummc.recorder

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle

/** Asks for screen capture permission, then hands the result to [RecorderService]. */
class RecordPermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            // The notification holds the Stop button.
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFY)
        } else askForCapture()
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
            )
        }
        finish()
    }

    companion object {
        private const val REQUEST_NOTIFY = 1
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
