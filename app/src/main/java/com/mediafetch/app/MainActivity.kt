package com.mediafetch.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediafetch.app.data.db.DownloadEntity
import com.mediafetch.app.data.model.DownloadStatus
import com.mediafetch.app.player.VideoPlayerScreen
import com.mediafetch.app.ui.components.FullAudioPlayerSheet
import com.mediafetch.app.ui.components.MiniPlayerBar
import com.mediafetch.app.ui.navigation.BottomTab
import com.mediafetch.app.ui.screens.HomeScreen
import com.mediafetch.app.ui.screens.LibraryScreen
import com.mediafetch.app.ui.screens.SettingsScreen
import com.mediafetch.app.ui.theme.BackgroundDark
import com.mediafetch.app.ui.theme.CyanAccent
import com.mediafetch.app.ui.theme.CyanBright
import com.mediafetch.app.ui.theme.MediaFetchTheme
import com.mediafetch.app.ui.theme.SurfaceBorder
import com.mediafetch.app.ui.theme.SurfaceDark
import com.mediafetch.app.ui.theme.SurfaceElevated
import com.mediafetch.app.ui.theme.TextMuted
import com.mediafetch.app.ui.theme.TextPrimary
import com.mediafetch.app.ui.theme.TextSecondary
import com.mediafetch.app.ui.viewmodel.HomeEvent
import com.mediafetch.app.ui.viewmodel.HomeViewModel
import com.mediafetch.app.ui.viewmodel.LibraryViewModel
import com.mediafetch.app.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_LIBRARY = "extra_open_library"
    }

    private val sharedUrlFlow = MutableStateFlow<String?>(null)
    private val openLibraryTrigger = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If the previous launch recorded an uncaught crash, show it immediately with Copy/Continue
        val crashFile = java.io.File(filesDir, MediaFetchApp.LAST_CRASH_FILE)
        if (crashFile.exists() && intent?.getBooleanExtra("skip_crash_report", false) != true) {
            val savedTrace = runCatching { crashFile.readText() }.getOrNull()
            if (!savedTrace.isNullOrBlank()) {
                runCatching { crashFile.delete() }
                showInlineCrashView(savedTrace)
                return
            }
        }

        try {
            runCatching {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0F172A"))
                )
            }
            handleIncomingIntent(intent)

            setContent {
                MediaFetchTheme {
                    val app = application as MediaFetchApp
                    MediaFetchRoot(
                        app = app,
                        sharedUrlFlow = sharedUrlFlow,
                        onConsumeSharedUrl = { sharedUrlFlow.value = null },
                        openLibraryTrigger = openLibraryTrigger,
                        onConsumeOpenLibrary = { openLibraryTrigger.value = false }
                    )
                }
            }
        } catch (t: Throwable) {
            showInlineCrashView(MediaFetchApp.buildCrashReport(Thread.currentThread(), t))
        }
    }

    private fun showInlineCrashView(trace: String) {
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))
            setPadding(40, 80, 40, 40)
        }
        root.addView(android.widget.TextView(this).apply {
            text = "MediaFetch Error Report"
            setTextColor(android.graphics.Color.parseColor("#EF4444"))
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        root.addView(android.widget.TextView(this).apply {
            text = "Tap Copy Error Log and share it so this can be fixed."
            setTextColor(android.graphics.Color.parseColor("#94A3B8"))
            textSize = 13f
            setPadding(0, 12, 0, 20)
        })
        val btnRow = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 20)
        }
        btnRow.addView(android.widget.Button(this).apply {
            text = "Copy Error Log"
            setBackgroundColor(android.graphics.Color.parseColor("#06B6D4"))
            setTextColor(android.graphics.Color.parseColor("#0F172A"))
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply { marginEnd = 12 }
            setOnClickListener {
                val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("MediaFetch Crash", trace))
                android.widget.Toast.makeText(this@MainActivity, "Copied error log!", android.widget.Toast.LENGTH_SHORT).show()
            }
        })
        btnRow.addView(android.widget.Button(this).apply {
            text = "Try Opening"
            setBackgroundColor(android.graphics.Color.parseColor("#334155"))
            setTextColor(android.graphics.Color.WHITE)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            setOnClickListener {
                startActivity(Intent(this@MainActivity, MainActivity::class.java).apply {
                    putExtra("skip_crash_report", true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
            }
        })
        root.addView(btnRow)
        val scroll = android.widget.ScrollView(this).apply {
            setBackgroundColor(android.graphics.Color.parseColor("#1E293B"))
            setPadding(24, 24, 24, 24)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        scroll.addView(android.widget.TextView(this).apply {
            text = trace
            setTextColor(android.graphics.Color.parseColor("#F8FAFC"))
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
        })
        root.addView(scroll)
        setContentView(root)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                sharedUrlFlow.value = sharedText
            }
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_LIBRARY, false)) {
            openLibraryTrigger.value = true
        }
    }
}

@Composable
private fun MediaFetchRoot(
    app: MediaFetchApp,
    sharedUrlFlow: MutableStateFlow<String?>,
    onConsumeSharedUrl: () -> Unit,
    openLibraryTrigger: MutableStateFlow<Boolean>,
    onConsumeOpenLibrary: () -> Unit
) {
    val context = LocalContext.current
    val homeVm: HomeViewModel = viewModel()
    val libraryVm: LibraryViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()

    val homeState by homeVm.uiState.collectAsState()
    val allDownloads by libraryVm.allDownloads.collectAsState()
    val libraryFilter by libraryVm.selectedFilter.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val isUpdatingYtDlp by settingsVm.isUpdatingYtDlp.collectAsState()
    val updateMessage by settingsVm.updateMessage.collectAsState()
    val audioState by app.audioController.state.collectAsState()

    var currentTab by remember { mutableStateOf<BottomTab>(BottomTab.Home) }
    var activeVideoEntity by remember { mutableStateOf<DownloadEntity?>(null) }
    var showFullAudioSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Track completed downloads to show a crisp completion snackbar
    val seenCompletedIds = remember { mutableSetOf<Long>() }
    var hasInitializedCompleted by remember { mutableStateOf(false) }

    LaunchedEffect(allDownloads) {
        val completed = allDownloads.filter { it.statusEnum == DownloadStatus.COMPLETED }
        if (!hasInitializedCompleted) {
            seenCompletedIds.addAll(completed.map { it.id })
            hasInitializedCompleted = true
        } else {
            val newlyDone = completed.firstOrNull { it.id !in seenCompletedIds }
            if (newlyDone != null) {
                seenCompletedIds.add(newlyDone.id)
                snackbarHostState.showSnackbar("Saved: ${newlyDone.title}")
            }
        }
    }

    // Request runtime permissions cleanly for Android 10-15 (and legacy API <= 28)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { /* Permissions granted or denied gracefully */ }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(800L)
        runCatching { com.mediafetch.app.engine.DownloadWorker.ensureNotificationChannels(context) }
        runCatching {
            val needed = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                        add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                }
            }
            if (needed.isNotEmpty()) {
                permissionLauncher.launch(needed.toTypedArray())
            }
        }
    }

    // Handle ACTION_SEND shared URLs immediately
    val pendingSharedUrl by sharedUrlFlow.collectAsState()
    LaunchedEffect(pendingSharedUrl) {
        val urlText = pendingSharedUrl ?: return@LaunchedEffect
        activeVideoEntity = null
        currentTab = BottomTab.Home
        homeVm.onPasteOrSharedUrl(urlText)
        onConsumeSharedUrl()
    }

    // Handle notification tap -> open Library tab
    val shouldOpenLibrary by openLibraryTrigger.collectAsState()
    LaunchedEffect(shouldOpenLibrary) {
        if (shouldOpenLibrary) {
            activeVideoEntity = null
            currentTab = BottomTab.Library
            onConsumeOpenLibrary()
        }
    }

    // Collect Home UI events
    LaunchedEffect(Unit) {
        homeVm.events.collectLatest { event ->
            when (event) {
                is HomeEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is HomeEvent.NavigateToLibrary -> currentTab = BottomTab.Library
            }
        }
    }

    // Fullscreen In-App Video Player overlay
    val playingVideo = activeVideoEntity
    if (playingVideo != null) {
        VideoPlayerScreen(
            entity = playingVideo,
            onBack = { activeVideoEntity = null },
            onPauseBackgroundAudio = { app.audioController.pauseIfPlaying() }
        )
        return
    }

    val activeDownloadCount = remember(allDownloads) {
        allDownloads.count {
            it.statusEnum in setOf(
                DownloadStatus.QUEUED,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.PROCESSING
            )
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
        containerColor = BackgroundDark,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceElevated,
                    contentColor = TextPrimary,
                    actionColor = CyanBright
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BackgroundDark)
                    .navigationBarsPadding()
            ) {
                // Docked persistent audio mini-player above bottom navigation
                MiniPlayerBar(
                    state = audioState,
                    onTogglePlayPause = { app.audioController.togglePlayPause() },
                    onNext = { app.audioController.seekNext() },
                    onPrevious = { app.audioController.seekPrevious() },
                    onClose = { app.audioController.dismiss() },
                    onOpenAudioSheet = { showFullAudioSheet = true }
                )

                HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.6f), thickness = 0.75.dp)

                NavigationBar(
                    containerColor = SurfaceDark,
                    tonalElevation = 0.dp
                ) {
                    BottomTab.items.forEach { tab ->
                        val selected = tab == currentTab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                val iconContent: @Composable () -> Unit = {
                                    if (tab.drawableRes != null) {
                                        Icon(
                                            painter = androidx.compose.ui.res.painterResource(id = tab.drawableRes),
                                            contentDescription = tab.label
                                        )
                                    } else {
                                        val vec = (if (selected) tab.selectedIcon else tab.unselectedIcon)!!
                                        Icon(
                                            imageVector = vec,
                                            contentDescription = tab.label
                                        )
                                    }
                                }
                                if (tab == BottomTab.Library && activeDownloadCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = CyanAccent,
                                                contentColor = BackgroundDark
                                            ) {
                                                Text(
                                                    text = activeDownloadCount.toString(),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    ) {
                                        iconContent()
                                    }
                                } else {
                                    iconContent()
                                }
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanBright,
                                selectedTextColor = CyanBright,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = CyanAccent.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            val bottomPad = PaddingValues(bottom = innerPadding.calculateBottomPadding())
            when (currentTab) {
                BottomTab.Home -> HomeScreen(
                    uiState = homeState,
                    onUrlChanged = homeVm::onUrlChanged,
                    onPasteUrl = homeVm::onPasteOrSharedUrl,
                    onClearUrl = homeVm::clearInput,
                    onFetch = { homeVm.fetchMetadata() },
                    onSelectKind = homeVm::selectMediaKind,
                    onSelectVideoHeight = homeVm::selectVideoHeight,
                    onSelectVideoContainer = homeVm::selectVideoContainer,
                    onSelectAudioFormat = homeVm::selectAudioFormat,
                    onSelectAudioBitrate = homeVm::selectAudioBitrate,
                    onTogglePlaylistItem = homeVm::togglePlaylistItem,
                    onSelectAllPlaylist = homeVm::setAllPlaylistSelected,
                    onStartDownload = homeVm::startDownload,
                    onUpdateAndRetry = homeVm::updateYtDlpAndRetry,
                    bottomContentPadding = bottomPad
                )

                BottomTab.Library -> LibraryScreen(
                    downloads = allDownloads,
                    selectedFilter = libraryFilter,
                    onFilterSelected = libraryVm::setFilter,
                    onPlayVideo = { entity -> activeVideoEntity = entity },
                    onPlayAudio = { entity -> libraryVm.playAudio(entity) },
                    onCancel = libraryVm::cancel,
                    onRetry = libraryVm::retry,
                    onDelete = libraryVm::delete,
                    onClearFailed = libraryVm::clearFailed,
                    bottomContentPadding = bottomPad
                )

                BottomTab.Settings -> SettingsScreen(
                    settings = settings,
                    isUpdatingYtDlp = isUpdatingYtDlp,
                    updateMessage = updateMessage,
                    onSetDefaultVideoQuality = settingsVm::setDefaultVideoQuality,
                    onSetDefaultVideoContainer = settingsVm::setDefaultVideoContainer,
                    onSetDefaultAudioFormat = settingsVm::setDefaultAudioFormat,
                    onSetDefaultAudioBitrate = settingsVm::setDefaultAudioBitrate,
                    onSetWifiOnly = settingsVm::setWifiOnly,
                    onUpdateYtDlp = settingsVm::updateYtDlp,
                    bottomContentPadding = bottomPad
                )
            }
        }
    }

    if (showFullAudioSheet && audioState.isVisible) {
        FullAudioPlayerSheet(
            state = audioState,
            onDismiss = { showFullAudioSheet = false },
            onTogglePlayPause = { app.audioController.togglePlayPause() },
            onSeekTo = { app.audioController.seekTo(it) },
            onNext = { app.audioController.seekNext() },
            onPrevious = { app.audioController.seekPrevious() }
        )
    }
}
