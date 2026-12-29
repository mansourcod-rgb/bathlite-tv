package com.bathlite.tv

import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.bathlite.tv.data.ChannelRepository
import com.bathlite.tv.data.DefaultChannels
import com.bathlite.tv.data.M3uParser
import com.bathlite.tv.databinding.ActivityMainBinding
import com.bathlite.tv.databinding.DialogAddChannelBinding
import com.bathlite.tv.databinding.DialogImportM3uBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.player.BufferProfile
import com.bathlite.tv.player.PlayerManager
import com.bathlite.tv.player.StreamMode
import com.bathlite.tv.ui.ChannelAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity(), PlayerManager.Listener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: ChannelRepository
    private lateinit var playerManager: PlayerManager
    private lateinit var channelAdapter: ChannelAdapter

    private var allChannels: List<Channel> = emptyList()
    private var filteredChannels: List<Channel> = emptyList()
    private var currentChannel: Channel? = null
    private var selectedCategory: String = CATEGORY_ALL
    private var searchQuery: String = ""
    private var currentMode: StreamMode = StreamMode.ULTRA_LOW
    private var currentBufferProfile: BufferProfile = BufferProfile.STABLE
    private var isFullscreen: Boolean = false
    private var controlsVisible: Boolean = true

    private val uiHandler = Handler(Looper.getMainLooper())
    private val hideControlsRunnable = Runnable { setControlsVisible(false) }

    private var connectivityManager: ConnectivityManager? = null
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            runOnUiThread {
                playerManager.resumeOnNetworkRestored()
            }
        }
    }

    private val openM3uFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importM3uFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = ChannelRepository(this)
        currentMode = repository.getStreamMode()
        currentBufferProfile = repository.getBufferProfile()
        playerManager = PlayerManager(this, this)

        setupRecyclerView()
        setupHeaderAndDialogs()
        setupPlayerControls()
        setupModeChips()
        setupCategoryChipsAndSearch()
        setupBackNavigation()
        registerNetworkMonitor()

        reloadChannelData()

        // Initialize player with weak-internet defaults
        playerManager.buildPlayer(currentMode, currentBufferProfile)
        binding.playerView.player = playerManager.player

        val lastId = repository.getLastChannelId()
        val initialChannel = allChannels.firstOrNull { it.id == lastId } ?: allChannels.firstOrNull()
        initialChannel?.let { selectChannel(it) }
    }

    private fun setupRecyclerView() {
        channelAdapter = ChannelAdapter(
            onChannelClick = { selectChannel(it) },
            onFavoriteClick = { channel ->
                val added = repository.toggleFavorite(channel.id)
                channelAdapter.favoriteIds = repository.getFavorites()
                if (selectedCategory == CATEGORY_FAV) applyFilters()
                val msg = if (added) "أُضيفت إلى المفضلة" else "أُزيلت من المفضلة"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            },
            onCustomLongClick = { channel ->
                confirmDeleteCustomChannel(channel)
            }
        )
        binding.rvChannels.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = channelAdapter
            setHasFixedSize(false)
        }
    }

    private fun setupHeaderAndDialogs() {
        binding.btnBufferSettings.setOnClickListener { showBufferDialog() }
        binding.btnManageChannels.setOnClickListener { showManageChannelsMenu() }
    }

    private fun setupPlayerControls() {
        binding.playerContainer.setOnClickListener {
            setControlsVisible(!controlsVisible)
        }

        binding.btnPlayPause.setOnClickListener {
            val playing = playerManager.togglePlayPause()
            binding.btnPlayPause.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
            scheduleHideControls()
        }

        binding.btnMute.setOnClickListener {
            val muted = playerManager.toggleMute()
            binding.btnMute.setImageResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on)
            scheduleHideControls()
        }

        binding.btnReloadStream.setOnClickListener {
            playerManager.reloadCurrentChannel()
            showStatus(getString(R.string.status_connecting), showSpinner = true, showRetry = false)
            scheduleHideControls()
        }

        binding.btnRetryOverlay.setOnClickListener {
            playerManager.reloadCurrentChannel()
            showStatus(getString(R.string.status_connecting), showSpinner = true, showRetry = false)
        }

        binding.btnPrevChannel.setOnClickListener { switchAdjacentChannel(-1) }
        binding.btnNextChannel.setOnClickListener { switchAdjacentChannel(+1) }
        binding.btnQualityPicker.setOnClickListener { showQualityDialog() }
        binding.btnFullscreen.setOnClickListener { toggleFullscreen() }
    }

    private fun setupModeChips() {
        when (currentMode) {
            StreamMode.AUTO -> binding.chipModeAuto.isChecked = true
            StreamMode.ULTRA_LOW -> binding.chipModeUltraLow.isChecked = true
            StreamMode.LOW -> binding.chipModeLow.isChecked = true
            StreamMode.AUDIO_ONLY -> binding.chipModeAudioOnly.isChecked = true
        }
        updateAudioOnlyVisuals()

        binding.chipGroupModes.setOnCheckedStateChangeListener { _, checkedIds ->
            val mode = when (checkedIds.firstOrNull()) {
                R.id.chipModeAuto -> StreamMode.AUTO
                R.id.chipModeUltraLow -> StreamMode.ULTRA_LOW
                R.id.chipModeLow -> StreamMode.LOW
                R.id.chipModeAudioOnly -> StreamMode.AUDIO_ONLY
                else -> return@setOnCheckedStateChangeListener
            }
            if (mode != currentMode) {
                currentMode = mode
                repository.saveStreamMode(mode)
                playerManager.applyStreamMode(mode)
                updateAudioOnlyVisuals()
                Toast.makeText(this, "وضع البث: ${mode.labelAr}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupCategoryChipsAndSearch() {
        binding.edtSearch.addTextChangedListener { editable ->
            searchQuery = editable?.toString()?.trim().orEmpty()
            applyFilters()
        }

        binding.chipGroupCategories.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedCategory = when (checkedIds.firstOrNull()) {
                R.id.chipCatFav -> CATEGORY_FAV
                R.id.chipCatAlgeria -> "الجزائر"
                R.id.chipCatNews -> "أخبار"
                R.id.chipCatReligion -> "دينية"
                R.id.chipCatCulture -> "منوعات"
                R.id.chipCatCustom -> CATEGORY_CUSTOM
                else -> CATEGORY_ALL
            }
            applyFilters()
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isFullscreen) {
                    toggleFullscreen()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = cm
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, networkCallback) }
    }

    private fun reloadChannelData() {
        allChannels = repository.loadAllChannels()
        channelAdapter.favoriteIds = repository.getFavorites()
        applyFilters()
    }

    private fun applyFilters() {
        val favs = repository.getFavorites()
        filteredChannels = allChannels.filter { ch ->
            val catMatch = when (selectedCategory) {
                CATEGORY_ALL -> true
                CATEGORY_FAV -> favs.contains(ch.id)
                CATEGORY_CUSTOM -> ch.isCustom
                else -> ch.category == selectedCategory
            }
            val searchMatch = searchQuery.isEmpty() ||
                ch.name.contains(searchQuery, ignoreCase = true) ||
                ch.category.contains(searchQuery, ignoreCase = true) ||
                ch.shortCode.contains(searchQuery, ignoreCase = true)
            catMatch && searchMatch
        }
        channelAdapter.submitList(filteredChannels)
        binding.txtChannelsCount.text = getString(R.string.channels_count, filteredChannels.size)
        binding.txtEmptyState.visibility = if (filteredChannels.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun selectChannel(channel: Channel) {
        currentChannel = channel
        repository.saveLastChannelId(channel.id)
        channelAdapter.activeChannelId = channel.id

        binding.txtCurrentChannelOverlay.text = channel.name
        binding.txtNowPlayingTitle.text = channel.name
        binding.txtAudioOnlyChannel.text = channel.name

        if (!isNetworkConnected()) {
            showStatus(getString(R.string.status_offline), showSpinner = false, showRetry = true)
        } else {
            showStatus(getString(R.string.status_connecting), showSpinner = true, showRetry = false)
        }

        playerManager.playChannel(channel)
        setControlsVisible(true)
        scheduleHideControls()
    }

    private fun switchAdjacentChannel(delta: Int) {
        val list = filteredChannels.ifEmpty { allChannels }
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == currentChannel?.id }.takeIf { it >= 0 } ?: 0
        val nextIdx = (currentIdx + delta + list.size) % list.size
        selectChannel(list[nextIdx])
    }

    private fun updateAudioOnlyVisuals() {
        val audioOnly = currentMode.audioOnly
        binding.audioOnlyOverlay.visibility = if (audioOnly) View.VISIBLE else View.GONE
        binding.playerView.visibility = if (audioOnly) View.INVISIBLE else View.VISIBLE
        if (audioOnly) {
            binding.txtAudioOnlyChannel.text = currentChannel?.name.orEmpty()
        }
    }

    private fun showStatus(message: String, showSpinner: Boolean, showRetry: Boolean) {
        binding.statusOverlay.visibility = View.VISIBLE
        binding.txtStatusMessage.text = message
        binding.progressBuffering.visibility = if (showSpinner) View.VISIBLE else View.GONE
        binding.btnRetryOverlay.visibility = if (showRetry) View.VISIBLE else View.GONE
    }

    private fun hideStatus() {
        binding.statusOverlay.visibility = View.GONE
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        binding.controlsOverlay.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) scheduleHideControls() else uiHandler.removeCallbacks(hideControlsRunnable)
    }

    private fun scheduleHideControls() {
        uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.postDelayed(hideControlsRunnable, 4_000L)
    }

    private fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (isFullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            binding.topHeader.visibility = View.GONE
            binding.contentSection.visibility = View.GONE
            binding.playerContainer.layoutParams = binding.playerContainer.layoutParams.apply {
                height = ViewGroup.LayoutParams.MATCH_PARENT
            }
            binding.btnFullscreen.setImageResource(R.drawable.ic_fullscreen_exit)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            binding.topHeader.visibility = View.VISIBLE
            binding.contentSection.visibility = View.VISIBLE
            val heightPx = (220 * resources.displayMetrics.density).toInt()
            binding.playerContainer.layoutParams = binding.playerContainer.layoutParams.apply {
                height = heightPx
            }
            binding.btnFullscreen.setImageResource(R.drawable.ic_fullscreen)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun showQualityDialog() {
        val qualities = playerManager.getAvailableVideoQualities()
        val items = mutableListOf(
            "تلقائي متكيّف (ABR)",
            "توفير قوي (≤360p)",
            "صوت فقط (أقل استهلاك للإنترنت)"
        )
        items.addAll(qualities.map { "ثابت: ${it.label}" })

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.quality_dialog_title)
            .setItems(items.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        binding.chipModeAuto.isChecked = true
                    }
                    1 -> {
                        binding.chipModeUltraLow.isChecked = true
                    }
                    2 -> {
                        binding.chipModeAudioOnly.isChecked = true
                    }
                    else -> {
                        val selected = qualities[which - 3]
                        currentMode = StreamMode.AUTO
                        repository.saveStreamMode(StreamMode.AUTO)
                        binding.chipModeAuto.isChecked = true
                        updateAudioOnlyVisuals()
                        playerManager.selectManualQuality(selected)
                        Toast.makeText(this, "تم تثبيت الجودة: ${selected.label}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }

    private fun showBufferDialog() {
        val profiles = BufferProfile.entries
        val labels = profiles.map { "${it.labelAr}\n${it.descriptionAr}" }.toTypedArray()
        val checked = profiles.indexOf(currentBufferProfile).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.buffer_settings_title)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                val chosen = profiles[which]
                if (chosen != currentBufferProfile) {
                    currentBufferProfile = chosen
                    repository.saveBufferProfile(chosen)
                    playerManager.buildPlayer(currentMode, currentBufferProfile)
                    binding.playerView.player = playerManager.player
                    Toast.makeText(this, "تم التبديل إلى: ${chosen.labelAr}", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }

    private fun showManageChannelsMenu() {
        val options = arrayOf(
            "إضافة قناة برابط مباشر (.m3u8)",
            "استيراد قائمة M3U من رابط إنترنت",
            "استيراد ملف M3U من الهاتف",
            "حذف القنوات المضافة فقط",
            "حول التطبيق"
        )

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_menu_title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showAddChannelDialog()
                    1 -> showImportM3uDialog()
                    2 -> openM3uFileLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/*", "*/*"))
                    3 -> {
                        repository.clearCustomChannels()
                        reloadChannelData()
                        Toast.makeText(this, "تمت استعادة القائمة الافتراضية", Toast.LENGTH_SHORT).show()
                    }
                    4 -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.app_name)
                            .setMessage("${getString(R.string.legal_note)}\n\nمصمم للعمل بأقل استهلاك للبيانات مع التبديل التلقائي للجودة ووضع الصوت فقط وإعادة الاتصال التلقائي.")
                            .setPositiveButton(R.string.btn_close, null)
                            .show()
                    }
                }
            }
            .show()
    }

    private fun showAddChannelDialog() {
        val dialogBinding = DialogAddChannelBinding.inflate(LayoutInflater.from(this))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_channel_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                val name = dialogBinding.edtChannelName.text?.toString()?.trim().orEmpty()
                val url = dialogBinding.edtChannelUrl.text?.toString()?.trim().orEmpty()
                val category = dialogBinding.edtChannelCategory.text?.toString()?.trim().orEmpty().ifEmpty { "مخصصة" }
                if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                    Toast.makeText(this, "الرجاء إدخال رابط بث صحيح يبدأ بـ http أو https", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val finalName = name.ifEmpty { "قناة مخصصة" }
                val channel = Channel(
                    id = "custom_${System.currentTimeMillis()}",
                    name = finalName,
                    url = url,
                    category = category,
                    shortCode = M3uParser.makeShortCode(finalName),
                    badgeColorHex = "#0D9488",
                    qualityHint = "مخصصة",
                    isCustom = true
                )
                repository.addCustomChannels(listOf(channel))
                reloadChannelData()
                selectChannel(channel)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showImportM3uDialog() {
        val dialogBinding = DialogImportM3uBinding.inflate(LayoutInflater.from(this))
        dialogBinding.btnPresetDz.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_DZ_URL)
        }
        dialogBinding.btnPresetNews.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_NEWS_URL)
        }
        dialogBinding.btnPresetAr.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_AR_URL)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.import_m3u_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.btn_import) { _, _ ->
                val url = dialogBinding.edtM3uUrl.text?.toString()?.trim().orEmpty()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    importM3uFromUrl(url)
                } else {
                    Toast.makeText(this, "الرجاء إدخال رابط M3U صحيح", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun importM3uFromUrl(urlString: String) {
        Toast.makeText(this, "جاري تحميل القائمة…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val contentResult = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 20_000
                        setRequestProperty("User-Agent", "BathLite/1.0")
                    }
                    try {
                        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } finally {
                        conn.disconnect()
                    }
                }
            }
            contentResult.onSuccess { text ->
                val parsed = M3uParser.parse(text).take(150) // Keep memory light for low-end devices
                if (parsed.isEmpty()) {
                    Toast.makeText(this@MainActivity, "لم يتم العثور على روابط بث صالحة في القائمة", Toast.LENGTH_LONG).show()
                } else {
                    val added = repository.addCustomChannels(parsed)
                    reloadChannelData()
                    Toast.makeText(this@MainActivity, "تمت إضافة $added قناة جديدة", Toast.LENGTH_LONG).show()
                }
            }.onFailure {
                Toast.makeText(this@MainActivity, "تعذّر تحميل القائمة — تحقق من الاتصال أو الرابط", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun importM3uFromUri(uri: android.net.Uri) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }
            }
            result.onSuccess { text ->
                val parsed = M3uParser.parse(text).take(200)
                if (parsed.isEmpty()) {
                    Toast.makeText(this@MainActivity, "الملف لا يحتوي على روابط بث صالحة", Toast.LENGTH_LONG).show()
                } else {
                    val added = repository.addCustomChannels(parsed)
                    reloadChannelData()
                    Toast.makeText(this@MainActivity, "تمت إضافة $added قناة من الملف", Toast.LENGTH_LONG).show()
                }
            }.onFailure {
                Toast.makeText(this@MainActivity, "تعذّر قراءة الملف المحدد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmDeleteCustomChannel(channel: Channel) {
        MaterialAlertDialogBuilder(this)
            .setTitle("حذف القناة")
            .setMessage("هل تريد حذف «${channel.name}»؟")
            .setPositiveButton("حذف") { _, _ ->
                repository.removeCustomChannel(channel.id)
                reloadChannelData()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun isNetworkConnected(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // region PlayerManager.Listener

    override fun onPlaybackStateChanged(isBuffering: Boolean, isPlaying: Boolean, isReady: Boolean) {
        runOnUiThread {
            if (isBuffering) {
                showStatus(getString(R.string.status_buffering), showSpinner = true, showRetry = false)
                binding.txtLiveBadge.text = "تحميل…"
            } else if (isReady) {
                hideStatus()
                binding.btnPlayPause.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                binding.txtLiveBadge.text = if (isPlaying) getString(R.string.status_live) else getString(R.string.status_paused)
            }
        }
    }

    override fun onReconnecting(attempt: Int, maxAttempts: Int) {
        runOnUiThread {
            showStatus(
                getString(R.string.status_reconnecting, attempt, maxAttempts),
                showSpinner = true,
                showRetry = true
            )
            binding.txtLiveBadge.text = "اتصال…"
        }
    }

    override fun onPlaybackError(message: String) {
        runOnUiThread {
            showStatus(message, showSpinner = false, showRetry = true)
            binding.txtLiveBadge.text = "متوقف"
        }
    }

    override fun onTelemetryUpdated(resolutionLabel: String, bandwidthLabel: String, bufferSeconds: Long) {
        runOnUiThread {
            binding.txtTelemetryPill.text = "$resolutionLabel • $bandwidthLabel"
            binding.txtNetworkStats.text = "$resolutionLabel  |  $bandwidthLabel  |  ${bufferSeconds}ث"
            binding.txtBufferInfo.text = "تخزين: ${bufferSeconds}ث"
        }
    }

    override fun onTracksChanged() {
        // Tracks updated; quality picker dynamically reads from PlayerManager
    }

    // endregion

    override fun onStop() {
        super.onStop()
        playerManager.pausePlayback()
    }

    override fun onDestroy() {
        uiHandler.removeCallbacksAndMessages(null)
        connectivityManager?.let {
            runCatching { it.unregisterNetworkCallback(networkCallback) }
        }
        playerManager.release()
        super.onDestroy()
    }

    companion object {
        private const val CATEGORY_ALL = "ALL"
        private const val CATEGORY_FAV = "FAV"
        private const val CATEGORY_CUSTOM = "CUSTOM"
    }
}
