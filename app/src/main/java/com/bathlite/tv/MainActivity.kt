package com.bathlite.tv

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.bathlite.tv.data.ChannelOrigin
import com.bathlite.tv.data.ChannelPopularity
import com.bathlite.tv.data.ChannelRepository
import com.bathlite.tv.data.CountryNames
import com.bathlite.tv.data.DefaultChannels
import com.bathlite.tv.data.GlobalChannelRankings
import com.bathlite.tv.data.M3uParser
import com.bathlite.tv.data.PlaylistSource
import com.bathlite.tv.data.SortMode
import com.bathlite.tv.databinding.ActivityMainBinding
import com.bathlite.tv.databinding.DialogAddChannelBinding
import com.bathlite.tv.databinding.DialogCountryFilterBinding
import com.bathlite.tv.databinding.DialogGlobalGuideBinding
import com.bathlite.tv.databinding.DialogImportM3uBinding
import com.bathlite.tv.databinding.DialogImportProgressBinding
import com.bathlite.tv.databinding.ItemSheetOptionBinding
import com.bathlite.tv.databinding.SheetManageChannelsBinding
import com.bathlite.tv.databinding.SheetOptionListBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats
import com.bathlite.tv.player.BufferProfile
import com.bathlite.tv.player.PlayerManager
import com.bathlite.tv.player.StreamMode
import com.bathlite.tv.ui.CategoryGridAdapter
import com.bathlite.tv.ui.CategorySummary
import com.bathlite.tv.ui.ChannelAdapter
import com.bathlite.tv.ui.GlobalGuideAdapter
import com.bathlite.tv.ui.GlobalGuideRow
import com.bathlite.tv.ui.TopSectionItem
import com.bathlite.tv.ui.TopSectionsAdapter
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : AppCompatActivity(), PlayerManager.Listener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: ChannelRepository
    private lateinit var playerManager: PlayerManager
    private lateinit var channelAdapter: ChannelAdapter
    private lateinit var topSectionsAdapter: TopSectionsAdapter
    private lateinit var categoryGridAdapter: CategoryGridAdapter

    private enum class MainTab { TOP_GLOBAL, CATEGORIES, ALL_CHANNELS }
    private enum class TopScope { ALL, ARABIC, FOREIGN, CATEGORIES }

    private var allChannels: List<Channel> = DefaultChannels.list
    private var filteredChannels: List<Channel> = DefaultChannels.list
    private var currentChannel: Channel? = null
    private var activeTab: MainTab = MainTab.TOP_GLOBAL
    private var selectedCategory: String = CATEGORY_ALL
    private var selectedCountry: String = COUNTRY_ALL
    private var selectedOrigin: ChannelOrigin = ChannelOrigin.ALL
    private var selectedSortMode: SortMode = SortMode.GLOBAL_POPULAR
    private var selectedTopScope: TopScope = TopScope.ALL
    private var suppressFilterCallbacks: Boolean = false
    private var searchQuery: String = ""
    private var currentMode: StreamMode = StreamMode.ULTRA_LOW
    private var lastNonAudioMode: StreamMode = StreamMode.ULTRA_LOW
    private var currentBufferProfile: BufferProfile = BufferProfile.STABLE
    private var resizeModeIndex: Int = 0
    private var isFullscreen: Boolean = false
    private var controlsVisible: Boolean = true
    private lateinit var nowPlayingAvatarBg: GradientDrawable

    // Cached global metadata computed off the UI thread when channel list reloads
    private var originCache: Map<String, Boolean> = emptyMap()
    private var globalScoreCache: Map<String, Int> = emptyMap()

    private var channelStats: MutableMap<String, ChannelStats> = HashMap()
    private var pendingWatchRecordChannelId: String? = null
    private var activeWatchChannelId: String? = null
    private var activeWatchStartElapsedMs: Long = 0L

    private var filterJob: Job? = null
    private var topSectionsJob: Job? = null
    private var categoriesJob: Job? = null
    private var searchJob: Job? = null
    private var importJob: Job? = null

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
        if (!currentMode.audioOnly) lastNonAudioMode = currentMode
        currentBufferProfile = repository.getBufferProfile()
        playerManager = PlayerManager(this, this)

        nowPlayingAvatarBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF0D9488.toInt(), 0xFF0F766E.toInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 9f * resources.displayMetrics.density
        }
        binding.txtNowPlayingAvatar.background = nowPlayingAvatarBg

        setupRecyclerViews()
        setupViewSwitcher()
        setupHeaderAndDialogs()
        setupPlayerControls()
        setupModeChips()
        setupCategoryChipsAndSearch()
        setupBackNavigation()
        registerNetworkMonitor()

        // Show defaults immediately so startup is instant, then load saved SQLite channels asynchronously
        channelAdapter.setFavorites(repository.getFavorites())
        updateSortChipLabel()
        setActiveTab(MainTab.TOP_GLOBAL)
        rebuildGlobalCachesAndViews(DefaultChannels.list)

        playerManager.buildPlayer(currentMode, currentBufferProfile)
        binding.playerView.player = playerManager.player

        val lastId = repository.getLastChannelId()
        reloadChannelData { loaded ->
            if (currentChannel == null) {
                val initialChannel = loaded.firstOrNull { it.id == lastId }
                    ?: ChannelPopularity.sortByGlobalPopularity(loaded, deduplicateBrands = true).firstOrNull()
                    ?: loaded.firstOrNull()
                initialChannel?.let { selectChannel(it) }
            }
        }
    }

    private fun toggleFavoriteForChannel(channel: Channel) {
        val added = repository.toggleFavorite(channel.id)
        val favs = repository.getFavorites()
        channelAdapter.updateFavorite(channel.id, favs)
        topSectionsAdapter.updateSelectionState(currentChannel?.id, favs)
        if (currentChannel?.id == channel.id) {
            updateNowPlayingFavIcon(added)
        }
        if (selectedCategory == CATEGORY_FAV) applyFilters(immediate = true)
        val msg = if (added) "أُضيفت إلى المفضلة" else "أُزيلت من المفضلة"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun updateNowPlayingFavIcon(isFav: Boolean) {
        binding.btnNowPlayingFav.setImageResource(
            if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
        )
    }

    private fun setupRecyclerViews() {
        val onFavoriteToggle: (Channel) -> Unit = { channel ->
            toggleFavoriteForChannel(channel)
        }

        val onLongDelete: (Channel) -> Unit = { channel ->
            confirmDeleteCustomChannel(channel)
        }

        channelAdapter = ChannelAdapter(
            onChannelClick = { selectChannel(it) },
            onFavoriteClick = onFavoriteToggle,
            onCustomLongClick = onLongDelete
        )
        binding.rvChannels.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = channelAdapter
            setHasFixedSize(false)
            itemAnimator = null
        }

        topSectionsAdapter = TopSectionsAdapter(
            onChannelClick = { selectChannel(it) },
            onFavoriteClick = onFavoriteToggle,
            onCustomLongClick = onLongDelete,
            onSeeAllClick = { section -> navigateFromSectionSeeAll(section) },
            onImportWorldClick = { importM3uFromUrl(DefaultChannels.PRESET_WORLD_URL) },
            onOpenGlobalGuideClick = { showGlobalGuideDialog() }
        )
        binding.rvTopChannels.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = topSectionsAdapter
            setHasFixedSize(false)
            itemAnimator = null
        }

        categoryGridAdapter = CategoryGridAdapter { summary ->
            navigateToCategory(summary.category)
        }
        binding.rvCategoriesGrid.apply {
            layoutManager = GridLayoutManager(this@MainActivity, 2)
            adapter = categoryGridAdapter
            setHasFixedSize(false)
            itemAnimator = null
        }
    }

    private fun setupViewSwitcher() {
        binding.tabTopWatched.setOnClickListener { setActiveTab(MainTab.TOP_GLOBAL) }
        binding.tabCategories.setOnClickListener { setActiveTab(MainTab.CATEGORIES) }
        binding.tabAllChannels.setOnClickListener { setActiveTab(MainTab.ALL_CHANNELS) }

        binding.chipGroupTopScope.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedTopScope = when (checkedIds.firstOrNull()) {
                R.id.chipTopArabic -> TopScope.ARABIC
                R.id.chipTopForeign -> TopScope.FOREIGN
                R.id.chipTopCategories -> TopScope.CATEGORIES
                else -> TopScope.ALL
            }
            rebuildTopSections()
        }
    }

    private fun setActiveTab(tab: MainTab) {
        activeTab = tab
        binding.topChannelsSection.visibility = if (tab == MainTab.TOP_GLOBAL) View.VISIBLE else View.GONE
        binding.categoriesSection.visibility = if (tab == MainTab.CATEGORIES) View.VISIBLE else View.GONE
        binding.allChannelsSection.visibility = if (tab == MainTab.ALL_CHANNELS) View.VISIBLE else View.GONE

        val activeText = ContextCompat.getColor(this, R.color.bg_obsidian)
        val inactiveText = ContextCompat.getColor(this, R.color.text_secondary)

        fun styleTab(
            container: View,
            icon: android.widget.ImageView,
            label: android.widget.TextView,
            active: Boolean
        ) {
            if (active) {
                container.setBackgroundResource(R.drawable.bg_segmented_active)
                icon.setColorFilter(activeText)
                label.setTextColor(activeText)
            } else {
                container.background = null
                icon.setColorFilter(inactiveText)
                label.setTextColor(inactiveText)
            }
        }

        styleTab(binding.tabTopWatched, binding.iconTabTop, binding.txtTabTop, tab == MainTab.TOP_GLOBAL)
        styleTab(binding.tabCategories, binding.iconTabCategories, binding.txtTabCategories, tab == MainTab.CATEGORIES)
        styleTab(binding.tabAllChannels, binding.iconTabAll, binding.txtTabAll, tab == MainTab.ALL_CHANNELS)

        when (tab) {
            MainTab.TOP_GLOBAL -> rebuildTopSections()
            MainTab.CATEGORIES -> rebuildCategoriesGrid()
            MainTab.ALL_CHANNELS -> applyFilters(immediate = false)
        }
    }

    private fun navigateFromSectionSeeAll(section: TopSectionItem.CarouselSection) {
        suppressFilterCallbacks = true
        try {
            selectedOrigin = section.targetOrigin
            when (section.targetOrigin) {
                ChannelOrigin.ALL -> binding.chipOriginAll.isChecked = true
                ChannelOrigin.ARABIC -> binding.chipOriginArabic.isChecked = true
                ChannelOrigin.FOREIGN -> binding.chipOriginForeign.isChecked = true
            }

            selectedCategory = section.targetCategory ?: CATEGORY_ALL
            binding.chipGroupCategories.check(categoryChipIdFor(selectedCategory))

            selectedCountry = COUNTRY_ALL
            updateCountryButtonText()

            selectedSortMode = SortMode.GLOBAL_POPULAR
            updateSortChipLabel()
            binding.edtSearch.setText("")
            searchQuery = ""
        } finally {
            suppressFilterCallbacks = false
        }
        setActiveTab(MainTab.ALL_CHANNELS)
        applyFilters(immediate = true)
    }

    private fun navigateToCategory(category: String) {
        suppressFilterCallbacks = true
        try {
            selectedOrigin = ChannelOrigin.ALL
            binding.chipOriginAll.isChecked = true
            selectedCategory = category
            binding.chipGroupCategories.check(categoryChipIdFor(category))
            selectedCountry = COUNTRY_ALL
            updateCountryButtonText()
            selectedSortMode = SortMode.GLOBAL_POPULAR
            updateSortChipLabel()
            binding.edtSearch.setText("")
            searchQuery = ""
        } finally {
            suppressFilterCallbacks = false
        }
        setActiveTab(MainTab.ALL_CHANNELS)
        applyFilters(immediate = true)
    }

    private fun categoryChipIdFor(category: String): Int = when (category) {
        CATEGORY_FAV -> R.id.chipCatFav
        "الجزائر" -> R.id.chipCatAlgeria
        "أخبار" -> R.id.chipCatNews
        "رياضة" -> R.id.chipCatSports
        "أفلام ومسلسلات" -> R.id.chipCatMovies
        "أطفال" -> R.id.chipCatKids
        "دينية" -> R.id.chipCatReligion
        "وثائقيات" -> R.id.chipCatDocs
        "موسيقى" -> R.id.chipCatMusic
        "منوعات" -> R.id.chipCatCulture
        CATEGORY_CUSTOM -> R.id.chipCatCustom
        else -> R.id.chipCatAll
    }

    private fun setupHeaderAndDialogs() {
        binding.btnGlobalInfo.setOnClickListener { showGlobalInfoDialog() }
        binding.btnBufferSettings.setOnClickListener { showBufferDialog() }
        binding.btnManageChannels.setOnClickListener { showManageChannelsMenu() }
    }

    private fun openTv96Matches() {
        val view = layoutInflater.inflate(R.layout.dialog_matches_webview, null)
        val webView = view.findViewById<WebView>(R.id.matchesWebView)
        val progress = view.findViewById<ProgressBar>(R.id.matchesProgress)
        val closeButton = view.findViewById<ImageButton>(R.id.btnCloseMatches)
        val reloadButton = view.findViewById<ImageButton>(R.id.btnReloadMatches)

        val dialog = AlertDialog.Builder(this, R.style.Theme_BathLite)
            .setView(view)
            .setCancelable(true)
            .create()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                progress.visibility = View.VISIBLE
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    progress.visibility = View.GONE
                }
            }
        }

        closeButton.setOnClickListener { dialog.dismiss() }
        reloadButton.setOnClickListener { webView.reload() }
        dialog.setOnDismissListener {
            webView.stopLoading()
            webView.destroy()
        }
        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.96).toInt(),
            (resources.displayMetrics.heightPixels * 0.88).toInt()
        )
        webView.loadUrl(DefaultChannels.TV96_MATCHES_URL)
    }

    private fun showGlobalInfoDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.global_info_title)
            .setMessage(R.string.global_info_message)
            .setPositiveButton(R.string.global_guide_btn) { _, _ -> showGlobalGuideDialog() }
            .setNegativeButton(R.string.btn_close, null)
            .show()
    }

    private fun showGlobalGuideDialog() {
        val dialogBinding = DialogGlobalGuideBinding.inflate(LayoutInflater.from(this))
        val snapshot = allChannels
        val dialog = BottomSheetDialog(this).apply {
            setContentView(dialogBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        dialogBinding.btnCloseGuide.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnImportWorldFromGuide.setOnClickListener {
            dialog.dismiss()
            importM3uFromUrl(DefaultChannels.PRESET_WORLD_URL)
        }

        val guideAdapter = GlobalGuideAdapter { row ->
            val playable = row.playableChannel
            if (playable != null) {
                dialog.dismiss()
                selectChannel(playable)
            } else {
                Toast.makeText(
                    this,
                    "القناة غير مضافة حالياً — اضغط «استيراد قنوات العالم» لتحميلها",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        dialogBinding.rvGlobalGuide.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = guideAdapter
            itemAnimator = null
        }

        fun loadGuide(origin: ChannelOrigin, category: String?) {
            lifecycleScope.launch {
                val rows = withContext(Dispatchers.Default) {
                    val entries = GlobalChannelRankings.referenceList(origin, category)
                    // Build lookup from canonicalId -> best playable Channel
                    val playableMap = HashMap<String, Channel>()
                    val ranked = ChannelPopularity.rankByGlobalPopularity(snapshot, deduplicateBrands = true)
                    for (rc in ranked) {
                        val cid = rc.matchedBrand?.canonicalId ?: continue
                        playableMap.putIfAbsent(cid, rc.channel)
                    }
                    entries.mapIndexed { idx, entry ->
                        GlobalGuideRow(
                            rank = idx + 1,
                            entry = entry,
                            playableChannel = playableMap[entry.canonicalId]
                        )
                    }
                }
                guideAdapter.submitList(rows)
            }
        }

        dialogBinding.chipGroupGuideFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            when (checkedIds.firstOrNull()) {
                R.id.chipGuideForeign -> loadGuide(ChannelOrigin.FOREIGN, null)
                R.id.chipGuideNews -> loadGuide(ChannelOrigin.ALL, "أخبار")
                R.id.chipGuideSports -> loadGuide(ChannelOrigin.ALL, "رياضة")
                R.id.chipGuideMovies -> loadGuide(ChannelOrigin.ALL, "أفلام ومسلسلات")
                R.id.chipGuideKids -> loadGuide(ChannelOrigin.ALL, "أطفال")
                R.id.chipGuideDocs -> loadGuide(ChannelOrigin.ALL, "وثائقيات")
                R.id.chipGuideReligion -> loadGuide(ChannelOrigin.ALL, "دينية")
                R.id.chipGuideMusic -> loadGuide(ChannelOrigin.ALL, "موسيقى")
                R.id.chipGuideCulture -> loadGuide(ChannelOrigin.ALL, "منوعات")
                else -> loadGuide(ChannelOrigin.ARABIC, null)
            }
        }

        loadGuide(ChannelOrigin.ARABIC, null)
        dialog.show()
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

        binding.btnNextOnError.setOnClickListener {
            switchAdjacentChannel(+1)
        }

        binding.btnExitAudioOnly.setOnClickListener {
            val targetChipId = when (lastNonAudioMode) {
                StreamMode.AUTO -> R.id.chipModeAuto
                StreamMode.LOW -> R.id.chipModeLow
                else -> R.id.chipModeUltraLow
            }
            binding.chipGroupModes.check(targetChipId)
        }

        binding.btnAspectRatio.setOnClickListener {
            cycleAspectRatio()
            scheduleHideControls()
        }

        binding.btnNowPlayingFav.setOnClickListener {
            currentChannel?.let { toggleFavoriteForChannel(it) }
        }

        binding.btnPrevChannel.setOnClickListener { switchAdjacentChannel(-1) }
        binding.btnNextChannel.setOnClickListener { switchAdjacentChannel(+1) }
        binding.btnQualityPicker.setOnClickListener { showQualityDialog() }
        binding.btnFullscreen.setOnClickListener { toggleFullscreen() }
    }

    @OptIn(UnstableApi::class)
    private fun cycleAspectRatio() {
        resizeModeIndex = (resizeModeIndex + 1) % 3
        val (mode, label) = when (resizeModeIndex) {
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "ملء الشاشة (مقصوص)"
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL to "تمدد كامل"
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT to "تناسب أصلي"
        }
        binding.playerView.resizeMode = mode
        Toast.makeText(this, "أبعاد الصورة: $label", Toast.LENGTH_SHORT).show()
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
                if (!mode.audioOnly) lastNonAudioMode = mode
                repository.saveStreamMode(mode)
                playerManager.applyStreamMode(mode)
                updateAudioOnlyVisuals()
                Toast.makeText(this, "وضع البث: ${mode.labelAr}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupCategoryChipsAndSearch() {
        binding.edtSearch.addTextChangedListener { editable ->
            val newQuery = editable?.toString()?.trim().orEmpty()
            binding.btnClearSearch.visibility = if (newQuery.isNotEmpty()) View.VISIBLE else View.GONE
            if (suppressFilterCallbacks) return@addTextChangedListener
            if (newQuery != searchQuery) {
                searchQuery = newQuery
                searchJob?.cancel()
                searchJob = lifecycleScope.launch {
                    delay(180L)
                    applyFilters(immediate = true)
                }
            }
        }

        binding.btnClearSearch.setOnClickListener {
            binding.edtSearch.setText("")
        }

        binding.btnCountryFilter.setOnClickListener {
            showCountryFilterDialog()
        }

        binding.btnResetFilters.setOnClickListener {
            suppressFilterCallbacks = true
            try {
                selectedOrigin = ChannelOrigin.ALL
                binding.chipOriginAll.isChecked = true
                selectedCategory = CATEGORY_ALL
                binding.chipGroupCategories.check(R.id.chipCatAll)
                selectedCountry = COUNTRY_ALL
                updateCountryButtonText()
                binding.edtSearch.setText("")
                searchQuery = ""
            } finally {
                suppressFilterCallbacks = false
            }
            applyFilters(immediate = true)
        }

        binding.chipGroupOrigin.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressFilterCallbacks) return@setOnCheckedStateChangeListener
            selectedOrigin = when (checkedIds.firstOrNull()) {
                R.id.chipOriginArabic -> ChannelOrigin.ARABIC
                R.id.chipOriginForeign -> ChannelOrigin.FOREIGN
                else -> ChannelOrigin.ALL
            }
            applyFilters(immediate = true)
        }

        binding.chipSortMode.setOnClickListener {
            showSortModeDialog()
        }

        binding.chipGroupCategories.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressFilterCallbacks) return@setOnCheckedStateChangeListener
            selectedCategory = when (checkedIds.firstOrNull()) {
                R.id.chipCatFav -> CATEGORY_FAV
                R.id.chipCatAlgeria -> "الجزائر"
                R.id.chipCatNews -> "أخبار"
                R.id.chipCatSports -> "رياضة"
                R.id.chipCatMovies -> "أفلام ومسلسلات"
                R.id.chipCatKids -> "أطفال"
                R.id.chipCatReligion -> "دينية"
                R.id.chipCatDocs -> "وثائقيات"
                R.id.chipCatMusic -> "موسيقى"
                R.id.chipCatCulture -> "منوعات"
                R.id.chipCatCustom -> CATEGORY_CUSTOM
                else -> CATEGORY_ALL
            }
            applyFilters(immediate = true)
        }
    }

    private fun showSortModeDialog() {
        val options = listOf(
            SheetOption(
                title = "الأعلى مشاهدة عالمياً",
                subtitle = "الترتيب العالمي المرجعي — مستقل عن سجل استخدامك",
                isSelected = selectedSortMode == SortMode.GLOBAL_POPULAR
            ),
            SheetOption(
                title = "سجلي الشخصي",
                subtitle = "حسب القنوات التي شاهدتها أكثر داخل التطبيق",
                isSelected = selectedSortMode == SortMode.PERSONAL_HISTORY
            ),
            SheetOption(
                title = "الترتيب الافتراضي للقائمة",
                subtitle = "كما وردت في القائمة الأصلية أو المستوردة",
                isSelected = selectedSortMode == SortMode.DEFAULT_ORDER
            )
        )
        val modes = listOf(
            SortMode.GLOBAL_POPULAR,
            SortMode.PERSONAL_HISTORY,
            SortMode.DEFAULT_ORDER
        )
        showOptionListSheet(
            title = "طريقة ترتيب القنوات",
            subtitle = "اختر كيف تُرتب قائمة كل القنوات",
            options = options
        ) { which ->
            selectedSortMode = modes[which]
            updateSortChipLabel()
            applyFilters(immediate = true)
        }
    }

    private fun updateSortChipLabel() {
        binding.chipSortMode.text = when (selectedSortMode) {
            SortMode.GLOBAL_POPULAR -> getString(R.string.sort_global)
            SortMode.PERSONAL_HISTORY -> getString(R.string.sort_personal)
            SortMode.DEFAULT_ORDER -> getString(R.string.sort_default)
        }
        channelAdapter.sortMode = selectedSortMode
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

    private fun reloadChannelData(onLoaded: ((List<Channel>) -> Unit)? = null) {
        lifecycleScope.launch {
            val (loaded, stats) = withContext(Dispatchers.IO) {
                repository.loadAllChannels() to repository.loadChannelStats()
            }
            allChannels = loaded
            channelStats = HashMap(stats)
            channelAdapter.setFavorites(repository.getFavorites())
            channelAdapter.setStats(channelStats)
            updateCountryButtonText()
            rebuildGlobalCachesAndViews(loaded)
            onLoaded?.invoke(loaded)
        }
    }

    private fun rebuildGlobalCachesAndViews(channels: List<Channel>) {
        lifecycleScope.launch {
            val (origins, scores) = withContext(Dispatchers.Default) {
                val oMap = HashMap<String, Boolean>(channels.size)
                val sMap = HashMap<String, Int>(channels.size)
                for (ch in channels) {
                    val isAr = ChannelPopularity.isArabic(ch)
                    oMap[ch.id] = isAr
                    sMap[ch.id] = ChannelPopularity.globalPopularityScore(ch, isAr)
                }
                oMap to sMap
            }
            originCache = origins
            globalScoreCache = scores
            channelAdapter.setGlobalMetadata(scores, origins)
            currentChannel?.let { updateNowPlayingGlobalBadge(it) }
            rebuildTopSections()
            rebuildCategoriesGrid()
            applyFilters(immediate = true)
        }
    }

    private fun updateNowPlayingGlobalBadge(channel: Channel) {
        val isAr = originCache[channel.id] ?: ChannelPopularity.isArabic(channel)
        val score = globalScoreCache[channel.id] ?: ChannelPopularity.globalPopularityScore(channel, isAr)
        val originText = if (isAr) "عربية" else "عالمية"
        binding.txtNowPlayingGlobalBadge.text = if (score >= 45) {
            "$originText • $score/100"
        } else {
            originText
        }
        binding.txtNowPlayingGlobalBadge.setTextColor(
            ContextCompat.getColor(
                this,
                if (score >= 85) R.color.accent_gold
                else if (isAr) R.color.accent_teal
                else R.color.accent_blue
            )
        )
        binding.txtNowPlayingGlobalBadge.visibility = View.VISIBLE
    }

    private fun rebuildTopSections() {
        val snapshot = allChannels
        val favs = repository.getFavorites()
        val scope = selectedTopScope
        val activeId = currentChannel?.id

        topSectionsJob?.cancel()
        topSectionsJob = lifecycleScope.launch {
            val sections = withContext(Dispatchers.Default) {
                val arabicChannels = ArrayList<Channel>(snapshot.size)
                val foreignChannels = ArrayList<Channel>(snapshot.size)
                var globallyRankedCount = 0

                for (ch in snapshot) {
                    val isAr = originCache[ch.id] ?: ChannelPopularity.isArabic(ch)
                    if (isAr) arabicChannels.add(ch) else foreignChannels.add(ch)
                    if (GlobalChannelRankings.match(ch, isAr) != null) {
                        globallyRankedCount++
                    }
                }

                val items = mutableListOf<TopSectionItem>()

                // Global Stats Hero Banner (strictly global counts — zero user history!)
                if (scope != TopScope.CATEGORIES) {
                    items.add(
                        TopSectionItem.StatsBanner(
                            arabicCount = arabicChannels.size,
                            foreignCount = foreignChannels.size,
                            globallyRankedCount = globallyRankedCount
                        )
                    )
                }

                // Top 3 Global Podium Card (changes dynamically with ALL / ARABIC / FOREIGN)
                if (scope != TopScope.CATEGORIES) {
                    val podiumSource = when (scope) {
                        TopScope.ARABIC -> arabicChannels
                        TopScope.FOREIGN -> foreignChannels
                        else -> snapshot
                    }
                    val topThree = ChannelPopularity.rankByGlobalPopularity(
                        channels = podiumSource,
                        deduplicateBrands = true,
                        limit = 3
                    )
                    if (topThree.isNotEmpty()) {
                        val subtitle = when (scope) {
                            TopScope.ARABIC -> getString(R.string.podium_subtitle_ar)
                            TopScope.FOREIGN -> getString(R.string.podium_subtitle_fr)
                            else -> getString(R.string.podium_subtitle_all)
                        }
                        items.add(
                            TopSectionItem.PodiumSection(
                                title = getString(R.string.podium_title),
                                subtitle = subtitle,
                                topThree = topThree
                            )
                        )
                    }
                }

                // Top Arabic Channels Worldwide Carousel
                if (scope == TopScope.ALL || scope == TopScope.ARABIC) {
                    val topArabic = ChannelPopularity.rankByGlobalPopularity(
                        channels = arabicChannels,
                        deduplicateBrands = true,
                        limit = MAX_TOP_CAROUSEL_ITEMS
                    )
                    if (topArabic.isNotEmpty()) {
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "top_arabic_global",
                                title = getString(R.string.top_arabic_title),
                                totalCount = arabicChannels.size,
                                accentColorRes = R.color.accent_teal,
                                channels = topArabic,
                                targetOrigin = ChannelOrigin.ARABIC,
                                targetCategory = null
                            )
                        )
                    }
                }

                // Top Foreign / International Channels Worldwide Carousel
                if (scope == TopScope.ALL || scope == TopScope.FOREIGN) {
                    if (foreignChannels.isEmpty()) {
                        items.add(TopSectionItem.EmptyForeignCta)
                    } else {
                        val topForeign = ChannelPopularity.rankByGlobalPopularity(
                            channels = foreignChannels,
                            deduplicateBrands = true,
                            limit = MAX_TOP_CAROUSEL_ITEMS
                        )
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "top_foreign_global",
                                title = getString(R.string.top_foreign_title),
                                totalCount = foreignChannels.size,
                                accentColorRes = R.color.accent_blue,
                                channels = topForeign,
                                targetOrigin = ChannelOrigin.FOREIGN,
                                targetCategory = null
                            )
                        )
                    }
                }

                // Most-Watched Worldwide Per Category Carousels
                val categorySource = when (scope) {
                    TopScope.ARABIC -> arabicChannels
                    TopScope.FOREIGN -> foreignChannels
                    TopScope.ALL, TopScope.CATEGORIES -> snapshot
                }
                val categoryOrigin = when (scope) {
                    TopScope.ARABIC -> ChannelOrigin.ARABIC
                    TopScope.FOREIGN -> ChannelOrigin.FOREIGN
                    TopScope.ALL, TopScope.CATEGORIES -> ChannelOrigin.ALL
                }

                val grouped = categorySource.groupBy { ChannelPopularity.effectiveGlobalCategory(it) }
                val sortedCategories = ChannelPopularity.sortCategories(grouped.keys)
                if (sortedCategories.isNotEmpty()) {
                    val groupSubtitle = when (scope) {
                        TopScope.ARABIC -> "أعلى القنوات العربية مشاهدة في العالم داخل كل تصنيف"
                        TopScope.FOREIGN -> "أعلى القنوات الأجنبية مشاهدة في العالم داخل كل تصنيف"
                        else -> getString(R.string.top_categories_subtitle)
                    }
                    items.add(
                        TopSectionItem.GroupDivider(
                            title = getString(R.string.top_categories_header),
                            subtitle = groupSubtitle
                        )
                    )
                    for ((idx, catName) in sortedCategories.withIndex()) {
                        val catList = grouped[catName].orEmpty()
                        if (catList.isEmpty()) continue
                        val topCat = ChannelPopularity.rankByGlobalPopularity(
                            channels = catList,
                            deduplicateBrands = true,
                            limit = MAX_TOP_CAROUSEL_ITEMS
                        )
                        val accentRes = CATEGORY_ACCENT_COLORS[idx % CATEGORY_ACCENT_COLORS.size]
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "cat_global_${categoryOrigin.name}_$catName",
                                title = catName,
                                totalCount = catList.size,
                                accentColorRes = accentRes,
                                channels = topCat,
                                targetOrigin = categoryOrigin,
                                targetCategory = catName
                            )
                        )
                    }
                }
                items
            }
            topSectionsAdapter.submitData(sections, activeId, favs)
        }
    }

    private fun rebuildCategoriesGrid() {
        val snapshot = allChannels
        categoriesJob?.cancel()
        categoriesJob = lifecycleScope.launch {
            val summaries = withContext(Dispatchers.Default) {
                val grouped = snapshot.groupBy { ChannelPopularity.effectiveGlobalCategory(it) }
                val sortedCategories = ChannelPopularity.sortCategories(grouped.keys)
                sortedCategories.mapIndexedNotNull { idx, catName ->
                    val list = grouped[catName].orEmpty()
                    if (list.isEmpty()) return@mapIndexedNotNull null
                    var arCount = 0
                    var frCount = 0
                    for (ch in list) {
                        if (originCache[ch.id] ?: ChannelPopularity.isArabic(ch)) arCount++ else frCount++
                    }
                    val leader = ChannelPopularity.rankByGlobalPopularity(
                        channels = list,
                        deduplicateBrands = true,
                        limit = 1
                    ).firstOrNull()
                    CategorySummary(
                        category = catName,
                        totalCount = list.size,
                        arabicCount = arCount,
                        foreignCount = frCount,
                        leaderName = leader?.channel?.name.orEmpty(),
                        leaderScore = leader?.globalScore ?: 0,
                        accentColorRes = CATEGORY_ACCENT_COLORS[idx % CATEGORY_ACCENT_COLORS.size]
                    )
                }
            }
            categoryGridAdapter.submitList(summaries)
        }
    }

    private fun applyFilters(immediate: Boolean = false) {
        val snapshot = allChannels
        val favs = repository.getFavorites()
        val statsSnapshot = HashMap(channelStats)
        val cat = selectedCategory
        val country = selectedCountry
        val origin = selectedOrigin
        val sortMode = selectedSortMode
        val query = searchQuery.lowercase(Locale.ROOT)

        filterJob?.cancel()
        filterJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.Default) {
                val filtered = snapshot.filter { ch ->
                    val isAr = originCache[ch.id] ?: ChannelPopularity.isArabic(ch)
                    val originMatch = when (origin) {
                        ChannelOrigin.ALL -> true
                        ChannelOrigin.ARABIC -> isAr
                        ChannelOrigin.FOREIGN -> !isAr
                    }
                    if (!originMatch) return@filter false

                    val catMatch = when (cat) {
                        CATEGORY_ALL -> true
                        CATEGORY_FAV -> favs.contains(ch.id)
                        CATEGORY_CUSTOM -> ch.isCustom
                        "الجزائر" -> ch.category == "الجزائر" || ch.countryCode.equals("DZ", ignoreCase = true)
                        else -> ch.category == cat || ChannelPopularity.effectiveGlobalCategory(ch) == cat
                    }
                    if (!catMatch) return@filter false

                    val countryMatch = country == COUNTRY_ALL ||
                        ch.countryCode.equals(country, ignoreCase = true)
                    if (!countryMatch) return@filter false

                    if (query.isEmpty()) return@filter true

                    ch.name.lowercase(Locale.ROOT).contains(query) ||
                        ch.category.lowercase(Locale.ROOT).contains(query) ||
                        ch.rawGroup.lowercase(Locale.ROOT).contains(query) ||
                        ch.shortCode.lowercase(Locale.ROOT).contains(query) ||
                        ch.countryCode.lowercase(Locale.ROOT) == query ||
                        (ch.countryCode.isNotEmpty() && CountryNames.displayName(ch.countryCode).contains(query))
                }
                when (sortMode) {
                    SortMode.GLOBAL_POPULAR -> ChannelPopularity.sortByGlobalPopularity(filtered)
                    SortMode.PERSONAL_HISTORY -> ChannelPopularity.sortByPersonalHistory(filtered, statsSnapshot, favs)
                    SortMode.DEFAULT_ORDER -> filtered
                }
            }
            filteredChannels = result
            channelAdapter.submitList(result) {
                if (immediate && query.isEmpty()) {
                    binding.rvChannels.scrollToPosition(0)
                }
            }
            binding.txtChannelsCount.text = getString(R.string.channels_count, result.size)
            binding.emptyStateContainer.visibility = if (result.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun updateCountryButtonText() {
        binding.btnCountryFilter.text = if (selectedCountry == COUNTRY_ALL) {
            getString(R.string.country_filter_all)
        } else {
            val flag = CountryNames.flagEmoji(selectedCountry)
            val name = CountryNames.displayName(selectedCountry)
            if (flag.isNotEmpty()) "$flag $name" else name
        }
    }

    private fun showCountryFilterDialog() {
        val counts = HashMap<String, Int>()
        for (ch in allChannels) {
            val code = ch.countryCode.uppercase(Locale.ROOT)
            if (code.isNotEmpty()) {
                counts[code] = (counts[code] ?: 0) + 1
            }
        }
        if (counts.isEmpty()) {
            Toast.makeText(this, "استورد قائمة قنوات العالم لتصفية الدول", Toast.LENGTH_SHORT).show()
            return
        }

        val sortedCodes = counts.keys.sortedWith { a, b ->
            val ia = CountryNames.priorityOrder.indexOf(a)
            val ib = CountryNames.priorityOrder.indexOf(b)
            when {
                ia >= 0 && ib >= 0 -> ia.compareTo(ib)
                ia >= 0 -> -1
                ib >= 0 -> 1
                else -> (counts[b] ?: 0).compareTo(counts[a] ?: 0)
            }
        }

        data class CountryItem(val code: String, val label: String, val searchKey: String)

        val allItems = buildList {
            add(CountryItem(COUNTRY_ALL, "🌍 كل الدول (${allChannels.size})", "all كل"))
            for (code in sortedCodes) {
                val flag = CountryNames.flagEmoji(code)
                val name = CountryNames.displayName(code)
                val cnt = counts[code] ?: 0
                val prefix = if (flag.isNotEmpty()) "$flag " else ""
                add(
                    CountryItem(
                        code = code,
                        label = "$prefix$name ($code) — $cnt قناة",
                        searchKey = "${name.lowercase(Locale.ROOT)} ${code.lowercase(Locale.ROOT)}"
                    )
                )
            }
        }

        val dialogBinding = DialogCountryFilterBinding.inflate(LayoutInflater.from(this))
        var displayed = allItems
        val textPrimary = ContextCompat.getColor(this, R.color.text_primary)
        val textAccent = ContextCompat.getColor(this, R.color.accent_teal_light)
        val listAdapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_list_item_1,
            displayed.map { it.label }.toMutableList()
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val tv = v.findViewById<TextView>(android.R.id.text1)
                val item = displayed.getOrNull(position)
                tv.setTextColor(if (item?.code == selectedCountry) textAccent else textPrimary)
                tv.textSize = 14f
                return v
            }
        }
        dialogBinding.lvCountries.adapter = listAdapter

        val dialog = BottomSheetDialog(this).apply {
            setContentView(dialogBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        dialogBinding.edtCountrySearch.addTextChangedListener { editable ->
            val q = editable?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
            displayed = if (q.isEmpty()) {
                allItems
            } else {
                allItems.filter { it.code == COUNTRY_ALL || it.searchKey.contains(q) }
            }
            listAdapter.clear()
            listAdapter.addAll(displayed.map { it.label })
            listAdapter.notifyDataSetChanged()
        }

        dialogBinding.lvCountries.setOnItemClickListener { _, _, position, _ ->
            val chosen = displayed.getOrNull(position) ?: return@setOnItemClickListener
            selectedCountry = chosen.code
            updateCountryButtonText()
            applyFilters(immediate = true)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun selectChannel(channel: Channel) {
        flushActiveWatchDuration()
        currentChannel = channel
        pendingWatchRecordChannelId = channel.id
        repository.saveLastChannelId(channel.id)
        val favs = repository.getFavorites()
        channelAdapter.activeChannelId = channel.id
        topSectionsAdapter.updateSelectionState(channel.id, favs)

        binding.txtCurrentChannelOverlay.text = channel.name
        binding.txtNowPlayingTitle.text = channel.name
        binding.txtAudioOnlyChannel.text = channel.name
        updateNowPlayingRibbon(channel, favs.contains(channel.id))
        updateNowPlayingGlobalBadge(channel)

        if (!isNetworkConnected()) {
            showStatus(getString(R.string.status_offline), showSpinner = false, showRetry = true)
        } else {
            showStatus(getString(R.string.status_connecting), showSpinner = true, showRetry = false)
        }

        playerManager.playChannel(channel)
        setControlsVisible(true)
        scheduleHideControls()
    }

    private fun updateNowPlayingRibbon(channel: Channel, isFav: Boolean) {
        binding.txtNowPlayingAvatar.text = channel.shortCode
        binding.txtNowPlayingAvatar.textSize = if (channel.shortCode.length >= 4) 8.5f else 9.5f
        val baseColor = runCatching { Color.parseColor(channel.badgeColorHex) }
            .getOrDefault(ContextCompat.getColor(this, R.color.accent_teal_dark))
        nowPlayingAvatarBg.colors = intArrayOf(baseColor, darkenColor(baseColor, 0.68f))

        val metaParts = buildList {
            add(channel.category)
            if (channel.countryCode.isNotEmpty()) {
                val flag = CountryNames.flagEmoji(channel.countryCode)
                val name = CountryNames.displayName(channel.countryCode)
                add(if (flag.isNotEmpty()) "$flag $name" else name)
            }
            if (channel.qualityHint.isNotBlank()) add(channel.qualityHint)
        }
        binding.txtNowPlayingMeta.text = metaParts.joinToString(" • ")
        updateNowPlayingFavIcon(isFav)
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun recordWatchIfPending(channelId: String) {
        if (pendingWatchRecordChannelId != channelId) return
        pendingWatchRecordChannelId = null
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                repository.recordChannelWatch(channelId)
            }
            channelStats[channelId] = updated
            // Only update list adapter if user is viewing their personal history sort mode
            if (selectedSortMode == SortMode.PERSONAL_HISTORY) {
                channelAdapter.updateStat(channelId, HashMap(channelStats))
            }
        }
    }

    private fun startWatchTimerIfNeeded(channelId: String) {
        if (activeWatchChannelId == channelId && activeWatchStartElapsedMs > 0L) return
        flushActiveWatchDuration()
        activeWatchChannelId = channelId
        activeWatchStartElapsedMs = SystemClock.elapsedRealtime()
    }

    private fun flushActiveWatchDuration() {
        val chId = activeWatchChannelId ?: return
        val startMs = activeWatchStartElapsedMs
        activeWatchChannelId = null
        activeWatchStartElapsedMs = 0L
        if (startMs <= 0L) return
        val elapsedMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
        if (elapsedMs < 1_000L) return
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                repository.addChannelWatchDuration(chId, elapsedMs)
            } ?: return@launch
            channelStats[chId] = updated
            if (selectedSortMode == SortMode.PERSONAL_HISTORY) {
                channelAdapter.updateStat(chId, HashMap(channelStats))
            }
        }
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
        binding.btnNextOnError.visibility = if (showRetry) View.VISIBLE else View.GONE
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
            val heightPx = (214 * resources.displayMetrics.density).toInt()
            binding.playerContainer.layoutParams = binding.playerContainer.layoutParams.apply {
                height = heightPx
            }
            binding.btnFullscreen.setImageResource(R.drawable.ic_fullscreen)
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private data class SheetOption(
        val title: String,
        val subtitle: String? = null,
        val isSelected: Boolean = false
    )

    private fun showOptionListSheet(
        title: String,
        subtitle: String? = null,
        options: List<SheetOption>,
        onSelect: (Int) -> Unit
    ) {
        val sheetBinding = SheetOptionListBinding.inflate(LayoutInflater.from(this))
        sheetBinding.txtSheetTitle.text = title
        if (!subtitle.isNullOrBlank()) {
            sheetBinding.txtSheetSubtitle.text = subtitle
            sheetBinding.txtSheetSubtitle.visibility = View.VISIBLE
        } else {
            sheetBinding.txtSheetSubtitle.visibility = View.GONE
        }

        val dialog = BottomSheetDialog(this).apply {
            setContentView(sheetBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        val activeBg = ContextCompat.getColor(this, R.color.bg_card_active)
        val defaultBg = ContextCompat.getColor(this, R.color.bg_surface)
        val activeStroke = ContextCompat.getColor(this, R.color.stroke_active)
        val defaultStroke = ContextCompat.getColor(this, R.color.stroke_subtle)

        val inflater = LayoutInflater.from(this)
        options.forEachIndexed { index, opt ->
            val row = ItemSheetOptionBinding.inflate(inflater, sheetBinding.optionsContainer, false)
            row.txtOptionTitle.text = opt.title
            if (!opt.subtitle.isNullOrBlank()) {
                row.txtOptionSubtitle.text = opt.subtitle
                row.txtOptionSubtitle.visibility = View.VISIBLE
            }
            if (opt.isSelected) {
                row.cardOption.setCardBackgroundColor(activeBg)
                row.cardOption.strokeColor = activeStroke
                row.imgOptionCheck.visibility = View.VISIBLE
            } else {
                row.cardOption.setCardBackgroundColor(defaultBg)
                row.cardOption.strokeColor = defaultStroke
                row.imgOptionCheck.visibility = View.GONE
            }
            row.cardOption.setOnClickListener {
                dialog.dismiss()
                onSelect(index)
            }
            sheetBinding.optionsContainer.addView(row.root)
        }

        dialog.show()
    }

    private fun showQualityDialog() {
        val qualities = playerManager.getAvailableVideoQualities()
        val options = mutableListOf(
            SheetOption(
                title = "تلقائي متكيّف (ABR)",
                subtitle = "يتكيّف تلقائياً مع سرعة الإنترنت الحالية",
                isSelected = currentMode == StreamMode.AUTO
            ),
            SheetOption(
                title = "توفير قوي (≤360p)",
                subtitle = "مثالي للشبكات الضعيفة واستهلاك أقل للبيانات",
                isSelected = currentMode == StreamMode.ULTRA_LOW
            ),
            SheetOption(
                title = "صوت فقط",
                subtitle = "إيقاف الفيديو لتوفير أقصى قدر من البيانات",
                isSelected = currentMode == StreamMode.AUDIO_ONLY
            )
        )
        options.addAll(
            qualities.map {
                SheetOption(
                    title = "ثابت: ${it.label}",
                    subtitle = "تثبيت هذه الجودة يدوياً"
                )
            }
        )

        showOptionListSheet(
            title = getString(R.string.quality_dialog_title),
            subtitle = "اختر وضع الجودة المناسب لاتصالك",
            options = options
        ) { which ->
            when (which) {
                0 -> binding.chipModeAuto.isChecked = true
                1 -> binding.chipModeUltraLow.isChecked = true
                2 -> binding.chipModeAudioOnly.isChecked = true
                else -> {
                    val selected = qualities[which - 3]
                    currentMode = StreamMode.AUTO
                    lastNonAudioMode = StreamMode.AUTO
                    repository.saveStreamMode(StreamMode.AUTO)
                    binding.chipModeAuto.isChecked = true
                    updateAudioOnlyVisuals()
                    playerManager.selectManualQuality(selected)
                    Toast.makeText(this, "تم تثبيت الجودة: ${selected.label}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showBufferDialog() {
        val profiles = BufferProfile.entries
        val options = profiles.map {
            SheetOption(
                title = it.labelAr,
                subtitle = it.descriptionAr,
                isSelected = it == currentBufferProfile
            )
        }

        showOptionListSheet(
            title = getString(R.string.buffer_settings_title),
            subtitle = "زيادة التخزين المؤقت تقلّل التقطيع في الإنترنت الضعيف",
            options = options
        ) { which ->
            val chosen = profiles[which]
            if (chosen != currentBufferProfile) {
                currentBufferProfile = chosen
                repository.saveBufferProfile(chosen)
                playerManager.buildPlayer(currentMode, currentBufferProfile)
                binding.playerView.player = playerManager.player
                Toast.makeText(this, "تم التبديل إلى: ${chosen.labelAr}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showManageChannelsMenu() {
        val sheetBinding = SheetManageChannelsBinding.inflate(LayoutInflater.from(this))
        val dialog = BottomSheetDialog(this).apply {
            setContentView(sheetBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        sheetBinding.rowGlobalGuide.setOnClickListener {
            dialog.dismiss()
            showGlobalGuideDialog()
        }
        sheetBinding.rowTv96.setOnClickListener {
            dialog.dismiss()
            openTv96Matches()
        }
        sheetBinding.rowImportUrl.setOnClickListener {
            dialog.dismiss()
            showImportM3uDialog()
        }
        sheetBinding.rowImportFile.setOnClickListener {
            dialog.dismiss()
            openM3uFileLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/*", "*/*"))
        }
        sheetBinding.rowAddChannel.setOnClickListener {
            dialog.dismiss()
            showAddChannelDialog()
        }
        sheetBinding.rowManageSources.setOnClickListener {
            dialog.dismiss()
            showImportedSourcesDialog()
        }
        sheetBinding.rowResetStats.setOnClickListener {
            dialog.dismiss()
            confirmResetWatchStats()
        }
        sheetBinding.rowClearCustom.setOnClickListener {
            dialog.dismiss()
            lifecycleScope.launch {
                withContext(Dispatchers.IO) { repository.clearCustomChannels() }
                selectedCountry = COUNTRY_ALL
                reloadChannelData()
                Toast.makeText(this@MainActivity, "تمت استعادة القائمة الافتراضية", Toast.LENGTH_SHORT).show()
            }
        }
        sheetBinding.rowAbout.setOnClickListener {
            dialog.dismiss()
            MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle("${getString(R.string.app_name)} v1.5.2")
                .setMessage("${getString(R.string.legal_note)}\n\nيضم التطبيق تصنيفاً عالمياً للقنوات العربية والأجنبية الأكثر مشاهدة في العالم ولكل تصنيف (مستقل عن سجل المستخدم)، مع استكشاف التصنيفات، وأعلام الدول، وواجهة عصرية مع قوائم سفلية مريحة، ودعم قوائم iptv-org (+10,000 قناة)، وتوفير البيانات وإعادة الاتصال التلقائي.")
                .setPositiveButton(R.string.btn_close, null)
                .show()
        }

        dialog.show()
    }

    private fun confirmResetWatchStats() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.reset_stats_confirm_title)
            .setMessage(R.string.reset_stats_confirm_msg)
            .setPositiveButton(R.string.btn_reset) { _, _ ->
                activeWatchChannelId = null
                activeWatchStartElapsedMs = 0L
                pendingWatchRecordChannelId = null
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { repository.clearChannelStats() }
                    channelStats.clear()
                    channelAdapter.setStats(emptyMap())
                    if (selectedSortMode == SortMode.PERSONAL_HISTORY) {
                        applyFilters(immediate = true)
                    }
                    Toast.makeText(this@MainActivity, R.string.stats_reset_done, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showImportedSourcesDialog() {
        lifecycleScope.launch {
            val sources = withContext(Dispatchers.IO) { repository.getImportedSources() }
            if (sources.isEmpty()) {
                Toast.makeText(this@MainActivity, "لا توجد قوائم M3U مستوردة حالياً", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val options = sources.map { src ->
                val shortName = when (src.sourceUrl) {
                    DefaultChannels.PRESET_WORLD_URL -> "كل قنوات العالم (iptv-org)"
                    DefaultChannels.PRESET_DZ_URL -> "قنوات الجزائر (iptv-org)"
                    DefaultChannels.PRESET_AR_URL -> "القنوات العربية (iptv-org)"
                    DefaultChannels.PRESET_NEWS_URL -> "الأخبار العربية (Free-TV)"
                    else -> src.sourceUrl.removePrefix("https://").removePrefix("http://").take(42)
                }
                SheetOption(
                    title = shortName,
                    subtitle = "${src.count} قناة"
                )
            }

            showOptionListSheet(
                title = "القوائم المستوردة",
                subtitle = "اضغط على أي قائمة لتحديثها أو حذفها",
                options = options
            ) { which ->
                showSourceActionsDialog(sources[which])
            }
        }
    }

    private fun showSourceActionsDialog(source: PlaylistSource) {
        val isHttp = source.sourceUrl.startsWith("http://") || source.sourceUrl.startsWith("https://")
        val options = buildList {
            if (isHttp) {
                add(SheetOption(title = "تحديث القائمة من الإنترنت", subtitle = "إعادة التحميل واستبدال الروابط القديمة"))
            }
            add(SheetOption(title = "حذف هذه القائمة فقط", subtitle = "سيتم حذف ${source.count} قناة من هذا المصدر"))
        }
        showOptionListSheet(
            title = "إدارة القائمة (${source.count} قناة)",
            options = options
        ) { which ->
            if (isHttp && which == 0) {
                importM3uFromUrl(source.sourceUrl)
            } else {
                lifecycleScope.launch {
                    val removed = withContext(Dispatchers.IO) {
                        repository.removeChannelsBySource(source.sourceUrl)
                    }
                    selectedCountry = COUNTRY_ALL
                    reloadChannelData()
                    Toast.makeText(this@MainActivity, "تم حذف $removed قناة", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showAddChannelDialog() {
        val dialogBinding = DialogAddChannelBinding.inflate(LayoutInflater.from(this))
        val dialog = BottomSheetDialog(this).apply {
            setContentView(dialogBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        dialogBinding.btnCancelAdd.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnSaveChannel.setOnClickListener {
            val name = dialogBinding.edtChannelName.text?.toString()?.trim().orEmpty()
            val url = dialogBinding.edtChannelUrl.text?.toString()?.trim().orEmpty()
            val category = dialogBinding.edtChannelCategory.text?.toString()?.trim().orEmpty().ifEmpty { "مخصصة" }
            if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                Toast.makeText(this, "الرجاء إدخال رابط بث صحيح يبدأ بـ http أو https", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val finalName = name.ifEmpty { "قناة مخصصة" }
            val channel = Channel(
                id = "custom_${System.currentTimeMillis()}",
                name = finalName,
                url = url,
                category = category,
                shortCode = M3uParser.makeShortCode(finalName),
                badgeColorHex = "#0D9488",
                qualityHint = if (url.contains(".mpd", true)) "DASH" else "مخصصة",
                isCustom = true
            )
            dialog.dismiss()
            lifecycleScope.launch {
                withContext(Dispatchers.IO) { repository.addCustomChannels(listOf(channel)) }
                reloadChannelData()
                selectChannel(channel)
            }
        }

        dialog.show()
    }

    private fun showImportM3uDialog() {
        val dialogBinding = DialogImportM3uBinding.inflate(LayoutInflater.from(this))
        val dialog = BottomSheetDialog(this).apply {
            setContentView(dialogBinding.root)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }

        dialogBinding.btnPresetWorld.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_WORLD_URL)
        }
        dialogBinding.btnPresetDz.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_DZ_URL)
        }
        dialogBinding.btnPresetNews.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_NEWS_URL)
        }
        dialogBinding.btnPresetAr.setOnClickListener {
            dialogBinding.edtM3uUrl.setText(DefaultChannels.PRESET_AR_URL)
        }
        dialogBinding.btnCancelImport.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnStartImport.setOnClickListener {
            val url = dialogBinding.edtM3uUrl.text?.toString()?.trim().orEmpty()
            if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                dialog.dismiss()
                importM3uFromUrl(url)
            } else {
                Toast.makeText(this, "الرجاء إدخال رابط M3U صحيح يبدأ بـ http أو https", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.show()
    }

    private fun createProgressDialog(title: String, onCancel: () -> Unit): Pair<AlertDialog, DialogImportProgressBinding> {
        val progressBinding = DialogImportProgressBinding.inflate(LayoutInflater.from(this))
        progressBinding.txtProgressTitle.text = title
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(progressBinding.root)
            .setCancelable(false)
            .setNegativeButton(R.string.btn_cancel) { _, _ -> onCancel() }
            .create()
        dialog.show()
        return dialog to progressBinding
    }

    private fun openConnectionFollowingRedirects(urlString: String): HttpURLConnection {
        var currentUrl = urlString
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 45_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "BathLite/1.5.2 (Android)")
                setRequestProperty("Accept", "*/*")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IOException("تحويل HTTP بدون وجهة ($code)")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IOException("خطأ من الخادم: HTTP $code")
            }
            return conn
        }
        throw IOException("عدد كبير جداً من التحويلات")
    }

    private fun importM3uFromUrl(urlString: String) {
        importJob?.cancel()
        val (dialog, progressBinding) = createProgressDialog("جاري تحميل قائمة القنوات…") {
            importJob?.cancel()
        }

        importJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = openConnectionFollowingRedirects(urlString)
                    val parsed = try {
                        conn.inputStream.use { raw ->
                            BufferedReader(InputStreamReader(raw, Charsets.UTF_8), 32 * 1024).use { reader ->
                                M3uParser.parseReader(
                                    reader = reader,
                                    fallbackCategory = "مخصصة",
                                    sourceUrl = urlString
                                ) { count ->
                                    ensureActive()
                                    if (isActive) {
                                        runOnUiThread {
                                            progressBinding.txtProgressDetail.text =
                                                "تم تحليل $count قناة…"
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        conn.disconnect()
                    }
                    ensureActive()
                    if (parsed.isEmpty()) return@runCatching 0
                    runOnUiThread {
                        progressBinding.txtProgressTitle.text = "جاري حفظ القنوات…"
                        progressBinding.txtProgressDetail.text = "حفظ ${parsed.size} قناة في قاعدة البيانات المحلية…"
                    }
                    repository.replaceChannelsForSource(urlString, parsed)
                }
            }

            if (dialog.isShowing) dialog.dismiss()

            result.onSuccess { added ->
                if (added == 0) {
                    Toast.makeText(
                        this@MainActivity,
                        "لم يتم العثور على روابط بث جديدة صالحة في القائمة",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    reloadChannelData()
                    Toast.makeText(
                        this@MainActivity,
                        "تمت إضافة $added قناة وتم تحديث التصنيف العالمي تلقائياً",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) return@onFailure
                val msg = err.message?.takeIf { it.contains("HTTP") }
                    ?: "تعذّر تحميل القائمة — تحقق من الاتصال أو الرابط"
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun importM3uFromUri(uri: android.net.Uri) {
        importJob?.cancel()
        val (dialog, progressBinding) = createProgressDialog("جاري قراءة ملف M3U…") {
            importJob?.cancel()
        }
        val sourceKey = "file:${uri.lastPathSegment ?: System.currentTimeMillis()}"

        importJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val parsed = contentResolver.openInputStream(uri)?.use { raw ->
                        BufferedReader(InputStreamReader(raw, Charsets.UTF_8), 32 * 1024).use { reader ->
                            M3uParser.parseReader(
                                reader = reader,
                                fallbackCategory = "مخصصة",
                                sourceUrl = sourceKey
                            ) { count ->
                                ensureActive()
                                runOnUiThread {
                                    progressBinding.txtProgressDetail.text = "تم تحليل $count قناة…"
                                }
                            }
                        }
                    }.orEmpty()
                    ensureActive()
                    if (parsed.isEmpty()) return@runCatching 0
                    runOnUiThread {
                        progressBinding.txtProgressTitle.text = "جاري حفظ القنوات…"
                        progressBinding.txtProgressDetail.text = "حفظ ${parsed.size} قناة…"
                    }
                    repository.addCustomChannels(parsed)
                }
            }

            if (dialog.isShowing) dialog.dismiss()

            result.onSuccess { added ->
                if (added == 0) {
                    Toast.makeText(this@MainActivity, "الملف لا يحتوي على روابط بث جديدة صالحة", Toast.LENGTH_LONG).show()
                } else {
                    reloadChannelData()
                    Toast.makeText(this@MainActivity, "تمت إضافة $added قناة من الملف", Toast.LENGTH_LONG).show()
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) return@onFailure
                Toast.makeText(this@MainActivity, "تعذّر قراءة الملف المحدد", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun confirmDeleteCustomChannel(channel: Channel) {
        MaterialAlertDialogBuilder(this)
            .setTitle("حذف القناة")
            .setMessage("هل تريد حذف «${channel.name}»؟")
            .setPositiveButton("حذف") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { repository.removeCustomChannel(channel.id) }
                    reloadChannelData()
                }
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
                flushActiveWatchDuration()
                showStatus(getString(R.string.status_buffering), showSpinner = true, showRetry = false)
                binding.txtLiveBadge.text = "تحميل…"
            } else if (isReady) {
                hideStatus()
                binding.btnPlayPause.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                binding.txtLiveBadge.text = if (isPlaying) getString(R.string.status_live) else getString(R.string.status_paused)
                currentChannel?.let { ch ->
                    if (isPlaying) {
                        recordWatchIfPending(ch.id)
                        startWatchTimerIfNeeded(ch.id)
                    } else {
                        flushActiveWatchDuration()
                    }
                }
            }
        }
    }

    override fun onReconnecting(attempt: Int, maxAttempts: Int) {
        runOnUiThread {
            flushActiveWatchDuration()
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
            flushActiveWatchDuration()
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
        flushActiveWatchDuration()
        super.onStop()
        playerManager.pausePlayback()
    }

    override fun onDestroy() {
        flushActiveWatchDuration()
        importJob?.cancel()
        filterJob?.cancel()
        topSectionsJob?.cancel()
        categoriesJob?.cancel()
        searchJob?.cancel()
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
        private const val COUNTRY_ALL = "ALL"
        private const val MAX_TOP_CAROUSEL_ITEMS = 15

        private val CATEGORY_ACCENT_COLORS = intArrayOf(
            R.color.accent_teal,
            R.color.accent_gold,
            R.color.accent_blue,
            R.color.accent_emerald,
            R.color.accent_orange,
            R.color.accent_coral
        )
    }
}
