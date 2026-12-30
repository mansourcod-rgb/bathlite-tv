package com.bathlite.tv

import android.content.pm.ActivityInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.bathlite.tv.data.ChannelOrigin
import com.bathlite.tv.data.ChannelPopularity
import com.bathlite.tv.data.ChannelRepository
import com.bathlite.tv.data.CountryNames
import com.bathlite.tv.data.DefaultChannels
import com.bathlite.tv.data.M3uParser
import com.bathlite.tv.data.PlaylistSource
import com.bathlite.tv.databinding.ActivityMainBinding
import com.bathlite.tv.databinding.DialogAddChannelBinding
import com.bathlite.tv.databinding.DialogCountryFilterBinding
import com.bathlite.tv.databinding.DialogImportM3uBinding
import com.bathlite.tv.databinding.DialogImportProgressBinding
import com.bathlite.tv.model.Channel
import com.bathlite.tv.model.ChannelStats
import com.bathlite.tv.player.BufferProfile
import com.bathlite.tv.player.PlayerManager
import com.bathlite.tv.player.StreamMode
import com.bathlite.tv.ui.ChannelAdapter
import com.bathlite.tv.ui.TopSectionItem
import com.bathlite.tv.ui.TopSectionsAdapter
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

    private enum class TopScope { ALL, ARABIC, FOREIGN, CATEGORIES }

    private var allChannels: List<Channel> = DefaultChannels.list
    private var filteredChannels: List<Channel> = DefaultChannels.list
    private var currentChannel: Channel? = null
    private var selectedCategory: String = CATEGORY_ALL
    private var selectedCountry: String = COUNTRY_ALL
    private var selectedOrigin: ChannelOrigin = ChannelOrigin.ALL
    private var sortByPopularity: Boolean = false
    private var selectedTopScope: TopScope = TopScope.ALL
    private var showingTopTab: Boolean = true
    private var suppressFilterCallbacks: Boolean = false
    private var searchQuery: String = ""
    private var currentMode: StreamMode = StreamMode.ULTRA_LOW
    private var currentBufferProfile: BufferProfile = BufferProfile.STABLE
    private var isFullscreen: Boolean = false
    private var controlsVisible: Boolean = true

    private var channelStats: MutableMap<String, ChannelStats> = HashMap()
    private var pendingWatchRecordChannelId: String? = null
    private var activeWatchChannelId: String? = null
    private var activeWatchStartElapsedMs: Long = 0L

    private var filterJob: Job? = null
    private var topSectionsJob: Job? = null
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
        currentBufferProfile = repository.getBufferProfile()
        playerManager = PlayerManager(this, this)

        setupRecyclerView()
        setupViewSwitcher()
        setupHeaderAndDialogs()
        setupPlayerControls()
        setupModeChips()
        setupCategoryChipsAndSearch()
        setupBackNavigation()
        registerNetworkMonitor()

        // Show defaults immediately so startup is instant, then load saved SQLite channels + stats asynchronously
        channelAdapter.setFavorites(repository.getFavorites())
        setActiveTab(showTop = true)
        applyFilters(immediate = true)
        rebuildTopSections()

        playerManager.buildPlayer(currentMode, currentBufferProfile)
        binding.playerView.player = playerManager.player

        val lastId = repository.getLastChannelId()
        reloadChannelData { loaded ->
            if (currentChannel == null) {
                val initialChannel = loaded.firstOrNull { it.id == lastId } ?: loaded.firstOrNull()
                initialChannel?.let { selectChannel(it) }
            }
        }
    }

    private fun setupRecyclerView() {
        val onFavoriteToggle: (Channel) -> Unit = { channel ->
            val added = repository.toggleFavorite(channel.id)
            val favs = repository.getFavorites()
            channelAdapter.updateFavorite(channel.id, favs)
            topSectionsAdapter.updateSelectionState(currentChannel?.id, favs, channelStats)
            if (selectedCategory == CATEGORY_FAV) applyFilters(immediate = true)
            val msg = if (added) "أُضيفت إلى المفضلة" else "أُزيلت من المفضلة"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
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
            onImportWorldClick = { importM3uFromUrl(DefaultChannels.PRESET_WORLD_URL) }
        )
        binding.rvTopChannels.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = topSectionsAdapter
            setHasFixedSize(false)
            itemAnimator = null
        }
    }

    private fun setupViewSwitcher() {
        binding.tabTopWatched.setOnClickListener { setActiveTab(showTop = true) }
        binding.tabAllChannels.setOnClickListener { setActiveTab(showTop = false) }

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

    private fun setActiveTab(showTop: Boolean) {
        showingTopTab = showTop
        binding.topChannelsSection.visibility = if (showTop) View.VISIBLE else View.GONE
        binding.allChannelsSection.visibility = if (showTop) View.GONE else View.VISIBLE

        val activeText = ContextCompat.getColor(this, R.color.bg_obsidian)
        val inactiveText = ContextCompat.getColor(this, R.color.text_secondary)

        if (showTop) {
            binding.tabTopWatched.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.tabAllChannels.background = null
            binding.iconTabTop.setColorFilter(activeText)
            binding.txtTabTop.setTextColor(activeText)
            binding.iconTabAll.setColorFilter(inactiveText)
            binding.txtTabAll.setTextColor(inactiveText)
            rebuildTopSections()
        } else {
            binding.tabTopWatched.background = null
            binding.tabAllChannels.setBackgroundResource(R.drawable.bg_segmented_active)
            binding.iconTabTop.setColorFilter(inactiveText)
            binding.txtTabTop.setTextColor(inactiveText)
            binding.iconTabAll.setColorFilter(activeText)
            binding.txtTabAll.setTextColor(activeText)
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

            sortByPopularity = true
            binding.chipSortPopular.isChecked = true
            binding.edtSearch.setText("")
            searchQuery = ""
        } finally {
            suppressFilterCallbacks = false
        }
        setActiveTab(showTop = false)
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

        binding.chipGroupOrigin.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressFilterCallbacks) return@setOnCheckedStateChangeListener
            selectedOrigin = when (checkedIds.firstOrNull()) {
                R.id.chipOriginArabic -> ChannelOrigin.ARABIC
                R.id.chipOriginForeign -> ChannelOrigin.FOREIGN
                else -> ChannelOrigin.ALL
            }
            applyFilters(immediate = true)
        }

        binding.chipSortPopular.setOnCheckedChangeListener { _, isChecked ->
            if (suppressFilterCallbacks) return@setOnCheckedChangeListener
            sortByPopularity = isChecked
            applyFilters(immediate = true)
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
            applyFilters(immediate = true)
            rebuildTopSections()
            onLoaded?.invoke(loaded)
        }
    }

    private fun rebuildTopSections() {
        val snapshot = allChannels
        val statsSnapshot = HashMap(channelStats)
        val favs = repository.getFavorites()
        val scope = selectedTopScope
        val activeId = currentChannel?.id

        topSectionsJob?.cancel()
        topSectionsJob = lifecycleScope.launch {
            val sections = withContext(Dispatchers.Default) {
                val arabicChannels = ArrayList<Channel>(snapshot.size)
                val foreignChannels = ArrayList<Channel>(snapshot.size)
                for (ch in snapshot) {
                    if (ChannelPopularity.isArabic(ch)) {
                        arabicChannels.add(ch)
                    } else {
                        foreignChannels.add(ch)
                    }
                }
                val totalViews = statsSnapshot.values.sumOf { it.watchCount }

                val items = mutableListOf<TopSectionItem>()

                if (scope != TopScope.CATEGORIES) {
                    items.add(
                        TopSectionItem.StatsBanner(
                            arabicCount = arabicChannels.size,
                            foreignCount = foreignChannels.size,
                            totalWatches = totalViews
                        )
                    )
                }

                if (scope == TopScope.ALL || scope == TopScope.ARABIC) {
                    val topArabic = ChannelPopularity
                        .sortByPopularity(arabicChannels, statsSnapshot, favs)
                        .take(MAX_TOP_CAROUSEL_ITEMS)
                    if (topArabic.isNotEmpty()) {
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "top_arabic",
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

                if (scope == TopScope.ALL || scope == TopScope.FOREIGN) {
                    if (foreignChannels.isEmpty()) {
                        items.add(TopSectionItem.EmptyForeignCta)
                    } else {
                        val topForeign = ChannelPopularity
                            .sortByPopularity(foreignChannels, statsSnapshot, favs)
                            .take(MAX_TOP_CAROUSEL_ITEMS)
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "top_foreign",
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

                val grouped = categorySource.groupBy { it.category.ifBlank { "منوعات" } }
                val sortedCategories = ChannelPopularity.sortCategories(grouped.keys)
                if (sortedCategories.isNotEmpty()) {
                    val groupSubtitle = when (scope) {
                        TopScope.ARABIC -> "أعلى القنوات العربية مشاهدة في كل تصنيف"
                        TopScope.FOREIGN -> "أعلى القنوات الأجنبية مشاهدة في كل تصنيف"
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
                        val topCat = ChannelPopularity
                            .sortByPopularity(catList, statsSnapshot, favs)
                            .take(MAX_TOP_CAROUSEL_ITEMS)
                        val accentRes = CATEGORY_ACCENT_COLORS[idx % CATEGORY_ACCENT_COLORS.size]
                        items.add(
                            TopSectionItem.CarouselSection(
                                id = "cat_${categoryOrigin.name}_$catName",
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
            topSectionsAdapter.submitData(sections, activeId, favs, statsSnapshot)
        }
    }

    private fun applyFilters(immediate: Boolean = false) {
        val snapshot = allChannels
        val favs = repository.getFavorites()
        val statsSnapshot = HashMap(channelStats)
        val cat = selectedCategory
        val country = selectedCountry
        val origin = selectedOrigin
        val byPopularity = sortByPopularity
        val query = searchQuery.lowercase(Locale.ROOT)

        filterJob?.cancel()
        filterJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.Default) {
                val filtered = snapshot.filter { ch ->
                    if (!ChannelPopularity.matchesOrigin(ch, origin)) return@filter false

                    val catMatch = when (cat) {
                        CATEGORY_ALL -> true
                        CATEGORY_FAV -> favs.contains(ch.id)
                        CATEGORY_CUSTOM -> ch.isCustom
                        "الجزائر" -> ch.category == "الجزائر" || ch.countryCode.equals("DZ", ignoreCase = true)
                        else -> ch.category == cat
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
                if (byPopularity) {
                    ChannelPopularity.sortByPopularity(filtered, statsSnapshot, favs)
                } else {
                    filtered
                }
            }
            filteredChannels = result
            channelAdapter.submitList(result) {
                if (immediate && query.isEmpty()) {
                    binding.rvChannels.scrollToPosition(0)
                }
            }
            binding.txtChannelsCount.text = getString(R.string.channels_count, result.size)
            binding.txtEmptyState.visibility = if (result.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun updateCountryButtonText() {
        binding.btnCountryFilter.text = if (selectedCountry == COUNTRY_ALL) {
            getString(R.string.country_filter_all)
        } else {
            CountryNames.displayName(selectedCountry)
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
                val name = CountryNames.displayName(code)
                val cnt = counts[code] ?: 0
                add(
                    CountryItem(
                        code = code,
                        label = "$name ($code) — $cnt قناة",
                        searchKey = "${name.lowercase(Locale.ROOT)} ${code.lowercase(Locale.ROOT)}"
                    )
                )
            }
        }

        val dialogBinding = DialogCountryFilterBinding.inflate(LayoutInflater.from(this))
        var displayed = allItems
        val listAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            displayed.map { it.label }.toMutableList()
        )
        dialogBinding.lvCountries.adapter = listAdapter

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.country_dialog_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.btn_close, null)
            .create()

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
        channelAdapter.activeChannelId = channel.id
        topSectionsAdapter.updateSelectionState(channel.id, repository.getFavorites(), channelStats)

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

    private fun recordWatchIfPending(channelId: String) {
        if (pendingWatchRecordChannelId != channelId) return
        pendingWatchRecordChannelId = null
        lifecycleScope.launch {
            val updated = withContext(Dispatchers.IO) {
                repository.recordChannelWatch(channelId)
            }
            channelStats[channelId] = updated
            channelAdapter.updateStat(channelId, HashMap(channelStats))
            if (showingTopTab) {
                rebuildTopSections()
            } else {
                topSectionsAdapter.updateSelectionState(currentChannel?.id, repository.getFavorites(), channelStats)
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
            channelAdapter.updateStat(chId, HashMap(channelStats))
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
                    0 -> binding.chipModeAuto.isChecked = true
                    1 -> binding.chipModeUltraLow.isChecked = true
                    2 -> binding.chipModeAudioOnly.isChecked = true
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
            "استيراد قائمة M3U من رابط (قنوات العالم)",
            "استيراد ملف M3U / TXT من الهاتف",
            "إدارة القوائم المستوردة (تحديث / حذف)",
            getString(R.string.menu_reset_stats),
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
                    3 -> showImportedSourcesDialog()
                    4 -> confirmResetWatchStats()
                    5 -> {
                        lifecycleScope.launch {
                            withContext(Dispatchers.IO) { repository.clearCustomChannels() }
                            selectedCountry = COUNTRY_ALL
                            reloadChannelData()
                            Toast.makeText(this@MainActivity, "تمت استعادة القائمة الافتراضية", Toast.LENGTH_SHORT).show()
                        }
                    }
                    6 -> {
                        MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.app_name)
                            .setMessage("${getString(R.string.legal_note)}\n\nيدعم التطبيق القوائم الضخمة مثل iptv-org مع تصفية حسب الدولة والتصنيف ووضع توفير البيانات وإعادة الاتصال التلقائي وعرض أكثر القنوات العربية والأجنبية مشاهدة.")
                            .setPositiveButton(R.string.btn_close, null)
                            .show()
                    }
                }
            }
            .show()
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
                    applyFilters(immediate = true)
                    rebuildTopSections()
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
            val labels = sources.map { src ->
                val shortName = when (src.sourceUrl) {
                    DefaultChannels.PRESET_WORLD_URL -> "كل قنوات العالم (iptv-org)"
                    DefaultChannels.PRESET_DZ_URL -> "قنوات الجزائر (iptv-org)"
                    DefaultChannels.PRESET_AR_URL -> "القنوات العربية (iptv-org)"
                    DefaultChannels.PRESET_NEWS_URL -> "الأخبار العربية (Free-TV)"
                    else -> src.sourceUrl.removePrefix("https://").removePrefix("http://").take(42)
                }
                "$shortName\n${src.count} قناة"
            }.toTypedArray()

            MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle("القوائم المستوردة")
                .setItems(labels) { _, which ->
                    showSourceActionsDialog(sources[which])
                }
                .setNegativeButton(R.string.btn_close, null)
                .show()
        }
    }

    private fun showSourceActionsDialog(source: PlaylistSource) {
        val isHttp = source.sourceUrl.startsWith("http://") || source.sourceUrl.startsWith("https://")
        val actions = if (isHttp) {
            arrayOf("تحديث القائمة من الإنترنت", "حذف هذه القائمة فقط")
        } else {
            arrayOf("حذف هذه القائمة فقط")
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("إدارة القائمة (${source.count} قناة)")
            .setItems(actions) { _, which ->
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
            .setNegativeButton(R.string.btn_cancel, null)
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
                    qualityHint = if (url.contains(".mpd", true)) "DASH" else "مخصصة",
                    isCustom = true
                )
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { repository.addCustomChannels(listOf(channel)) }
                    reloadChannelData()
                    selectChannel(channel)
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showImportM3uDialog() {
        val dialogBinding = DialogImportM3uBinding.inflate(LayoutInflater.from(this))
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

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.import_m3u_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.btn_import) { _, _ ->
                val url = dialogBinding.edtM3uUrl.text?.toString()?.trim().orEmpty()
                if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    importM3uFromUrl(url)
                } else {
                    Toast.makeText(this, "الرجاء إدخال رابط M3U صحيح يبدأ بـ http أو https", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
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
                setRequestProperty("User-Agent", "BathLite/1.1 (Android)")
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
                        "تمت إضافة $added قناة — استخدم زر الدول أو البحث للتنقل بسهولة",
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
        private const val MAX_TOP_CAROUSEL_ITEMS = 12

        private val CATEGORY_ACCENT_COLORS = intArrayOf(
            R.color.accent_teal,
            R.color.accent_amber,
            R.color.accent_blue,
            R.color.accent_green,
            R.color.accent_red
        )
    }
}
