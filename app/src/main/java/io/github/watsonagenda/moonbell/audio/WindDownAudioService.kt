package io.github.watsonagenda.moonbell.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.watsonagenda.moonbell.MainActivity
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import java.util.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A local-only rain/wind bed: pink + brown noise computed on the device, played
 * through an AudioTrack. There is no audio asset, no network and no third-party
 * sample. A media-playback foreground service keeps it alive when the phone is
 * locked; it stops itself after an hour (or immediately via the notification).
 */
class WindDownAudioService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val random = Random()
    private var thread: Thread? = null
    private var track: AudioTrack? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    @Volatile private var playing = false

    private val stopRunnable = Runnable { stopSelf() }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change <= 0) stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                startForegroundNow()
                startAudio()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNow() {
        ensureChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val strings = AppLanguage.wrap(this)
        val channel = NotificationChannel(
            CHANNEL_ID,
            strings.getString(R.string.audio_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.getString(R.string.audio_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val strings = AppLanguage.wrap(this)
        val stopIntent = Intent(this, WindDownAudioService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.audio_notification_title))
            .setContentText(strings.getString(R.string.audio_notification_text))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(0, strings.getString(R.string.audio_stop), stopPending)
            .build()
    }

    private fun startAudio() {
        if (playing) {
            scheduleAutoStop()
            return
        }
        try {
            val audioManager = getSystemService(AudioManager::class.java)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = request
            if (audioManager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                stopSelf()
                return
            }

            val minBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) {
                stopSelf()
                return
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(minBuffer * 2, SAMPLE_RATE / 2 * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.setVolume(VOLUME)
            track.play()
            this.track = track
            playing = true
            _playing.value = true
            acquireWakeLock()
            scheduleAutoStop()
            thread = Thread({ renderLoop(track) }, "moonbell-rain").also { it.start() }
            Diagnostics.log(this, "Audio", "rain start")
        } catch (error: Exception) {
            Diagnostics.log(this, "Audio", "start failed: ${error.message}")
            stopSelf()
        }
    }

    private fun renderLoop(track: AudioTrack) {
        val samples = ShortArray(2048)
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0
        var brown = 0.0
        while (playing) {
            for (index in samples.indices) {
                val white = random.nextDouble() * 2.0 - 1.0
                b0 = 0.99886 * b0 + white * 0.0555179
                b1 = 0.99332 * b1 + white * 0.0750759
                b2 = 0.96900 * b2 + white * 0.1538520
                b3 = 0.86650 * b3 + white * 0.3104856
                b4 = 0.55000 * b4 + white * 0.5329522
                b5 = -0.7616 * b5 - white * 0.0168980
                val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
                b6 = white * 0.115926
                brown = (brown + 0.02 * white) / 1.02
                val mixed = (pink * 0.35 + brown * 2.2) * 0.22
                samples[index] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
            val written = runCatching {
                track.write(samples, 0, samples.size)
            }.getOrDefault(-1)
            if (written <= 0) break
        }
    }

    private fun scheduleAutoStop() {
        handler.removeCallbacks(stopRunnable)
        handler.postDelayed(stopRunnable, MAX_PLAY_MS)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Moonbell:Rain").apply {
            acquire(MAX_PLAY_MS + 60_000L)
        }
    }

    private fun stopAudio() {
        playing = false
        handler.removeCallbacks(stopRunnable)
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.release() }
        track = null
        thread?.interrupt()
        thread = null
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
        focusRequest?.let { request ->
            runCatching {
                getSystemService(AudioManager::class.java).abandonAudioFocusRequest(request)
            }
        }
        focusRequest = null
        _playing.value = false
    }

    override fun onDestroy() {
        Diagnostics.log(this, "Audio", "rain stop")
        stopAudio()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "io.github.watsonagenda.moonbell.action.RAIN_START"
        const val ACTION_STOP = "io.github.watsonagenda.moonbell.action.RAIN_STOP"
        private const val CHANNEL_ID = "wind_down_audio"
        private const val NOTIFICATION_ID = 460
        private const val SAMPLE_RATE = 44_100
        private const val VOLUME = 0.32f
        private const val MAX_PLAY_MS = 60L * 60L * 1000L

        private val _playing = MutableStateFlow(false)
        val playing: StateFlow<Boolean> = _playing.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, WindDownAudioService::class.java)
                .setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WindDownAudioService::class.java))
        }
    }
}
