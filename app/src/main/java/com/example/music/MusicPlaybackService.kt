/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package com.example.music

/**
 * Layanan foreground media native berbasis Android MediaSession + Notification.MediaStyle gaya BitChord (5 slot: Bintang Favorit, Prev, Play/Pause, Next, Shuffle) lengkap dengan custom action PlaybackState buat Android 13–16, opsi artwork/seekbar layar kunci, becoming noisy, dan auto-play Bluetooth via AudioDeviceCallback tanpa bentrok audio focus sama ExoPlayer.
 */

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

data class MusicMediaSnapshot(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val queueIndex: Int = 0,
    val queueSize: Int = 0,
    val isLiked: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val showNotifFavorite: Boolean = true,
    val showNotifShuffle: Boolean = true,
    val showLockScreenArt: Boolean = true,
    val notifSeekEnabled: Boolean = true,
    val autoPlayOnBluetooth: Boolean = false,
)

interface MusicTransportDelegate {
    fun onRemotePlayPause()
    fun onRemotePlay()
    fun onRemotePause()
    fun onRemoteNext()
    fun onRemotePrevious()
    fun onRemoteSeekTo(posMs: Long)
    fun onRemoteStop()
    fun onRemoteDuckVolume(volume: Float) {}
    fun onRemoteToggleLike() {}
    fun onRemoteToggleShuffle() {}
    fun onRemoteBluetoothConnected() {}
    fun onRemoteSystemPause() { onRemotePause() }
    fun onRemoteAudioDevicesChanged() {}
}

object MusicPlaybackBridge {
    @Volatile var delegate: MusicTransportDelegate? = null
    @Volatile var latestSnapshot: MusicMediaSnapshot? = null
    @Volatile internal var activeServiceInstance: MusicPlaybackService? = null

    fun syncState(context: Context, snapshot: MusicMediaSnapshot?) {
        latestSnapshot = snapshot
        val appCtx = context.applicationContext
        if (snapshot == null) {
            runCatching { appCtx.stopService(Intent(appCtx, MusicPlaybackService::class.java)) }
            return
        }
        val running = activeServiceInstance
        if (running != null && (running.isForegroundActive || (!snapshot.isPlaying && !snapshot.isBuffering))) {
            running.updateFromBridge(snapshot)
            return
        }
        val intent = Intent(appCtx, MusicPlaybackService::class.java).apply {
            action = MusicPlaybackService.ACTION_UPDATE
            if (snapshot.isPlaying || snapshot.isBuffering) {
                putExtra(MusicPlaybackService.EXTRA_STARTED_AS_FOREGROUND, true)
            }
        }
        runCatching {
            if (snapshot.isPlaying || snapshot.isBuffering) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                appCtx.startService(intent)
            }
        }
    }
}

class MusicPlaybackService : Service() {
    companion object {
        const val CHANNEL_ID = "vaultline_music_playback"
        const val NOTIF_ID = 4401
        const val ACTION_UPDATE = "com.example.music.ACTION_UPDATE"
        const val EXTRA_STARTED_AS_FOREGROUND = "com.example.music.EXTRA_STARTED_AS_FOREGROUND"
        const val ACTION_PLAY_PAUSE = "com.example.music.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.music.ACTION_NEXT"
        const val ACTION_PREV = "com.example.music.ACTION_PREV"
        const val ACTION_STOP = "com.example.music.ACTION_STOP"
        const val ACTION_TOGGLE_LIKE = "com.example.music.ACTION_TOGGLE_LIKE"
        const val ACTION_TOGGLE_SHUFFLE = "com.example.music.ACTION_TOGGLE_SHUFFLE"

        const val CUSTOM_ACTION_FAVORITE = "vaultline.music.CUSTOM_FAVORITE"
        const val CUSTOM_ACTION_SHUFFLE = "vaultline.music.CUSTOM_SHUFFLE"
    }

    private var mediaSession: MediaSession? = null
    private var audioManager: AudioManager? = null
    private var cachedArtUrl: String? = null
    private var cachedArtBitmap: Bitmap? = null
    private var noisyReceiverRegistered = false
    private var audioDeviceCallbackRegistered = false
    @Volatile internal var isForegroundActive = false
    @Volatile private var foregroundStartPending = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                MusicPlaybackBridge.delegate?.onRemoteSystemPause()
            }
        }
    }

    // Callback ini SENGAJA tidak meneruskan onRemoteAudioDevicesChanged: MusicViewModel
    // sudah mendaftarkan AudioDeviceCallback sendiri buat refresh status output, jadi
    // forward dari sini cuma bikin refreshAudioOutputStatus jalan dua kali tiap colok/cabut.
    // Service hanya menangani auto-play Bluetooth yang butuh snapshot bridge.
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            val snap = MusicPlaybackBridge.latestSnapshot ?: return
            if (!snap.autoPlayOnBluetooth || snap.isPlaying) return
            val hasBt = addedDevices.any { dev ->
                dev.isSink && (
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
                    )
            }
            if (hasBt) {
                MusicPlaybackBridge.delegate?.onRemoteBluetoothConnected()
            }
        }

    }

    override fun onCreate() {
        super.onCreate()
        MusicPlaybackBridge.activeServiceInstance = this
        audioManager = getSystemService(AudioManager::class.java)
        ensureChannel()
        mediaSession = MediaSession(this, "VaultlineMusicSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    MusicPlaybackBridge.delegate?.onRemotePlay()
                }

                override fun onPause() {
                    MusicPlaybackBridge.delegate?.onRemotePause()
                }

                override fun onSkipToNext() {
                    MusicPlaybackBridge.delegate?.onRemoteNext()
                }

                override fun onSkipToPrevious() {
                    MusicPlaybackBridge.delegate?.onRemotePrevious()
                }

                override fun onSeekTo(pos: Long) {
                    if (MusicPlaybackBridge.latestSnapshot?.notifSeekEnabled != false) {
                        MusicPlaybackBridge.delegate?.onRemoteSeekTo(pos.coerceAtLeast(0L))
                    }
                }

                override fun onCustomAction(action: String, extras: Bundle?) {
                    when (action) {
                        CUSTOM_ACTION_FAVORITE -> MusicPlaybackBridge.delegate?.onRemoteToggleLike()
                        CUSTOM_ACTION_SHUFFLE -> MusicPlaybackBridge.delegate?.onRemoteToggleShuffle()
                    }
                }

                override fun onStop() {
                    MusicPlaybackBridge.delegate?.onRemoteStop()
                    stopForegroundCompat()
                    stopSelf()
                }
            })
            isActive = true
        }
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(becomingNoisyReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        }
        runCatching {
            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, null)
            audioDeviceCallbackRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true) {
            foregroundStartPending = true
        }
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> MusicPlaybackBridge.delegate?.onRemotePlayPause()
            ACTION_NEXT -> MusicPlaybackBridge.delegate?.onRemoteNext()
            ACTION_PREV -> MusicPlaybackBridge.delegate?.onRemotePrevious()
            ACTION_TOGGLE_LIKE -> MusicPlaybackBridge.delegate?.onRemoteToggleLike()
            ACTION_TOGGLE_SHUFFLE -> MusicPlaybackBridge.delegate?.onRemoteToggleShuffle()
            ACTION_STOP -> {
                MusicPlaybackBridge.delegate?.onRemoteStop()
                satisfyPendingForegroundStart()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val snap = MusicPlaybackBridge.latestSnapshot
        if (snap == null) {
            satisfyPendingForegroundStart()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        pushToSessionAndNotification(snap, cachedArtBitmap.takeIf { cachedArtUrl == snap.thumbnailUrl })
        maybeLoadArtwork(snap.thumbnailUrl)
        return START_NOT_STICKY
    }

    internal fun updateFromBridge(snapshot: MusicMediaSnapshot) {
        serviceScope.launch {
            pushToSessionAndNotification(snapshot, cachedArtBitmap.takeIf { cachedArtUrl == snapshot.thumbnailUrl })
            maybeLoadArtwork(snapshot.thumbnailUrl)
        }
    }

    private fun maybeLoadArtwork(artUrl: String?) {
        if (!artUrl.isNullOrBlank() && artUrl != cachedArtUrl) {
            cachedArtUrl = artUrl
            serviceScope.launch {
                val bmp = MusicArtworkLoader.load(cacheDir, artUrl)
                if (bmp == null && cachedArtUrl == artUrl) {
                    // Load gagal (jaringan): reset penanda supaya sync berikutnya mencoba lagi,
                    // bukan selamanya terjebak tanpa artwork.
                    cachedArtUrl = null
                }
                if (bmp != null && cachedArtUrl == artUrl) {
                    cachedArtBitmap = bmp
                    MusicPlaybackBridge.latestSnapshot?.let { latest ->
                        if (latest.thumbnailUrl == artUrl) {
                            pushToSessionAndNotification(latest, bmp)
                        }
                    }
                }
            }
        }
    }

    private fun pushToSessionAndNotification(snap: MusicMediaSnapshot, artwork: Bitmap?) {
        val session = mediaSession ?: return
        val visibleArtwork = artwork.takeIf { snap.showLockScreenArt }

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, snap.videoId)
            .putString(MediaMetadata.METADATA_KEY_TITLE, snap.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, snap.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, snap.album.orEmpty())
            .putLong(MediaMetadata.METADATA_KEY_DURATION, snap.durationMs.coerceAtLeast(0L))
            .apply {
                if (snap.queueSize > 0) {
                    putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER, (snap.queueIndex + 1).coerceAtLeast(1).toLong())
                    putLong(MediaMetadata.METADATA_KEY_NUM_TRACKS, snap.queueSize.toLong())
                }
                if (visibleArtwork != null) {
                    putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, visibleArtwork)
                    putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, visibleArtwork)
                }
            }
            .build()
        session.setMetadata(metadata)

        val pbState = when {
            snap.isBuffering -> PlaybackState.STATE_BUFFERING
            snap.isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        var actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_STOP
        if (snap.notifSeekEnabled && snap.durationMs > 0L) {
            actions = actions or PlaybackState.ACTION_SEEK_TO
        }

        val stateBuilder = PlaybackState.Builder()
            .setActions(actions)
            .setState(pbState, snap.positionMs.coerceAtLeast(0L), if (snap.isPlaying) snap.playbackSpeed else 0f)

        // Android 13–16 SystemUI places custom actions in slots 3 (left) & 4 (right) flanking Prev / Play / Next.
        if (snap.showNotifFavorite) {
            stateBuilder.addCustomAction(
                PlaybackState.CustomAction.Builder(
                    CUSTOM_ACTION_FAVORITE,
                    getString(if (snap.isLiked) R.string.music_action_liked else R.string.music_action_like),
                    if (snap.isLiked) R.drawable.ic_notif_star_filled else R.drawable.ic_notif_star_outline,
                ).build(),
            )
        }
        if (snap.showNotifShuffle) {
            stateBuilder.addCustomAction(
                PlaybackState.CustomAction.Builder(
                    CUSTOM_ACTION_SHUFFLE,
                    getString(R.string.music_shuffle),
                    if (snap.shuffleEnabled) R.drawable.ic_notif_shuffle_on else R.drawable.ic_notif_shuffle_off,
                ).build(),
            )
        }

        session.setPlaybackState(stateBuilder.build())

        val notif = buildNotification(snap, session, visibleArtwork)
        val nm = getSystemService(NotificationManager::class.java)
        if (snap.isPlaying || snap.isBuffering) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
                } else {
                    startForeground(NOTIF_ID, notif)
                }
                isForegroundActive = true
                foregroundStartPending = false
            }.onFailure {
                foregroundStartPending = false
                isForegroundActive = false
                runCatching { nm.notify(NOTIF_ID, notif) }
            }
        } else {
            // Service ini bisa saja baru di-start lewat startForegroundService lalu
            // langsung pause sebelum startForeground pertamanya sempat dipanggil:
            // penuhi kewajiban start itu dulu, baru detach. Tanpa ini Android 12+
            // melempar ForegroundServiceDidNotStartInTimeException.
            satisfyPendingForegroundStart()
            isForegroundActive = false
            runCatching {
                stopForeground(STOP_FOREGROUND_DETACH)
                nm.notify(NOTIF_ID, notif)
            }
        }
    }

    private fun buildNotification(
        snap: MusicMediaSnapshot,
        session: MediaSession,
        artwork: Bitmap?,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val likePi = serviceActionPi(ACTION_TOGGLE_LIKE, 10)
        val prevPi = serviceActionPi(ACTION_PREV, 1)
        val playPausePi = serviceActionPi(ACTION_PLAY_PAUSE, 2)
        val nextPi = serviceActionPi(ACTION_NEXT, 3)
        val shufflePi = serviceActionPi(ACTION_TOGGLE_SHUFFLE, 11)

        val playPauseIcon = if (snap.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
        val playPauseLabel = getString(if (snap.isPlaying) R.string.action_pause else R.string.action_resume)

        val visibility = if (snap.showLockScreenArt) {
            Notification.VISIBILITY_PUBLIC
        } else {
            Notification.VISIBILITY_PRIVATE
        }

        val pausePi = serviceActionPi(ACTION_PLAY_PAUSE, 12)
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_music_note)
            .setContentTitle(snap.title)
            .setContentText(snap.artist)
            .setSubText(snap.album?.takeIf { it.isNotBlank() })
            .setLargeIcon(artwork)
            .setContentIntent(openIntent)
            // Swipe-dismiss = pause saja (BitChord tidak memasang deleteIntent): user yang
            // tidak sengaja menggeser notifikasi tidak kehilangan sesi playback-nya.
            .setDeleteIntent(pausePi)
            .setVisibility(visibility)
            .setOnlyAlertOnce(true)
            .setOngoing(snap.isPlaying)

        val compactIndices = mutableListOf<Int>()
        var idx = 0

        if (snap.showNotifFavorite) {
            builder.addAction(
                Notification.Action.Builder(
                    if (snap.isLiked) R.drawable.ic_notif_star_filled else R.drawable.ic_notif_star_outline,
                    getString(if (snap.isLiked) R.string.music_action_liked else R.string.music_action_like),
                    likePi,
                ).build(),
            )
            idx++
        }

        builder.addAction(
            Notification.Action.Builder(
                R.drawable.ic_notif_prev,
                getString(R.string.music_action_previous),
                prevPi,
            ).build(),
        )
        compactIndices.add(idx++)

        builder.addAction(
            Notification.Action.Builder(
                playPauseIcon,
                playPauseLabel,
                playPausePi,
            ).build(),
        )
        compactIndices.add(idx++)

        builder.addAction(
            Notification.Action.Builder(
                R.drawable.ic_notif_next,
                getString(R.string.music_action_next),
                nextPi,
            ).build(),
        )
        compactIndices.add(idx++)

        if (snap.showNotifShuffle) {
            builder.addAction(
                Notification.Action.Builder(
                    if (snap.shuffleEnabled) R.drawable.ic_notif_shuffle_on else R.drawable.ic_notif_shuffle_off,
                    getString(R.string.music_shuffle),
                    shufflePi,
                ).build(),
            )
        }

        builder.setStyle(
            Notification.MediaStyle()
                .setMediaSession(session.sessionToken)
                .setShowActionsInCompactView(compactIndices[0], compactIndices[1], compactIndices[2]),
        )
        return builder.build()
    }

    private fun serviceActionPi(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.music_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    /**
     * Penuhi kewajiban `startForeground()` buat start yang datang lewat
     * `startForegroundService()` (ditandai [EXTRA_STARTED_AS_FOREGROUND]) bila
     * service keburu berhenti/pause sebelum startForeground pertama sempat
     * dipanggil. Tanpa ini Android 12+ melempar
     * ForegroundServiceDidNotStartInTimeException walau service berhenti sendiri.
     */
    private fun satisfyPendingForegroundStart() {
        if (!foregroundStartPending) return
        foregroundStartPending = false
        val notif = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_music_note)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.music_notif_channel_name))
            .setOngoing(false)
            .build()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            isForegroundActive = true
        }.onFailure {
            isForegroundActive = false
        }
    }

    private fun stopForegroundCompat() {
        isForegroundActive = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isForegroundActive = false
        if (MusicPlaybackBridge.activeServiceInstance === this) {
            MusicPlaybackBridge.activeServiceInstance = null
        }
        serviceScope.cancel()
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(becomingNoisyReceiver) }
            noisyReceiverRegistered = false
        }
        if (audioDeviceCallbackRegistered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback) }
            audioDeviceCallbackRegistered = false
        }
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        super.onDestroy()
    }
}
