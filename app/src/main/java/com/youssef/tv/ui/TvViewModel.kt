package com.youssef.tv.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.youssef.tv.BuildConfig
import com.youssef.tv.data.Channel
import com.youssef.tv.data.Addresses
import com.youssef.tv.data.ChannelProbe
import com.youssef.tv.data.Health
import com.youssef.tv.data.HealthStore
import com.youssef.tv.data.FetchFailure
import com.youssef.tv.data.M3uParser
import com.youssef.tv.data.PlaylistFetcher
import com.youssef.tv.data.Playlist
import com.youssef.tv.data.PlaylistStore
import com.youssef.tv.data.Settings
import com.youssef.tv.update.UpdateChecker
import com.youssef.tv.update.UpdateInfo
import com.youssef.tv.update.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.sync.Semaphore

class TvViewModel(app: Application) : AndroidViewModel(app) {

    private companion object {
        /** Four probes at a time: quick enough to be useful, polite enough not to hammer anyone. */
        const val PROBE_PARALLELISM = 4
    }

    val settings = Settings(app)
    private val store = PlaylistStore(app)
    private val healthStore = HealthStore(app)
    private val updater = UpdateChecker(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Where the app is: idle, importing a playlist, or holding the reason it failed. */
    sealed class Stage {
        data object Idle : Stage()
        /** Percent of the playlist downloaded; 0 when the server does not say how big it is. */
        data class Importing(val percent: Int = 0) : Stage()
        data class Failed(val key: String) : Stage()
    }

    private val _link = MutableStateFlow("")
    val link: StateFlow<String> = _link

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _searchOpen = MutableStateFlow(false)
    val searchOpen: StateFlow<Boolean> = _searchOpen

    private val _playlist = MutableStateFlow(store.load())
    val playlist: StateFlow<Playlist> = _playlist

    private val _favorites = MutableStateFlow(store.favorites())
    val favorites: StateFlow<Set<String>> = _favorites

    private val _stage = MutableStateFlow<Stage>(Stage.Idle)
    val stage: StateFlow<Stage> = _stage

    private val _sheet = MutableStateFlow<Channel?>(null)
    val sheet: StateFlow<Channel?> = _sheet

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val update: StateFlow<UpdateState> = _update

    private val _playing = MutableStateFlow<Channel?>(null)
    val playing: StateFlow<Channel?> = _playing

    private val _playerOpen = MutableStateFlow(false)
    val playerOpen: StateFlow<Boolean> = _playerOpen

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError

    private val _buffering = MutableStateFlow(false)
    val buffering: StateFlow<Boolean> = _buffering

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted

    /** Which channels answered the last health check, and when it ran. */
    private val _health = MutableStateFlow(healthStore.load())
    val health: StateFlow<Health> = _health

    private val _probe = MutableStateFlow<ProbeState>(ProbeState.Idle)
    val probe: StateFlow<ProbeState> = _probe

    /** Failed plays in this session, per channel: the second failure marks it dead by itself. */
    private val playFailures = HashMap<String, Int>()
    private var probeJob: Job? = null

    sealed class ProbeState {
        data object Idle : ProbeState()
        data class Running(val done: Int, val total: Int) : ProbeState()
        data class Done(val dead: Int, val total: Int, val checkedAt: Long) : ProbeState()
    }

    init {
        // The field opens on the playlist the app already has, so a refresh is one tap.
        // A default address only exists when the build was given one through a secret.
        _link.value = _playlist.value.source.ifEmpty { BuildConfig.PLAYLIST_URL }
        checkUpdate(silent = true)
    }

    val player: ExoPlayer by lazy {
        ExoPlayer.Builder(getApplication()).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    _buffering.value = state == Player.STATE_BUFFERING
                }

                override fun onPlayerError(error: PlaybackException) {
                    _buffering.value = false
                    _playerError.value = error.errorCodeName
                    // Two failures on the same channel is the app's own evidence that it is down,
                    // and it costs nothing to record it: the list dims it from then on.
                    val channel = _playing.value ?: return
                    val failures = (playFailures[channel.key] ?: 0) + 1
                    playFailures[channel.key] = failures
                    if (failures >= 2) markDead(channel.key)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        _playerError.value = null
                        _playing.value?.let { playFailures.remove(it.key) }
                    }
                }
            })
        }
    }

    fun setLink(value: String) {
        _link.value = value
    }

    /**
     * The X in the field empties the field. It does not touch the playlist, the stars, the
     * search or the failure card: an import that failed stays on screen with its reason and its
     * retry until an import succeeds.
     */
    fun clearLink() {
        _link.value = ""
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    fun toggleSearch() {
        _searchOpen.value = !_searchOpen.value
        if (!_searchOpen.value) _query.value = ""
    }

    fun pasteFromClipboard() {
        val manager = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = manager.primaryClip?.getItemAt(0)?.coerceToText(getApplication())?.toString()?.trim()
        if (!text.isNullOrEmpty()) _link.value = text
    }

    /** Import what is in the field. Also the refresh path when the field holds the saved address. */
    fun import() {
        val typed = _link.value
        if (typed.isBlank()) {
            _stage.value = Stage.Failed("EMPTY_INPUT")
            return
        }
        val address = Addresses.normalize(typed)
        if (address == null) {
            _stage.value = Stage.Failed("INVALID")
            return
        }
        // The field shows what will be fetched, so a cleaned address is visible before it is used.
        _link.value = address
        _stage.value = Stage.Importing(0)
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    PlaylistFetcher().fetch(address) { percent ->
                        _stage.value = Stage.Importing(percent)
                    }
                }
            }
            val body = result.getOrNull()
            if (body == null) {
                val failure = result.exceptionOrNull() as? FetchFailure
                _stage.value = Stage.Failed(failure?.key ?: "NETWORK")
                return@launch
            }
            finishImport(body, address)
        }
    }

    /** Import a playlist picked from the device. The file is read once and kept by the app. */
    fun importFile(uri: Uri) {
        _stage.value = Stage.Importing(0)
        scope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    }
                }
            }.getOrNull()
            if (text == null) {
                _stage.value = Stage.Failed("FILE")
                return@launch
            }
            val name = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.query(uri, null, null, null, null)
                        ?.use { cursor ->
                            val i = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (i >= 0 && cursor.moveToFirst()) cursor.getString(i) else null
                        }
                }
            }.getOrNull() ?: "playlist.m3u"
            finishImport(text, name)
        }
    }

    private suspend fun finishImport(text: String, source: String) {
        val channels = withContext(Dispatchers.Default) { M3uParser.parse(text) }
        if (channels.isEmpty()) {
            _stage.value = Stage.Failed(if (M3uParser.looksLikePlaylist(text)) "NO_CHANNELS" else "NOT_PLAYLIST")
            return
        }
        val playlist = Playlist(channels = channels, source = source, updatedAt = System.currentTimeMillis())
        withContext(Dispatchers.IO) { store.save(playlist) }
        _playlist.value = playlist
        _link.value = source
        _stage.value = Stage.Idle
        toast(s().toastRefreshed)
    }

    fun refresh() {
        val source = _playlist.value.source.ifEmpty { _link.value }
        if (source.isBlank()) {
            _stage.value = Stage.Failed("EMPTY_INPUT")
            return
        }
        if (!source.startsWith("http", true)) {
            // A playlist imported from a file is refreshed by importing the file again.
            toast(s().toastRefreshed)
            return
        }
        _link.value = source
        import()
    }

    fun openSheet(channel: Channel) {
        _sheet.value = channel
    }

    fun closeSheet() {
        _sheet.value = null
    }

    fun toggleFavorite(channel: Channel) {
        val next = _favorites.value.toMutableSet()
        val added = if (next.contains(channel.key)) {
            next.remove(channel.key)
            false
        } else {
            next.add(channel.key)
            true
        }
        _favorites.value = next
        store.setFavorites(next)
        toast(if (added) s().toastFavorite else s().toastUnfavorite)
    }

    fun removeFavorite(channel: Channel) {
        val next = _favorites.value.toMutableSet()
        next.remove(channel.key)
        _favorites.value = next
        store.setFavorites(next)
        toast(s().toastRemoved)
    }

    fun copyLink(channel: Channel) {
        val manager = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(android.content.ClipData.newPlainText("url", channel.url))
        toast(s().toastCopied)
    }

    fun play(channel: Channel) {
        _playing.value = channel
        _playerError.value = null
        _playerOpen.value = true
        _buffering.value = true
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
    }

    fun closePlayer() {
        player.stop()
        _playerOpen.value = false
        _playing.value = null
        _playerError.value = null
        _buffering.value = false
    }

    fun retryPlayback() {
        _playerError.value = null
        _buffering.value = true
        player.prepare()
        player.play()
    }

    /**
     * Probes every channel once, four at a time: enough to finish an 11,000-entry playlist in a
     * reasonable time without turning the app into a load test for the providers.
     */
    fun startProbe() {
        if (probeJob?.isActive == true) return
        val channels = _playlist.value.channels
        if (channels.isEmpty()) {
            toast(s().toastNoPlaylist)
            return
        }
        val total = channels.size
        val done = AtomicInteger(0)
        val dead = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        _probe.value = ProbeState.Running(0, total)
        probeJob = scope.launch {
            try {
                val probe = ChannelProbe()
                val gate = Semaphore(PROBE_PARALLELISM)
                coroutineScope {
                    channels.forEach { channel ->
                        launch(Dispatchers.IO) {
                            gate.acquire()
                            try {
                                if (!probe.isAlive(channel.url)) dead.add(channel.key)
                            } finally {
                                gate.release()
                                _probe.value = ProbeState.Running(done.incrementAndGet(), total)
                            }
                        }
                    }
                }
                val at = System.currentTimeMillis()
                val health = Health(dead = dead, checkedAt = at, checkedCount = total)
                withContext(Dispatchers.IO) { healthStore.save(health) }
                _health.value = health
                _probe.value = ProbeState.Done(dead.size, total, at)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                _probe.value = ProbeState.Idle
            }
        }
    }

    fun cancelProbe() {
        probeJob?.cancel()
        probeJob = null
        _probe.value = ProbeState.Idle
    }

    fun markDead(url: String) {
        val current = _health.value
        if (current.dead.contains(url)) return
        val next = current.copy(dead = current.dead + url)
        _health.value = next
        scope.launch(Dispatchers.IO) { healthStore.save(next) }
    }

    fun toggleMute() {
        val next = !_muted.value
        _muted.value = next
        player.volume = if (next) 0f else 1f
    }

    fun checkUpdate(silent: Boolean = false) {
        if (_update.value is UpdateState.Checking || _update.value is UpdateState.Downloading) return
        _update.value = UpdateState.Checking
        scope.launch {
            val info = runCatching { updater.check() }.getOrNull()
            _update.value = when {
                info == null -> if (silent) UpdateState.Idle else UpdateState.Failed("network")
                info.versionCode <= currentVersionCode() -> UpdateState.UpToDate
                else -> {
                    runCatching { updater.notifyOnce(info) }
                    UpdateState.Available(info)
                }
            }
        }
    }

    fun downloadUpdate(info: UpdateInfo) {
        _update.value = UpdateState.Downloading(0)
        scope.launch {
            val file = runCatching {
                updater.download(info) { percent -> _update.value = UpdateState.Downloading(percent) }
            }.getOrNull()
            _update.value = if (file != null) {
                UpdateState.Ready(file, info)
            } else {
                UpdateState.Failed("download")
            }
        }
    }

    fun installUpdate(file: File) {
        if (!updater.canInstall()) {
            updater.openInstallPermission()
            return
        }
        updater.install(file)
    }

    private fun currentVersionCode(): Long = runCatching {
        val info = getApplication<Application>().packageManager
            .getPackageInfo(getApplication<Application>().packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }.getOrDefault(0L)

    private fun s(): Strings = stringsFor(settings.english.value)

    fun toast(text: String) {
        _toast.value = text
    }

    fun clearToast() {
        _toast.value = null
    }

    override fun onCleared() {
        super.onCleared()
        player.release()
    }
}
