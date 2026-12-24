package com.example.gallerycleaner

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.example.gallerycleaner.ui.components.GlassButton
import com.example.gallerycleaner.ui.components.IosPage
import com.example.gallerycleaner.ui.components.ReliefButton
import com.example.gallerycleaner.ui.components.ReliefDialog
import com.example.gallerycleaner.ui.components.dissolveTransition
import com.example.gallerycleaner.ui.components.iosTransition
import com.example.gallerycleaner.ui.theme.GalleryCleanerTheme
import com.example.gallerycleaner.ui.theme.themedHeading
import java.io.PrintWriter
import java.io.StringWriter
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Matches the <intent android:action="..."> values declared in
// res/xml/shortcuts.xml — these are what tell MainActivity which screen a
// long-press launcher shortcut was meant to open.
// Lama refresh tinggi dipertahankan setelah jari diangkat, untuk guliran lanjutan.
private const val HIGH_REFRESH_HOLD_MS = 3_000L
private const val ACTION_VIEW_TRASH = "com.example.gallerycleaner.ACTION_VIEW_TRASH"
private const val ACTION_OPEN_SETTINGS = "com.example.gallerycleaner.ACTION_OPEN_SETTINGS"

// FragmentActivity, not ComponentActivity — Batch39 (Audit Gap P0 #4):
// androidx.biometric.BiometricPrompt's constructor requires a
// FragmentActivity host (it shows its auth UI as an internal
// DialogFragment). Safe swap: androidx.fragment's FragmentActivity has
// extended androidx.activity's ComponentActivity since Fragment 1.3.0,
// so every ComponentActivity API this file already relies on (setContent,
// rememberLauncherForActivityResult, getSystemService, ...) keeps working
// unchanged — this is strictly a widening of the base class, not a
// behavioral change to anything else in the file.
class MainActivity : FragmentActivity() {

    private lateinit var progressStore: ProgressStore
    private lateinit var trashStore: TrashStore
    private lateinit var statsStore: StatsStore
    private lateinit var folderLabelStore: FolderLabelStore
    private lateinit var settingsStore: SettingsStore

    // A plain Compose MutableState read directly by AppRoot. Because
    // launchMode="singleTask" is set in the manifest, tapping a shortcut
    // while the app is already running reuses this same Activity instance
    // via onNewIntent() rather than creating a new one — mutating this here
    // is enough to trigger recomposition and navigate, no separate event bus
    // needed.
    private var pendingShortcutAction by mutableStateOf<String?>(null)

    private val releaseHighRefresh = Runnable { preferDisplayMode(0) }

    /** Refresh tertinggi hanya selama layar disentuh dan sesaat sesudahnya; setelah itu diatur sistem. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        // Sengaja bukan rantai perbandingan `action`: Kotlin menjadikannya switch tanpa default.
        val down = action == MotionEvent.ACTION_DOWN
        val ended = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL
        if (down || ended) {
            window.decorView.removeCallbacks(releaseHighRefresh)
            if (down) {
                preferDisplayMode(fastestDisplayModeId())
            } else {
                window.decorView.postDelayed(releaseHighRefresh, HIGH_REFRESH_HOLD_MS)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    /** Mode tercepat pada resolusi yang sedang dipakai; 0 berarti tanpa permintaan. */
    private fun fastestDisplayModeId(): Int {
        val screen = window.decorView.display ?: return 0
        val current = screen.mode
        return screen.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate }?.modeId ?: 0
    }

    private fun preferDisplayMode(modeId: Int) {
        val attributes = window.attributes
        if (attributes.preferredDisplayModeId == modeId) return
        attributes.preferredDisplayModeId = modeId
        window.attributes = attributes
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingShortcutAction = intent.action
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        pendingShortcutAction = intent?.action

        // [KOTAK HITAM] 1. Periksa apakah sesi sebelumnya mengalami crash
        val prefs = getSharedPreferences("gallery_cleaner_debug", Context.MODE_PRIVATE)
        val savedCrashLog = prefs.getString("last_crash_log", null)
        if (savedCrashLog != null) {
            // Hapus log setelah dibaca agar tidak muncul terus-menerus
            prefs.edit().remove("last_crash_log").apply()
        }

        // [KOTAK HITAM] 2. Amankan sistem agar jika crash, log diselamatkan ke SharedPreferences
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val stringWriter = StringWriter()
            throwable.printStackTrace(PrintWriter(stringWriter))
            val fullStackTrace = stringWriter.toString()

            // Simpan paksa ke memori sebelum aplikasi menutup diri
            //noinspection ApplySharedPref -- proses akan mati; tulisan harus sinkron
            prefs.edit().putString("last_crash_log", fullStackTrace).commit()
            
            // Biarkan aplikasi menutup diri secara normal setelah data aman
            defaultHandler?.uncaughtException(thread, throwable)
        }

        progressStore = ProgressStore(applicationContext)
        trashStore = TrashStore(applicationContext)
        statsStore = StatsStore(applicationContext)
        folderLabelStore = FolderLabelStore(applicationContext)
        settingsStore = SettingsStore(applicationContext)

        // Batch38 — Audit Gap P0 #3: always-on (not opt-in, see
        // TrashExpiryWorker's class doc for why), idempotent via KEEP
        // policy so this being called on every cold start/process restart
        // never resets an already-ticking daily check.
        TrashExpiryWorker.schedule(applicationContext)

        setContent {
            val themeMode by settingsStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            val appTheme by settingsStore.appThemeFlow.collectAsStateWithLifecycle(initialValue = AppTheme.BURGUNDY)
            val darkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            GalleryCleanerTheme(darkTheme = darkTheme, appTheme = appTheme) {
                // Kanvas 0Z mesin relief: satu dasar untuk semua tema.
                com.example.gallerycleaner.ui.components.AppCanvas(Modifier.fillMaxSize()) {
                    // initial = null, not false: collectAsState briefly
                    // returns the initial value before DataStore's first
                    // real emission arrives. Defaulting to false would mean
                    // a person with app lock genuinely enabled could see a
                    // flash of AppRoot (their actual gallery) for that
                    // brief window before recomposition catches up to the
                    // true value — a real, if narrow, privacy leak for a
                    // security feature. null is treated as "don't know
                    // yet" below and renders neither screen until resolved,
                    // which fails closed instead of open.
                    val appLockEnabled by settingsStore.appLockEnabledFlow.collectAsStateWithLifecycle(initialValue = null)
                    // rememberSaveable, not remember: on rotation the whole
                    // Activity is torn down and recreated (no
                    // android:configChanges override in the manifest), so a
                    // plain `remember` would reset to locked on every
                    // rotation. rememberSaveable survives that via the
                    // normal save/restore Bundle, while still resetting on
                    // real process death — which is fine, a fresh process
                    // start is exactly when re-locking is wanted.
                    var isUnlocked by rememberSaveable { mutableStateOf(false) }
                    val lockDelaySeconds by settingsStore.appLockDelaySecondsFlow
                        .collectAsStateWithLifecycle(initialValue = null)
                    // Waktu app ditinggalkan (0 = tidak sedang menunggu jeda).
                    var leftAt by rememberSaveable { mutableLongStateOf(0L) }
                    fun delayExpired(): Boolean = leftAt != 0L &&
                        SystemClock.elapsedRealtime() - leftAt >= (lockDelaySeconds ?: 0) * 1000L
                    // Batch39 (Audit Gap P0 #4): androidx.biometric
                    // BiometricPrompt, not KeyguardManager's
                    // createConfirmDeviceCredentialIntent(). The old API is
                    // deprecated (was @Suppress("DEPRECATION")'d here
                    // before) and only ever showed the device's PIN/
                    // pattern/password screen — biometric wasn't a real
                    // option, just README's word for it. This is the
                    // actual fix, not a docs-only correction: allowing
                    // BIOMETRIC_STRONG or DEVICE_CREDENTIAL means the
                    // system now offers a fingerprint/face prompt first,
                    // with automatic fallback to the device's screen lock
                    // when biometrics aren't enrolled or fail — matching
                    // what README/Settings already claimed all along.
                    val biometricManager = remember { BiometricManager.from(this@MainActivity) }
                    val promptInfo = remember {
                        BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Buka kunci Snaply")
                            .setSubtitle("Konfirmasi kunci layar Anda untuk melanjutkan")
                            // No setNegativeButtonText(): mutually exclusive
                            // with DEVICE_CREDENTIAL below — the system
                            // supplies its own cancel affordance instead.
                            .setAllowedAuthenticators(
                                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                            )
                            .build()
                    }
                    val biometricExecutor = remember { ContextCompat.getMainExecutor(this@MainActivity) }
                    val biometricPrompt = remember {
                        BiometricPrompt(
                            this@MainActivity,
                            biometricExecutor,
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(
                                    result: BiometricPrompt.AuthenticationResult
                                ) {
                                    isUnlocked = true
                                }
                                // onAuthenticationError / onAuthenticationFailed:
                                // deliberately no-op. Staying locked and
                                // leaving AppLockScreen's Unlock button as
                                // the retry path is correct here — e.g. a
                                // user-initiated cancel is reported through
                                // onAuthenticationError and must not be
                                // treated as a failure state to recover
                                // from automatically.
                            }
                        )
                    }
                    // Single source of truth for "is there anything valid
                    // to authenticate against right now" — used both to
                    // gate auto-prompting below and to decide the fail-open
                    // branch, so the two can never disagree.
                    fun canUseBiometricUnlock(): Boolean =
                        biometricManager.canAuthenticate(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        ) == BiometricManager.BIOMETRIC_SUCCESS

                    // Re-lock exactly on a genuine backgrounding (home
                    // button, app switcher, etc.) — never on a rotation.
                    // isChangingConfigurations is true only during a
                    // config-change-triggered onStop, which is the same
                    // guard MainActivity already relies on elsewhere
                    // (performPermanentDeletion's retry state) for the
                    // identical "was this a real stop or just a rotation"
                    // distinction.
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner, appLockEnabled, lockDelaySeconds) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (appLockEnabled != true || lockDelaySeconds == null) return@LifecycleEventObserver
                            if (event == Lifecycle.Event.ON_STOP && !isChangingConfigurations) {
                                if (lockDelaySeconds == 0) {
                                    isUnlocked = false
                                } else if (isUnlocked && leftAt == 0L) {
                                    leftAt = SystemClock.elapsedRealtime()
                                }
                            } else if (event == Lifecycle.Event.ON_START) {
                                if (delayExpired()) isUnlocked = false
                                leftAt = 0L
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    when {
                        // Real value not resolved yet — render nothing
                        // rather than guess. See the collectAsState comment
                        // above for why this matters for a security gate
                        // specifically (fails closed, not open).
                        appLockEnabled == null || lockDelaySeconds == null -> Unit
                        appLockEnabled == true && (!isUnlocked || delayExpired()) -> {
                            LaunchedEffect(Unit) {
                                // Prompt hanya boleh muncul saat layar aktif; bila dipanggil
                                // setelah state disimpan, Android menolaknya diam-diam.
                                lifecycleOwner.lifecycle.withResumed {}
                                if (canUseBiometricUnlock()) {
                                    biometricPrompt.authenticate(promptInfo)
                                } else {
                                    // The device's screen lock was removed
                                    // (and no biometric is enrolled) after
                                    // this setting was turned on — there's
                                    // no valid credential left to
                                    // authenticate against, so holding the
                                    // gallery locked here would strand the
                                    // person with no way back in. Fail
                                    // open here specifically, unlike the
                                    // "unknown state" branch above: this is
                                    // a *known*, resolved state (lock is on,
                                    // but unusable), not an ambiguous one.
                                    isUnlocked = true
                                }
                            }
                            AppLockScreen(
                                onUnlockClick = {
                                    if (canUseBiometricUnlock()) {
                                        biometricPrompt.authenticate(promptInfo)
                                    }
                                }
                            )
                        }
                        else -> {
                            AppRoot(
                                progressStore = progressStore, 
                                trashStore = trashStore, 
                                statsStore = statsStore,
                                folderLabelStore = folderLabelStore,
                                settingsStore = settingsStore,
                                pendingShortcutAction = pendingShortcutAction,
                                onShortcutActionConsumed = { pendingShortcutAction = null },
                                initialCrashLog = savedCrashLog // Lempar data crash ke UI utama
                            )
                        }
                    }
                }
            }
        }
    }
}

private sealed class Screen {
    object Permission : Screen()
    object Onboarding : Screen()
    object Trash : Screen()
    object Settings : Screen()
    data class Swipe(val group: MediaGroup) : Screen()
    object Home : Screen()
}

private fun screenDepth(screen: Screen): Int = when (screen) {
    Screen.Permission -> 0
    Screen.Onboarding -> 1
    Screen.Home -> 2
    Screen.Trash, Screen.Settings, is Screen.Swipe -> 3
}

/** Bundles every value derived from (allMedia, trashedIds, expiredIds) that
 *  used to be computed synchronously in composition. Computed together in
 *  one background pass instead — see the LaunchedEffect in AppRoot. */
private data class DerivedMediaState(
    val activeMedia: List<MediaItem> = emptyList(),
    val trashItems: List<MediaItem> = emptyList(),
    val expiredTrashItems: List<MediaItem> = emptyList(),
    val totalLibraryBytes: Long = 0L,
    val trashReclaimableBytes: Long = 0L
)

// Batch40 (Audit Gap P0 #1): READ_MEDIA_VIDEO added alongside
// READ_MEDIA_IMAGES — video is now genuinely scanned (MediaDataSource
// queries MediaStore.Video.Media too), so requesting only the images
// permission would silently leave every video invisible to the app on
// API 33+ even though the query code expects to see them.
private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

@Composable
fun AppRoot(
    progressStore: ProgressStore, 
    trashStore: TrashStore, 
    statsStore: StatsStore,
    folderLabelStore: FolderLabelStore,
    settingsStore: SettingsStore,
    pendingShortcutAction: String?,
    onShortcutActionConsumed: () -> Unit,
    initialCrashLog: String?
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val folderLabels by folderLabelStore.allLabelsFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val trashRetentionDays by settingsStore.trashRetentionDaysFlow.collectAsStateWithLifecycle(
        initialValue = SettingsStore.DEFAULT_TRASH_RETENTION_DAYS
    )
    val hapticsEnabled by settingsStore.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val randomModeEnabled by settingsStore.randomModeEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val randomCount by settingsStore.randomCountFlow.collectAsStateWithLifecycle(initialValue = DEFAULT_RANDOM_COUNT)
    // Defaults to true (not false) for the brief window before DataStore's
    // real persisted value loads — this only matters for a split second,
    // but which way it's wrong matters: defaulting true means a genuinely
    // new install might flash Home before flipping to Onboarding once, a
    // one-time event. Defaulting false would instead flash Onboarding in
    // front of every returning user on every single app open, which is far
    // more disruptive for the common case.
    val hasSeenOnboarding by settingsStore.hasSeenOnboardingFlow.collectAsStateWithLifecycle(initialValue = true)

    // State untuk mengontrol pop-up tampilan error crash
    var activeCrashLog by remember { mutableStateOf(initialCrashLog) }

    var hasPermission by remember {
        mutableStateOf(
            requiredPermissions().all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    // Batch31: "Grant access" doing nothing after a real denial is a
    // classic generic-app gap — once the system permission dialog has been
    // shown and denied once, Android won't show it again on a plain
    // re-request; `shouldShowRequestPermissionRationale` returning false
    // for a still-ungranted permission AFTER a request has actually fired
    // is the standard signal for that ("permanently denied", which despite
    // the name also covers plain "denied twice" on many OEM skins, not
    // just an explicit "Don't ask again" tap). The ONLY way forward from
    // there is the app's own Settings screen — this flag drives showing
    // that path instead of a dead-end button.
    var permissionPermanentlyDenied by remember { mutableStateOf(false) }
    val activity = context as? android.app.Activity

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.all { it }
        if (!hasPermission && activity != null) {
            permissionPermanentlyDenied = requiredPermissions().any { perm ->
                ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
            }
        }
    }

    // Re-check on ON_RESUME so coming back from the system Settings screen
    // (after the user manually flips the permission there) picks up the
    // change immediately — without this, the app would keep showing
    // PermissionScreen until a full relaunch, even though access was
    // actually just granted.
    run {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val granted = requiredPermissions().all {
                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                    }
                    hasPermission = granted
                    if (granted) permissionPermanentlyDenied = false
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    // Batch44 (Audit Gap P1 #5): PersistentList, not a plain List. The old
    // `allMedia = allMedia + page` rebuilt the ENTIRE accumulated list from
    // scratch on every single page during progressive loading — on a large
    // library (thousands-tens of thousands of items, per the audit), that's
    // O(n) copying repeated for every page, so total work grows O(n²) in
    // library size. PersistentList.addAll() below does the same "produce a
    // new, Compose-observable value" job but via structural sharing — only
    // the new page's elements are actually new work, not a full copy of
    // everything already loaded. Every read call site (allMedia.filterNot,
    // .map, .filter in the derived-state effect below) keeps working
    // unchanged, since PersistentList still IS a List; only the 3 call
    // sites that REASSIGN allMedia from a plain-List-returning stdlib
    // function (filterNot/map) needed `.toPersistentList()` appended to
    // satisfy the type — see the Organize/Delete handlers further down.
    var allMedia by remember { mutableStateOf<PersistentList<MediaItem>>(persistentListOf()) }
    var isLoading by remember { mutableStateOf(false) }
    var groupMode by remember { mutableStateOf(GroupMode.MONTH) }
    var sortOption by remember { mutableStateOf(SortOption.DATE) }
    // ROADMAP Fase E "Default sort + arah" — the missing direction half of
    // sortOption above, same local-var-seeded-once pattern (see comment
    // below), NOT collectAsState for the identical reason: mutated
    // directly from Home's FilterRow and SwipeScreen's own sort menu.
    var sortAscending by remember { mutableStateOf(false) }
    // Batch29: load the persisted choice once at startup. A plain
    // `collectAsState` isn't used here (unlike appTheme/randomModeEnabled)
    // because `groupMode`/`sortOption` are mutated directly in several
    // places below (SwipeScreen's own sort menu, Home's FilterRow) — kept
    // as local `var`s exactly as before, this just seeds their initial
    // value instead of always starting at MONTH/DATE regardless of what
    // was last chosen. Persisting the loaded value straight back would
    // create a redundant DataStore write on every cold start for no
    // reason, so this reads once and never writes here — writes only
    // happen where the user actually changes the setting (see
    // onGroupModeChange/onSortChange below).
    LaunchedEffect(Unit) {
        groupMode = settingsStore.groupModeFlow.first()
        sortOption = settingsStore.sortOptionFlow.first()
        sortAscending = settingsStore.sortAscendingFlow.first()
    }
    // [Batch117] Bug report: rotating the device (portrait<->landscape) while
    // reviewing a folder always dumped the user back to Home first. Root
    // cause: AndroidManifest declares 0 configChanges for MainActivity, so
    // Android's default behavior applies — rotation DESTROYS AND RECREATES
    // the Activity. selectedGroup/showTrash/showSettings below were plain
    // remember{} (process-memory only, not Bundle-backed), so recreation
    // wiped them to null/false/false — currentScreen's when-cascade (bottom
    // of this function) then had nothing left to match but its final `else
    // -> Screen.Home` branch. Every other screen (Trash/Settings/Swipe) was
    // equally reachable from this same bug, not just Swipe.
    // showTrash/showSettings: cheap Booleans, safe to rememberSaveable
    // directly, 0 reconstruction needed.
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // selectedGroup: deliberately NOT rememberSaveable directly. A MediaGroup
    // can carry hundreds/thousands of MediaItem (an entire month/album) —
    // Bundle-backed saved-instance-state shares one small Binder transaction
    // ceiling (~1MB) across the WHOLE Bundle, not per-field, so serializing
    // every item's 11 fields on every rotation risks
    // TransactionTooLargeException on any real-sized library. Instead, only
    // the lightweight String key survives rotation (selectedGroupKey) —
    // selectedGroup itself is reconstructed by key-lookup once its source
    // data is ready again, see the LaunchedEffect right after `groups`/
    // `smartGroups`/`largestItems`/`onThisDayItems` are all declared below.
    var selectedGroup by remember { mutableStateOf<MediaGroup?>(null) }
    var selectedGroupKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Layar terakhir: Sampah, Setelan, folder, atau Beranda.
    val route = when {
        showTrash -> "trash"
        showSettings -> "settings"
        else -> selectedGroupKey?.let { "group:$it" } ?: "home"
    }
    var navReady by remember { mutableStateOf(false) }
    var awaitingGroup by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!NavCache.loaded) NavCache.fill(settingsStore.navSnapshot())
        // Pintasan dan pemulihan rotasi didahulukan.
        // Dari ikon, aksinya ACTION_MAIN (bukan null), jadi cek hanya aksi pintasan.
        val fromShortcut = pendingShortcutAction == ACTION_VIEW_TRASH ||
            pendingShortcutAction == ACTION_OPEN_SETTINGS
        if (!fromShortcut && !showTrash && !showSettings && selectedGroupKey == null) {
            val saved = NavCache["route"]
            when {
                saved == "trash" -> showTrash = true
                saved == "settings" -> showSettings = true
                saved.startsWith("group:") -> {
                    selectedGroupKey = saved.removePrefix("group:")
                    awaitingGroup = true
                }
            }
        }
        navReady = true
    }
    // Folder yang sudah tidak ada tidak boleh menahan layar selamanya.
    LaunchedEffect(awaitingGroup) {
        if (awaitingGroup) {
            kotlinx.coroutines.delay(3_000)
            awaitingGroup = false
        }
    }
    if (navReady) SaveNav("route", route)

    // Handles both cold start (pendingShortcutAction set from the launch
    // Intent in onCreate) and the app already running (updated via
    // onNewIntent since MainActivity is launchMode="singleTask"). Consuming
    // the action by resetting it to null (below) is what makes repeat taps
    // of the same shortcut keep working — each tap is a null -> action
    // transition, which LaunchedEffect always sees as a real key change,
    // rather than the action value just staying the same between taps.
    LaunchedEffect(pendingShortcutAction) {
        when (pendingShortcutAction) {
            ACTION_VIEW_TRASH -> {
                showSettings = false
                showTrash = true
            }
            ACTION_OPEN_SETTINGS -> {
                showTrash = false
                showSettings = true
            }
            else -> return@LaunchedEffect
        }
        onShortcutActionConsumed()
    }

    val trashedItems by trashStore.trashedItemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val trashedIds = remember(trashedItems) { trashedItems.map { it.id }.toSet() }
    val expiredIds by remember(trashRetentionDays) { trashStore.expiredItemIdsFlow(trashRetentionDays) }
        .collectAsStateWithLifecycle(initialValue = emptySet())

    var isLoadingMore by remember { mutableStateOf(false) }
    // Bumping this re-runs the effect below even though `hasPermission`
    // hasn't changed — the one way to force a completely fresh MediaStore
    // query on demand (e.g. after renaming a folder in another gallery app,
    // in case its own index was stale rather than ours).
    var refreshTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(hasPermission, refreshTrigger) {
        if (hasPermission) {
            isLoading = true
            allMedia = persistentListOf()
            var firstPage = true
            withContext(Dispatchers.IO) {
                MediaRepository.loadMediaProgressively(context).collect { page ->
                    withContext(Dispatchers.Main) {
                        allMedia = allMedia.addAll(page)
                        if (firstPage) {
                            isLoading = false
                            isLoadingMore = true
                            firstPage = false
                        }
                    }
                }
            }
            isLoadingMore = false
        }
    }

    // All of this used to be `remember(allMedia, trashedIds) { ... }` — which
    // avoids recomputing when the keys are unchanged, but still runs the
    // filter/sum synchronously ON the main/composition thread whenever they
    // DO change. During progressive gallery loading, allMedia changes on
    // every single page (every few hundred ms for a large library), so this
    // was doing repeated O(n) work on the UI thread exactly while the user
    // is scrolling — the actual cause of scroll stutter reappearing.
    // Computing it in a background coroutine instead means composition only
    // ever reads an already-computed value; the list never blocks on this.
    var derivedMedia by remember { mutableStateOf(DerivedMediaState()) }
    LaunchedEffect(allMedia, trashedIds, expiredIds) {
        derivedMedia = withContext(Dispatchers.Default) {
            val active = allMedia.filterNot { it.id in trashedIds }
            val trash = allMedia.filter { it.id in trashedIds }
            DerivedMediaState(
                activeMedia = active,
                trashItems = trash,
                expiredTrashItems = trash.filter { it.id in expiredIds },
                totalLibraryBytes = active.sumOf { it.sizeBytes },
                trashReclaimableBytes = trash.sumOf { it.sizeBytes }
            )
        }
    }
    val activeMedia = derivedMedia.activeMedia
    val trashItems = derivedMedia.trashItems
    val expiredTrashItems = derivedMedia.expiredTrashItems

    // Distinct folders already present in the active library — offered as
    // quick-pick suggestions in the "Organize" folder dialog (SwipeScreen)
    // so a typo can't silently create a stray near-duplicate folder.
    // [Regression fix] Was `remember(activeMedia) { .map/.filter/.distinct/.sorted }`
    // — the identical synchronous-on-main-thread shape flagged 2 blocks above
    // for derivedMedia ("the actual cause of scroll stutter"): activeMedia's
    // reference changes on every progressive-load page AND after every
    // trash/organize action, so this was re-running an O(n log n) scan on
    // the UI thread on every one of those, both during Home scrolling
    // (still loading) and during the Swipe->Home transition after a batch
    // action (transitionSpec's animation sharing the same blocked frame).
    // Same fix, same precedent already established in this file.
    var existingFolders by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(activeMedia) {
        existingFolders = withContext(Dispatchers.Default) {
            activeMedia.map { it.relativePath }.filter { it.isNotBlank() }.distinct().sorted()
        }
    }

    var groups by remember { mutableStateOf<List<MediaGroup>>(emptyList()) }
    LaunchedEffect(activeMedia, groupMode, sortOption, sortAscending) {
        groups = withContext(Dispatchers.Default) {
            MediaRepository.group(activeMedia, groupMode, sortOption, sortAscending)
        }
    }

    var smartGroups by remember { mutableStateOf<List<MediaGroup>>(emptyList()) }
    var onThisDayItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    LaunchedEffect(activeMedia) {
        // Debounced, not immediate. MediaRepository.loadMediaProgressively
        // emits a new page roughly every few hundred ms while a large
        // gallery streams in, and `activeMedia` (this effect's key) changes
        // on every single one of those emissions — restarting this effect
        // each time. Running smartCategories() synchronously on every
        // restart meant rescanning the *entire* active list (screenshot +
        // large-file filters) again and again as it grew, for a section the
        // user isn't even looking at yet (Quick Clean sits below the
        // dashboard, off-screen during initial load). A short debounce here
        // means only the "settled" state after a burst of pages actually
        // pays for a scan — cheap, and zero UX cost since this section was
        // never part of the "instant first paint" the progressive loader is
        // optimizing for in the first place (see MediaRepository.kt).
        delay(200)
        val quickCategories = withContext(Dispatchers.Default) {
            MediaRepository.smartCategories(activeMedia)
        }
        smartGroups = quickCategories
        // Same in-memory pass, same debounce window — onThisDay() is just as
        // cheap as smartCategories() (a single filter over data already
        // loaded), so it doesn't need a dispatcher hop or delay of its own.
        onThisDayItems = withContext(Dispatchers.Default) {
            MediaRepository.onThisDay(activeMedia)
        }
    }

    // Blur/near-duplicate detection: on-demand only (see MediaRepository's
    // doc comments on findBlurryPhotos/findNearDuplicates for why) — state
    // starts Idle and only moves once the person actually taps "Scan".
    var blurryScanState by remember { mutableStateOf<ScanState<List<MediaItem>>>(ScanState.Idle) }
    var nearDupScanState by remember { mutableStateOf<ScanState<List<MediaGroup>>>(ScanState.Idle) }

    fun scanBlurryPhotos() {
        blurryScanState = ScanState.Scanning
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                MediaRepository.findBlurryPhotos(context, activeMedia)
            }
            blurryScanState = ScanState.Done(result)
        }
    }

    fun scanNearDuplicates() {
        nearDupScanState = ScanState.Scanning
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                MediaRepository.findNearDuplicates(context, activeMedia)
            }
            nearDupScanState = ScanState.Done(result)
        }
    }

    // Batch52 (Audit Gap P1 #6, stage 2b) — exact-duplicate scan, now
    // on-demand like blur/near-dup above (was automatic inside the
    // LaunchedEffect(activeMedia) block until this batch). Unlike those
    // two, this one reports progress% (MediaScanner.findExactDuplicates'
    // onProgress callback, wired since Batch47) and can be cancelled
    // mid-scan — kept as separate state/functions rather than folding into
    // ScanState<T> itself, since blur/near-dup weren't asked to gain
    // progress/cancel in this batch and ScanState is shared across all
    // three (changing it risks their behavior too).
    var duplicateScanState by remember { mutableStateOf<ScanState<List<MediaItem>>>(ScanState.Idle) }
    var duplicateScanProgress by remember { mutableFloatStateOf(0f) }
    var duplicateScanJob by remember { mutableStateOf<Job?>(null) }

    fun scanDuplicates() {
        duplicateScanState = ScanState.Scanning
        duplicateScanProgress = 0f
        duplicateScanJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                MediaRepository.findExactDuplicates(context, activeMedia) { checked, total ->
                    // Written from Dispatchers.IO — safe, same reasoning as
                    // ApkDownloader's progress callback in SettingsScreen.kt:
                    // Compose snapshot state writes are thread-safe and the
                    // recomposition itself is scheduled on the main thread.
                    duplicateScanProgress = if (total > 0) checked.toFloat() / total else 0f
                }
            }
            duplicateScanState = ScanState.Done(result)
            duplicateScanJob = null
        }
    }

    fun cancelDuplicateScan() {
        duplicateScanJob?.cancel()
        duplicateScanJob = null
        duplicateScanState = ScanState.Idle
        duplicateScanProgress = 0f
    }

    val totalFreedBytes by statsStore.totalFreedBytesFlow.collectAsStateWithLifecycle(initialValue = 0L)
    val totalDeletedCount by statsStore.totalDeletedCountFlow.collectAsStateWithLifecycle(initialValue = 0)
    val cleanupGoalBytes by settingsStore.cleanupGoalBytesFlow.collectAsStateWithLifecycle(initialValue = DEFAULT_CLEANUP_GOAL_BYTES)
    val backupBeforeDeleteEnabled by settingsStore.backupBeforeDeleteEnabledFlow.collectAsStateWithLifecycle(initialValue = false)

    // Surface the biggest space hogs directly on the dashboard. This turns
    // storage pressure into an immediately actionable list instead of making
    // the user hunt through folders or the generic Large Files category.
    val largestItems = remember(activeMedia) {
        activeMedia.sortedByDescending { it.sizeBytes }.take(5)
    }

    // [Batch117] Reconstructs selectedGroup after Activity recreation (see
    // doc comment on selectedGroupKey above for the full root-cause + why
    // the MediaGroup itself isn't just rememberSaveable directly).
    // groups/smartGroups/largestItems/onThisDayItems are ALL cheap,
    // automatic recomputations from activeMedia (their own LaunchedEffects
    // above — none of them wait on a user-triggered action), so they're
    // reliably available again shortly after rotation, same timing as a
    // cold start. Re-fires as each of those sources fills in progressively;
    // `selectedGroup != null` guards it from clobbering a restore that
    // already succeeded, or firing at all on a normal (non-rotation)
    // session where selectedGroupKey stays null throughout.
    // Deliberately does NOT cover "Blurry photos"/"Similar photos"/
    // "Duplicate files" — those come from blurryScanState/nearDupScanState/
    // duplicateScanState, on-demand USER-triggered scans (Batch52/54/61)
    // that are genuinely lost on rotation, not auto-recomputed; silently
    // re-running one of those here would mean the user gets an expensive
    // scan they never asked for a second time. Also doesn't cover "Search
    // results" — query/results live in HomeScreen's own local state, a
    // separate lift out of scope for this fix. Rotating out of those 4
    // specific categories still falls back to Home — same as before this
    // fix, not a new regression, just a narrower residual gap (documented
    // in PROJECT_STATE.md).
    LaunchedEffect(selectedGroupKey, groups, smartGroups, largestItems, onThisDayItems) {
        val keyToRestore = selectedGroupKey ?: return@LaunchedEffect
        if (selectedGroup != null) return@LaunchedEffect
        val found = groups.find { it.key == keyToRestore }
            ?: smartGroups.find { it.key == keyToRestore }
            ?: (if (keyToRestore == "Largest files" && largestItems.isNotEmpty())
                    MediaGroup("Largest files", largestItems) else null)
            ?: (if (keyToRestore == "On this day" && onThisDayItems.isNotEmpty())
                    MediaGroup("On this day", onThisDayItems) else null)
            ?: return@LaunchedEffect
        // Same reshuffle-on-(re)entry rule the original onGroupClick handler
        // below already applies when randomModeEnabled — kept identical here
        // for consistency rather than inventing a second rule for this path.
        // [Batch137] .take(randomCount) added to match onGroupClick below —
        // safe even if found.items is smaller than randomCount (take() just
        // returns everything it has, 0 crash/clamp needed).
        selectedGroup = if (randomModeEnabled) {
            found.copy(items = found.items.shuffled().take(randomCount))
        } else {
            found
        }
    }

    var pendingDeleteRetry by remember { mutableStateOf<List<MediaItem>?>(null) }
    val deleteRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val items = pendingDeleteRetry
        if (result.resultCode == android.app.Activity.RESULT_OK && items != null) {
            allMedia = allMedia.filterNot { item -> items.any { it.id == item.id } }.toPersistentList()
            scope.launch {
                trashStore.remove(items.map { it.id })
                statsStore.recordDeletion(items.sumOf { it.sizeBytes }, items.size)
            }
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.resources.getQuantityString(
                        R.plurals.main_deleted_photos, items.size, items.size,
                        formatBytes(items.sumOf { it.sizeBytes })
                    )
                )
            }
        } else if (items != null) {
            scope.launch {
                snackbarHostState.showSnackbar("Gagal menghapus berkas atau izin ditolak")
            }
        }
        pendingDeleteRetry = null
    }

    // Compression's own launcher+pending-state pair, separate from delete's
    // above — reusing one launcher for two different pending actions would
    // mean its callback couldn't tell which kind of request it's resuming
    // after the system dialog closes.
    var pendingCompressRetry by remember { mutableStateOf<List<MediaItem>?>(null) }
    val compressRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val items = pendingCompressRetry
        pendingCompressRetry = null
        if (result.resultCode == android.app.Activity.RESULT_OK && items != null) {
            // Write access for the whole batch was just granted — every
            // compressInPlace() call below should now succeed without
            // hitting RecoverableSecurityException again.
            scope.launch(Dispatchers.IO) {
                var saved = 0L
                items.forEach { item ->
                    val outcome = ImageCompressor.compressInPlace(context, item)
                    if (outcome is ImageCompressor.Result.Success) saved += outcome.savedBytes
                }
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar(
                        if (saved > 0) "Berhasil dikompres — hemat ${formatBytes(saved)}" else "Tidak ada yang perlu dikompres"
                    )
                }
            }
        } else if (items != null) {
            scope.launch { snackbarHostState.showSnackbar("Izin kompresi ditolak") }
        }
    }

    /** Compresses [items] in place at a balanced quality. On Android 11+
     *  (where MediaStore.createWriteRequest exists), asks for write access
     *  to the whole batch up front — one system dialog for the selection,
     *  not one per photo. Below that, compresses directly and stops at the
     *  first RecoverableSecurityException rather than juggling a queue of
     *  per-item consent dialogs, which would be a jarring, repeated-prompt
     *  experience on those older OS versions. */
    fun performCompression(items: List<MediaItem>) {
        if (items.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            if (ImageCompressor.supportsBatchWriteRequest()) {
                try {
                    val uris = items.map { it.uri }
                    val pending = MediaStore.createWriteRequest(context.contentResolver, uris)
                    withContext(Dispatchers.Main) {
                        pendingCompressRetry = items
                        compressRequestLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    android.util.Log.w("MainActivity", "Kegagalan ditangani", e)
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar("Gagal meminta izin kompresi")
                    }
                }
            } else {
                var saved = 0L
                var needsPermission = false
                for (item in items) {
                    when (val result = ImageCompressor.compressInPlace(context, item)) {
                        is ImageCompressor.Result.Success -> saved += result.savedBytes
                        is ImageCompressor.Result.NeedsPermission -> {
                            needsPermission = true
                            break
                        }
                        else -> Unit
                    }
                }
                withContext(Dispatchers.Main) {
                    when {
                        needsPermission -> snackbarHostState.showSnackbar(
                            "Beberapa foto memerlukan izin tambahan — coba lagi satu per satu"
                        )
                        saved > 0 -> snackbarHostState.showSnackbar("Berhasil dikompres — hemat ${formatBytes(saved)}")
                        else -> snackbarHostState.showSnackbar("Tidak ada yang perlu dikompres")
                    }
                }
            }
        }
    }

    // Declared BEFORE performPermanentDeletion below, same fix as Batch18's
    // applyOrganizeResult/organizeRequestLauncher ordering (see that doc
    // comment + PROJECT_STATE.md Batch18 / CI run 141): Kotlin local
    // functions must already be in scope at their point of use — including
    // inside a nested lambda — so declaring this after the function that
    // references it would be an "Unresolved reference" build failure.
    // Bug fix (found during review, no prior tracker entry): both branches
    // below used to run their MediaStore call directly on whichever thread
    // called this function — for the no-backup delete path (see
    // performPermanentDeletion below), that's the Main/UI thread, in
    // violation of this project's own "I/O and heavy computation must use
    // Coroutines (Dispatchers.IO/Default), never block Main" rule.
    // `MediaStore.createDeleteRequest()` is the same category of synchronous
    // binder call `performCompression` already runs on Dispatchers.IO for
    // its `MediaStore.createWriteRequest()` equivalent (see that function,
    // above) — and `DeleteHelper.deleteDirectly()` is worse in practice,
    // since it loops a blocking `ContentResolver.delete()` once per item.
    // Now `suspend`, with both blocking calls wrapped in
    // `withContext(Dispatchers.IO)`; every Compose-state write and every
    // `ActivityResultLauncher.launch()` call stays exactly where it already
    // was relative to those calls — a `withContext` block always resumes
    // back on the dispatcher that entered it, so nothing here needed to
    // move. Call site below (`performPermanentDeletion`'s no-backup branch)
    // updated to `scope.launch { }` since it's no longer callable directly
    // from a non-suspend context; the backup-enabled branch already calls
    // this from inside a coroutine (`withContext(Dispatchers.Main) { }`),
    // so it needed no change.
    suspend fun proceedWithPermanentDeletion(items: List<MediaItem>) {
        val uris = items.map { it.uri }
        pendingDeleteRetry = items
        val pendingIntent = withContext(Dispatchers.IO) {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        }
        deleteRequestLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
    }

    /** ROADMAP Fase B item 7. Backup (if enabled) must run BEFORE the
     *  delete request is even launched — it's the only point `item.uri` is
     *  guaranteed still readable, on both the API 30+ system-dialog path
     *  and the legacy direct-delete path above. Trade-off, documented in
     *  `BackupHelper`: if the person cancels the API 30+ system dialog,
     *  the backup copy was already made and is simply left behind —
     *  harmless (an extra safety copy), unlike the alternative of backing
     *  up only after a confirmed delete, which isn't possible once the
     *  source is gone. */
    fun performPermanentDeletion(items: List<MediaItem>) {
        if (items.isEmpty()) return
        if (backupBeforeDeleteEnabled) {
            scope.launch(Dispatchers.IO) {
                BackupHelper.backupBeforeDelete(context, items)
                withContext(Dispatchers.Main) { proceedWithPermanentDeletion(items) }
            }
        } else {
            scope.launch { proceedWithPermanentDeletion(items) }
        }
    }

    /** Reflects a successful move in local state without a full library
     *  rescan: updates each moved item's `relativePath`/`bucketName` in
     *  place in `allMedia`, rather than deleting it from the list the way
     *  performPermanentDeletion does. Organize isn't deletion — the photo
     *  is still in the library, just under a different folder, so total
     *  library size/count must stay exactly the same.
     *
     *  Declared BEFORE organizeRequestLauncher below (Batch18 fix) — Kotlin
     *  local functions, unlike top-level ones, must already be in scope at
     *  their point of use even inside a nested lambda; declaring it after
     *  the launcher that references it was an "Unresolved reference" build
     *  failure (see PROJECT_STATE.md Batch18 / CI run 141). */
    fun applyOrganizeResult(movedIds: Set<Long>, targetFolder: String) {
        if (movedIds.isEmpty()) return
        val newBucketName = targetFolder.trimEnd('/').substringAfterLast('/', targetFolder)
        allMedia = allMedia.map { item ->
            if (item.id in movedIds) {
                item.copy(relativePath = targetFolder, bucketName = newBucketName)
            } else item
        }.toPersistentList()
    }

    /** Last-good-write-request pending state for "Organize" (ROADMAP Fase A
     *  item 2) — mirrors pendingCompressRetry's shape exactly. [second] is
     *  the destination folder, carried alongside the items so the retry
     *  after the system consent dialog knows where to move them, same as
     *  before the dialog interrupted the flow. */
    var pendingOrganizeRetry by remember { mutableStateOf<Pair<List<MediaItem>, String>?>(null) }
    val organizeRequestLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingOrganizeRetry
        pendingOrganizeRetry = null
        if (result.resultCode == android.app.Activity.RESULT_OK && pending != null) {
            val (items, targetFolder) = pending
            scope.launch(Dispatchers.IO) {
                // Write access for the whole batch was just granted (API 30+
                // path) — every MoveHelper.moveTo call below should now
                // succeed without hitting RecoverableSecurityException again.
                //
                // Batch62 (Audit Gap P1 #9): PartialSuccess is tracked
                // separately from movedIds on purpose — it means the file
                // moved on disk but MediaStore's row couldn't be confirmed
                // updated even after MoveHelper awaited the media scanner's
                // own callback (see MoveHelper.Result.PartialSuccess's doc
                // comment). Folding it into movedIds here would repeat the
                // exact bug this fixes: applyOrganizeResult would show the
                // item in its new folder in-memory while a fresh MediaStore
                // query could still disagree.
                val results = items.associateWith { item -> MoveHelper.moveTo(context, item, targetFolder) }
                val movedIds = results.filterValues {
                    it is MoveHelper.Result.Success || it == MoveHelper.Result.AlreadyThere
                }.keys.map { it.id }.toSet()
                val partialCount = results.values.count { it is MoveHelper.Result.PartialSuccess }
                withContext(Dispatchers.Main) {
                    applyOrganizeResult(movedIds, targetFolder)
                    if (movedIds.isNotEmpty()) {
                        snackbarHostState.showSnackbar(
                            context.resources.getQuantityString(
                                R.plurals.main_moved_photos, movedIds.size, movedIds.size, targetFolder
                            )
                        )
                    }
                    if (partialCount > 0) {
                        snackbarHostState.showSnackbar(
                            "$partialCount berkas sudah dipindahkan tetapi belum terverifikasi — buka ulang aplikasi untuk menyinkronkan"
                        )
                    }
                    val failedCount = items.size - movedIds.size - partialCount
                    if (failedCount > 0) {
                        snackbarHostState.showSnackbar("Gagal memindahkan $failedCount berkas")
                    }
                }
            }
        } else if (pending != null) {
            scope.launch { snackbarHostState.showSnackbar("Izin untuk memindahkan berkas ditolak") }
        }
    }

    /** Moves [items] to [targetFolder]. On API 30+, requests write access
     *  for the whole batch up front via `MediaStore.createWriteRequest` —
     *  one system dialog for the selection, exactly mirroring
     *  performCompression's batched path above. Below that, moves directly
     *  (MoveHelper handles the RELATIVE_PATH vs. direct-file split
     *  internally) and stops at the first RecoverableSecurityException,
     *  same reasoning as performCompression's non-batched fallback: one
     *  repeated-prompt experience per photo would be worse than asking the
     *  user to retry after granting access to the first one. */
    fun performOrganize(items: List<MediaItem>, targetFolder: String) {
        if (items.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            if (MoveHelper.supportsBatchWriteRequest()) {
                try {
                    val uris = items.map { it.uri }
                    val pending = MediaStore.createWriteRequest(context.contentResolver, uris)
                    withContext(Dispatchers.Main) {
                        pendingOrganizeRetry = items to targetFolder
                        organizeRequestLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    }
                } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    android.util.Log.w("MainActivity", "Kegagalan ditangani", e)
                    withContext(Dispatchers.Main) {
                        snackbarHostState.showSnackbar("Gagal meminta izin untuk memindahkan berkas")
                    }
                }
            } else {
                val movedIds = mutableSetOf<Long>()
                val partialIds = mutableSetOf<Long>()
                var needsPermissionSender: IntentSender? = null
                for (item in items) {
                    when (val result = MoveHelper.moveTo(context, item, targetFolder)) {
                        is MoveHelper.Result.Success -> movedIds.add(item.id)
                        MoveHelper.Result.AlreadyThere -> movedIds.add(item.id)
                        // Batch62 (Audit Gap P1 #9) — moved on disk, but not
                        // confirmed in MediaStore even after MoveHelper
                        // awaited the scanner's own callback. Excluded from
                        // movedIds (no optimistic local-state update — see
                        // the retry-path block above for why) and, below,
                        // excluded from the retry list too: re-running
                        // moveTo on an item whose file already relocated
                        // would just fail (sourceFile no longer exists at
                        // the old path), not actually help it retry.
                        is MoveHelper.Result.PartialSuccess -> partialIds.add(item.id)
                        is MoveHelper.Result.NeedsPermission -> {
                            needsPermissionSender = result.recoverySender
                            break
                        }
                        MoveHelper.Result.Failed -> Unit
                    }
                }
                withContext(Dispatchers.Main) {
                    if (movedIds.isNotEmpty()) applyOrganizeResult(movedIds, targetFolder)
                    val sender = needsPermissionSender
                    if (sender != null) {
                        pendingOrganizeRetry = items.filterNot { it.id in movedIds || it.id in partialIds } to targetFolder
                        organizeRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    } else {
                        if (movedIds.isNotEmpty()) {
                            snackbarHostState.showSnackbar(
                                context.resources.getQuantityString(
                                    R.plurals.main_moved_photos, movedIds.size, movedIds.size, targetFolder
                                )
                            )
                        }
                        if (partialIds.isNotEmpty()) {
                            snackbarHostState.showSnackbar(
                                "${partialIds.size} berkas sudah dipindahkan tetapi belum terverifikasi — buka ulang aplikasi untuk menyinkronkan"
                            )
                        }
                        val failedCount = items.size - movedIds.size - partialIds.size
                        if (failedCount > 0) {
                            snackbarHostState.showSnackbar("Gagal memindahkan $failedCount berkas")
                        }
                    }
                }
            }
        }
    }

    BackHandler(enabled = showTrash) { showTrash = false }
    BackHandler(enabled = showSettings) { showSettings = false }

    val openGroup = selectedGroup
    LaunchedEffect(openGroup != null) { if (openGroup != null) awaitingGroup = false }
    // Jangan gambar Beranda sebelum tujuan terakhir siap.
    val holding = !navReady || (awaitingGroup && openGroup == null)
    val currentScreen = when {
        !hasPermission -> Screen.Permission
        !hasSeenOnboarding -> Screen.Onboarding
        showTrash -> Screen.Trash
        showSettings -> Screen.Settings
        openGroup != null -> Screen.Swipe(openGroup)
        else -> Screen.Home
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!holding) androidx.compose.animation.AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                val target = screenDepth(targetState)
                val from = screenDepth(initialState)
                // Layar gerbang (izin, perkenalan) tidak punya urutan dengan Beranda.
                if (minOf(from, target) < screenDepth(Screen.Home)) {
                    dissolveTransition()
                } else {
                    iosTransition(forward = target >= from, depth = target)
                }
            },
            label = "screen-transition"
        ) { screen ->
            IosPage { when (screen) {
                Screen.Permission -> PermissionScreen(
                    permanentlyDenied = permissionPermanentlyDenied,
                    onRequest = { permissionLauncher.launch(requiredPermissions()) },
                    onOpenSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        )
                    }
                )
                Screen.Onboarding -> OnboardingScreen(
                    onDone = { scope.launch { settingsStore.setHasSeenOnboarding(true) } }
                )
                Screen.Trash -> TrashScreen(
                    items = trashItems,
                    trashedAtMillis = trashedItems.associate { it.id to it.trashedAtMillis },
                    expiryDays = trashRetentionDays,
                    onBack = { showTrash = false },
                    onRestore = { ids ->
                        scope.launch {
                            trashStore.remove(ids)
                            snackbarHostState.showSnackbar(
                                context.resources.getQuantityString(
                                    R.plurals.main_restored_photos, ids.size, ids.size
                                )
                            )
                        }
                    },
                    onDeletePermanently = { ids ->
                        performPermanentDeletion(trashItems.filter { it.id in ids })
                    }
                )
                Screen.Settings -> SettingsScreen(
                    settingsStore = settingsStore,
                    onBack = { showSettings = false }
                )
                is Screen.Swipe -> SwipeScreen(
                    group = screen.group,
                    // Custom in-app label takes priority over the raw
                    // folder name — the whole point of it is to stand in
                    // for a device Gallery's own naming that we can't read.
                    displayName = folderLabels[screen.group.key] ?: displayGroupName(screen.group.key),
                    progressStore = progressStore,
                    hapticsEnabled = hapticsEnabled,
                    onCompressRequest = ::performCompression,
                    existingFolders = existingFolders,
                    onOrganizeRequest = ::performOrganize,
                    sortOption = sortOption,
                    // Reuses the SAME sortOption state Home's own sort menu
                    // writes to — one source of truth, deliberately not a
                    // screen-local copy. Changing sort from inside
                    // SwipeScreen also changes what Home shows next time,
                    // which matches how every other shared setting in this
                    // app already behaves (groupMode, randomModeEnabled).
                    onSortChange = { sortOption = it; scope.launch { settingsStore.setSortOption(it) } },
                    sortAscending = sortAscending,
                    onSortDirectionChange = { sortAscending = it; scope.launch { settingsStore.setSortAscending(it) } },
                    onBack = { selectedGroup = null; selectedGroupKey = null },
                    onFinishWithDeletions = { deletions ->
                        scope.launch {
                            try {
                                val ids = deletions.map { it.id }
                                trashStore.addToTrash(ids)
                                if (ids.isNotEmpty()) {
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.resources.getQuantityString(
                                            R.plurals.main_trashed_photos, ids.size, ids.size
                                        ),
                                        actionLabel = "Batalkan",
                                        duration = SnackbarDuration.Long
                                    )
                                    // Reversible unlike permanent delete above (no
                                    // Undo shown there) — trashStore.remove() is
                                    // the exact inverse of addToTrash() just
                                    // above, activeMedia/trashItems recompute
                                    // reactively from it, no allMedia patch needed.
                                    if (result == SnackbarResult.ActionPerformed) {
                                        trashStore.remove(ids)
                                    }
                                }
                            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                                throw e
                            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                                android.util.Log.w("MainActivity", "Kegagalan ditangani", e)
                                snackbarHostState.showSnackbar("Gagal memproses data geseran")
                            }
                        }
                    }
                )
                Screen.Home -> HomeScreen(
                    groups = groups,
                    smartGroups = smartGroups,
                    onThisDayItems = onThisDayItems,
                    blurryScanState = blurryScanState,
                    onScanBlurry = ::scanBlurryPhotos,
                    nearDupScanState = nearDupScanState,
                    onScanNearDuplicates = ::scanNearDuplicates,
                    duplicateScanState = duplicateScanState,
                    duplicateScanProgress = duplicateScanProgress,
                    onScanDuplicates = ::scanDuplicates,
                    onCancelDuplicateScan = ::cancelDuplicateScan,
                    groupMode = groupMode,
                    sortOption = sortOption,
                    progressStore = progressStore,
                    isLoading = isLoading,
                    isLoadingMore = isLoadingMore,
                    trashCount = trashItems.size,
                    totalLibraryBytes = derivedMedia.totalLibraryBytes,
                    trashReclaimableBytes = derivedMedia.trashReclaimableBytes,
                    largestItems = largestItems,
                    totalFreedBytes = totalFreedBytes,
                    totalDeletedCount = totalDeletedCount,
                    expiredTrashCount = expiredTrashItems.size,
                    expiryDays = trashRetentionDays,
                    folderLabels = folderLabels,
                    onRenameFolder = { groupKey, newLabel ->
                        scope.launch { folderLabelStore.setLabel(groupKey, newLabel) }
                    },
                    onGroupModeChange = { groupMode = it; scope.launch { settingsStore.setGroupMode(it) } },
                    onSortChange = { sortOption = it; scope.launch { settingsStore.setSortOption(it) } },
                    sortAscending = sortAscending,
                    onSortDirectionChange = { sortAscending = it; scope.launch { settingsStore.setSortAscending(it) } },
                    onGroupClick = { group ->
                        // Reshuffled fresh on every entry rather than once and
                        // cached — see randomModeEnabledFlow's doc comment for
                        // why that's the deliberate tradeoff (ProgressStore's
                        // saved index is only meaningful within one shuffled
                        // session, not across re-entries).
                        selectedGroup = if (randomModeEnabled) {
                            // [Batch137] capped to randomCount (Settings > Random
                            // count) instead of always shuffling every item in
                            // the group — see SettingsStore.kt's doc comment.
                            group.copy(items = group.items.shuffled().take(randomCount))
                        } else {
                            group
                        }
                        // [Batch117] selectedGroupKey mirrors selectedGroup's
                        // key here — the one real navigation entry point — so
                        // the rotation-restore effect above has something to
                        // look up if the Activity gets recreated mid-review.
                        selectedGroupKey = group.key
                    },
                    onTrashClick = { showTrash = true },
                    onSettingsClick = { showSettings = true },
                    onRefresh = { refreshTrigger++ },
                    onCleanExpiredTrash = { performPermanentDeletion(expiredTrashItems) },
                    randomModeEnabled = randomModeEnabled,
                    onRandomModeToggle = { enabled ->
                        scope.launch { settingsStore.setRandomModeEnabled(enabled) }
                    },
                    cleanupGoalBytes = cleanupGoalBytes,
                    onCleanupGoalChange = { bytes ->
                        scope.launch { settingsStore.setCleanupGoalBytes(bytes) }
                    }
                )
            } }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )

        // [KOTAK HITAM] UI Dialog Pop-up pemicu informasi error koding
        if (activeCrashLog != null) {
            ReliefDialog(
                onDismissRequest = { activeCrashLog = null },
                title = { Text("Laporan Aplikasi Berhenti 🛠️") },
                text = {
                    Box(
                        modifier = Modifier
                            .heightIn(max = 350.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = activeCrashLog.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                },
                confirmButton = {
                    ReliefButton(onClick = { activeCrashLog = null }) {
                        Text("Mengerti")
                    }
                }
            )
        }
    }
}

@Composable
private fun PermissionScreen(
    permanentlyDenied: Boolean = false,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Bersihkan galeri Anda",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (permanentlyDenied) {
                "Akses foto ditolak. Aktifkan melalui Pengaturan sistem aplikasi ini untuk melanjutkan."
            } else {
                "Snaply memerlukan akses ke foto Anda agar dapat membantu menggeser dan merapikan galeri."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        GlassButton(
            text = if (permanentlyDenied) "Buka Pengaturan" else "Beri akses",
            modifier = Modifier.fillMaxWidth(),
            onClick = if (permanentlyDenied) onOpenSettings else onRequest
        )
    }
}

@Composable
private fun AppLockScreen(onUnlockClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(themedHeading("Snaply dikunci"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Konfirmasi kunci layar Anda untuk melanjutkan.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        GlassButton(
            text = "Buka kunci",
            modifier = Modifier.fillMaxWidth(),
            onClick = onUnlockClick
        )
    }
}
