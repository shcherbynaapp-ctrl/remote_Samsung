package app.remo.tv.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import app.remo.tv.MainActivity
import app.remo.tv.R
import app.remo.tv.util.tr
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Screen mirroring over DLNA: MediaProjection → H.264 encoder → MPEG-TS → HTTP on the phone,
 * and the TV's media renderer plays that URL. Latency is 1–3 s (the TV buffers the stream).
 */
class MirrorService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var codec: MediaCodec? = null
    private var live: LiveStream? = null
    private var livePath: String? = null
    private var worker: Thread? = null
    @Volatile private var stopping = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { shutdown(); return START_NOT_STICKY }
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        val tvIp = intent?.getStringExtra(EXTRA_TV)
        if (data == null || tvIp == null) { stopSelf(); return START_NOT_STICKY }
        val n = notification()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(NOTIF_ID, n)
        CastHub.mirror.value = MirrorStatus(MirrorPhase.STARTING)
        CastHub.mirrorTvIp = tvIp
        runCatching { start(code, data, tvIp) }.onFailure {
            CastHub.mirror.value = MirrorStatus(MirrorPhase.ERROR, tr("Не удалось начать трансляцию"))
            shutdown(keepStatus = true)
        }
        return START_NOT_STICKY
    }

    private fun start(code: Int, data: Intent, tvIp: String) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mpm.getMediaProjection(code, data) ?: error("no projection")
        projection = proj
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { if (!stopping) shutdown() }
        }, Handler(Looper.getMainLooper()))

        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val scale = 1280f / max(metrics.widthPixels, metrics.heightPixels)
        val w = ((metrics.widthPixels * scale) / 16f).roundToInt() * 16
        val h = ((metrics.heightPixels * scale) / 16f).roundToInt() * 16

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, 30)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            // A still screen must keep producing frames, or the TV thinks the stream ended.
            setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100_000)
            setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline)
            setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel31)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        runCatching { enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE) }.onFailure {
            format.setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
            format.removeKey(MediaFormat.KEY_LEVEL)
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        val surface = enc.createInputSurface()
        enc.start()
        codec = enc
        display = proj.createVirtualDisplay("remo-mirror", w, h, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null)

        val stream = LiveStream()
        live = stream
        val srv = CastHub.server(this)
        val path = srv.publishLive(stream)
        livePath = path

        worker = Thread({ drain(enc, stream) }, "remo-mirror").apply { start() }

        Thread({
            val control = Dlna.controlUrl(tvIp)
            if (control == null) {
                CastHub.mirror.value = MirrorStatus(MirrorPhase.ERROR, tr("Телевизор не принимает видео по DLNA"))
                shutdown(keepStatus = true); return@Thread
            }
            Thread.sleep(600) // let the first keyframe arrive
            val ok = Dlna.play(control, srv.urlFor(path, tvIp), "video/mp2t", tr("Экран телефона"), live = true)
            CastHub.mirror.value = if (ok) MirrorStatus(MirrorPhase.LIVE)
            else MirrorStatus(MirrorPhase.ERROR, tr("Телевизор не начал воспроизведение"))
            if (!ok) shutdown(keepStatus = true)
        }, "remo-mirror-dlna").start()
    }

    private fun drain(enc: MediaCodec, stream: LiveStream) {
        val mux = TsMuxer()
        val info = MediaCodec.BufferInfo()
        var csd = ByteArray(0)
        var t0 = -1L
        while (!stopping) {
            val idx = try { enc.dequeueOutputBuffer(info, 20_000) } catch (_: Exception) { break }
            if (idx < 0) continue
            val buf = enc.getOutputBuffer(idx)
            if (buf != null && info.size > 0) {
                val bytes = ByteArray(info.size)
                buf.position(info.offset); buf.get(bytes)
                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                    csd = bytes
                } else {
                    val key = info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME != 0
                    if (t0 < 0) t0 = info.presentationTimeUs
                    val au = if (key) csd + bytes else bytes
                    stream.push(mux.writeFrame(au, info.presentationTimeUs - t0, key), key)
                }
            }
            runCatching { enc.releaseOutputBuffer(idx, false) }
        }
    }

    private fun shutdown(keepStatus: Boolean = false) {
        if (stopping) return
        stopping = true
        val tv = CastHub.mirrorTvIp
        if (tv != null && CastHub.mirror.value.phase == MirrorPhase.LIVE) Thread { Dlna.controlUrl(tv)?.let { Dlna.stop(it) } }.start()
        live?.close()
        livePath?.let { CastHub.server(this).unpublish(it) }
        runCatching { display?.release() }
        runCatching { worker?.join(500) }
        runCatching { codec?.stop() }; runCatching { codec?.release() }
        runCatching { projection?.stop() }
        if (!keepStatus) CastHub.mirror.value = MirrorStatus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { shutdown(keepStatus = CastHub.mirror.value.phase == MirrorPhase.ERROR); super.onDestroy() }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Трансляция"), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, MirrorService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_remote)
            .setContentTitle(tr("Экран транслируется на ТВ"))
            .setContentText(tr("Нажмите «Стоп», чтобы закончить"))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, tr("Стоп"), stop).build())
            .build()
    }

    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        const val EXTRA_TV = "tv"
        const val ACTION_STOP = "app.remo.tv.STOP_MIRROR"
        private const val CHANNEL = "mirror"
        private const val NOTIF_ID = 42

        fun start(context: Context, code: Int, data: Intent, tvIp: String) {
            val i = Intent(context, MirrorService::class.java).putExtra(EXTRA_CODE, code).putExtra(EXTRA_DATA, data).putExtra(EXTRA_TV, tvIp)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MirrorService::class.java).setAction(ACTION_STOP))
        }
    }
}
