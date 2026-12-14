package io.github.uraniummc.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Records the screen (video only) with the phone's hardware H.264 encoder. */
class RecorderService : Service() {
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var file: ParcelFileDescriptor? = null
    private var uri: Uri? = null
    private var recording = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recording) return START_NOT_STICKY
        showNotification(intent.getBooleanExtra(EXTRA_MIC, false))
        try {
            start(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Could not start recording", e)
            toast("This phone could not start recording")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun showNotification(mic: Boolean) {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Screen recording", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecorderService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Uranium is recording")
            .setContentText("Tap to stop and save")
            .setContentIntent(stop)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (mic && Build.VERSION.SDK_INT >= 30) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(ID, notification, type)
        } else startForeground(ID, notification)
    }

    private fun start(intent: Intent) {
        @Suppress("DEPRECATION")
        val data = intent.getParcelableExtra<Intent>(EXTRA_DATA)!!
        val manager = getSystemService(MediaProjectionManager::class.java)
        val newProjection = manager.getMediaProjection(intent.getIntExtra(EXTRA_CODE, 0), data)!!
        projection = newProjection
        newProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = stopSelf()
        }, Handler(Looper.getMainLooper()))

        // Lower resolutions keep the encoder light. Landscape, like the game.
        val metrics = resources.displayMetrics
        val long = max(metrics.widthPixels, metrics.heightPixels)
        val short = min(metrics.widthPixels, metrics.heightPixels)
        val height = min(intent.getIntExtra(EXTRA_HEIGHT, 720), short) / 2 * 2
        val width = (long * height / short) / 16 * 16
        val screen = intent.getIntExtra(EXTRA_REFRESH, 60).coerceIn(30, 120)
        val refresh = min(intent.getIntExtra(EXTRA_FPS, 60), screen)
        val mic = intent.getBooleanExtra(EXTRA_MIC, false)
        val quality = intent.getIntExtra(EXTRA_QUALITY, 2)

        var error: Exception? = null
        for (fps in listOf(refresh, 60, 30).filter { it <= refresh }.distinct()) {
            try {
                recorder = prepare(width, height, fps, quality, mic)
                display = newProjection.createVirtualDisplay(
                    "UraniumRecorder", width, height, metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder!!.surface, null, null
                )
                recorder!!.start()
                recording = true
                toast("Recording at up to $fps FPS")
                return
            } catch (e: Exception) {
                error = e
                // Only one virtual display is allowed per permission on newer Android.
                val used = display != null
                release(keep = false)
                if (used) break
            }
        }
        throw error ?: IllegalStateException("No encoder setting worked")
    }

    private fun prepare(width: Int, height: Int, fps: Int, quality: Int, mic: Boolean): MediaRecorder {
        val name = "Uranium_" + System.currentTimeMillis() + ".mp4"
        file = if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Uranium")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            contentResolver.openFileDescriptor(uri!!, "rw")
        } else {
            ParcelFileDescriptor.open(
                File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), name),
                ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE
            )
        }

        @Suppress("DEPRECATION")
        val result = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        try {
            if (mic) result.setAudioSource(MediaRecorder.AudioSource.MIC)
            result.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            result.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            result.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (mic) {
                result.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                result.setAudioSamplingRate(44_100)
                result.setAudioEncodingBitRate(128_000)
            }
            result.setVideoSize(width, height)
            result.setVideoFrameRate(fps)
            // Bits per pixel per frame grow with the chosen quality.
            val bits = (width.toLong() * height * fps * quality / 20).coerceIn(2_000_000L, 40_000_000L)
            result.setVideoEncodingBitRate(bits.toInt())
            result.setOutputFile(file!!.fileDescriptor)
            result.prepare()
        } catch (e: Exception) {
            result.release()
            throw e
        }
        return result
    }

    /** Frees everything; [keep] publishes the video, otherwise it is deleted. */
    private fun release(keep: Boolean) {
        display?.release()
        display = null
        recorder?.release()
        recorder = null
        file?.close()
        file = null
        uri?.let {
            if (keep) {
                contentResolver.update(it, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            } else contentResolver.delete(it, null, null)
        }
        uri = null
    }

    override fun onDestroy() {
        var saved = false
        if (recording) {
            recording = false
            saved = runCatching { recorder?.stop() }.isSuccess
            toast(if (saved) "Recording saved to your videos" else "Recording was too short to save")
        }
        release(keep = saved)
        projection?.stop()
        projection = null
        super.onDestroy()
    }

    private fun toast(text: String) = Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()

    companion object {
        private const val TAG = "UraniumRecorder"
        private const val CHANNEL = "uranium_recorder"
        private const val ID = 7301
        const val ACTION_STOP = "io.github.uraniummc.recorder.STOP"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_REFRESH = "refresh"
        const val EXTRA_HEIGHT = "height"
        const val EXTRA_FPS = "fps"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_MIC = "mic"
    }
}
