package fr.tholeb.standby.data

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import fr.tholeb.standby.watch.NoticeListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class MediaAction { Previous, PlayPause, Next }

data class NowPlaying(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val art: ImageBitmap?,
    val perform: (MediaAction) -> Unit,
)

fun Context.hasNoticeAccess() = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

/** The session Android ranks first. Collect on the main thread: its callbacks arrive there. */
fun Context.nowPlaying(): Flow<NowPlaying?> = callbackFlow {
    val manager = getSystemService(MediaSessionManager::class.java)
    var current: MediaController? = null
    val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        fun publish() {
            trySend(current?.snapshot())
        }
    }
    val onSessions = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        current?.unregisterCallback(callback)
        current = sessions?.firstOrNull()
        current?.registerCallback(callback)
        callback.publish()
    }
    if (hasNoticeAccess()) {
        val listener = ComponentName(this@nowPlaying, NoticeListener::class.java)
        manager.addOnActiveSessionsChangedListener(onSessions, listener)
        onSessions.onActiveSessionsChanged(manager.getActiveSessions(listener))
    } else {
        trySend(null)
    }
    awaitClose {
        manager.removeOnActiveSessionsChangedListener(onSessions)
        current?.unregisterCallback(callback)
    }
}

private fun MediaController.snapshot(): NowPlaying? {
    val metadata = metadata ?: return null
    val playing = playbackState?.isActive == true
    val art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
    return NowPlaying(
        title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
        artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
        playing = playing,
        art = art?.asImageBitmap(),
        perform = { action ->
            when (action) {
                MediaAction.Previous -> transportControls.skipToPrevious()
                MediaAction.PlayPause -> if (playing) transportControls.pause() else transportControls.play()
                MediaAction.Next -> transportControls.skipToNext()
            }
        },
    )
}
