package app.remo.tv.cast

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

enum class MirrorPhase { IDLE, STARTING, LIVE, ERROR }

data class MirrorStatus(val phase: MirrorPhase = MirrorPhase.IDLE, val message: String? = null)

/** What is playing on the TV from the phone right now (photo / video). */
data class NowPlaying(val title: String, val isImage: Boolean, val index: Int, val total: Int)

/** Shared state and entry points for everything that sends the phone's content to the TV. */
object CastHub {
    private var server: MediaServer? = null
    val mirror = MutableStateFlow(MirrorStatus())
    private val _playing = MutableStateFlow<NowPlaying?>(null)
    val playing: StateFlow<NowPlaying?> = _playing
    private var queue: List<Uri> = emptyList()
    private var lastPath: String? = null
    var mirrorTvIp: String? = null

    fun server(context: Context): MediaServer = synchronized(this) {
        server ?: MediaServer(context.applicationContext).also { it.start(); server = it }
    }

    sealed interface Result { data object Ok : Result; data object NoRenderer : Result; data object Failed : Result }

    suspend fun castMedia(context: Context, tvIp: String, uris: List<Uri>, index: Int): Result = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext Result.Failed
        val control = Dlna.controlUrl(tvIp) ?: return@withContext Result.NoRenderer
        val i = index.mod(uris.size)
        val uri = uris[i]
        val cr = context.contentResolver
        val mime = cr.getType(uri) ?: "image/jpeg"
        val ext = mime.substringAfter('/').substringBefore(';').replace("jpeg", "jpg").ifBlank { "bin" }
        val title = runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: "Remo"
        val srv = server(context)
        lastPath?.let { srv.unpublish(it) }
        val path = srv.publishFile(uri, mime, ext)
        lastPath = path
        val ok = Dlna.play(control, srv.urlFor(path, tvIp), mime, title)
        if (ok) {
            queue = uris
            _playing.value = NowPlaying(title, mime.startsWith("image"), i, uris.size)
            Result.Ok
        } else Result.Failed
    }

    suspend fun step(context: Context, tvIp: String, delta: Int): Result {
        val now = _playing.value ?: return Result.Failed
        return castMedia(context, tvIp, queue, now.index + delta)
    }

    suspend fun stopMedia(tvIp: String) = withContext(Dispatchers.IO) {
        Dlna.controlUrl(tvIp)?.let { Dlna.stop(it) }
        _playing.value = null
    }
}
