package com.example.gallerycleaner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallerycleaner.ui.components.GlassCard
import com.example.gallerycleaner.ui.theme.DustyRoseDelete
import com.example.gallerycleaner.ui.theme.IndigoBg
import com.example.gallerycleaner.ui.theme.Neumorph
import com.example.gallerycleaner.ui.theme.OxbloodDelete
import com.example.gallerycleaner.ui.theme.Painted
import com.example.gallerycleaner.ui.theme.PeriwinkleKeep
import com.example.gallerycleaner.ui.theme.SageKeep
import com.example.gallerycleaner.ui.theme.CoralDelete
import com.example.gallerycleaner.ui.theme.MidnightGlass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableStateOf<SettingsSection?>(null) }

    val themeMode by settingsStore.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
    val appTheme by settingsStore.appThemeFlow.collectAsStateWithLifecycle(initialValue = AppTheme.SIGNATURE)
    val retentionDays by settingsStore.trashRetentionDaysFlow.collectAsStateWithLifecycle(
        initialValue = SettingsStore.DEFAULT_TRASH_RETENTION_DAYS
    )
    val reminderEnabled by settingsStore.cleaningReminderEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val inProgressReminderEnabled by settingsStore.inProgressReminderEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val hapticsEnabled by settingsStore.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val randomModeEnabled by settingsStore.randomModeEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val randomCount by settingsStore.randomCountFlow.collectAsStateWithLifecycle(initialValue = DEFAULT_RANDOM_COUNT)
    // [Batch132] initial=true, not false — matches the corrected default
    // in SettingsStore.kt (see its doc comment). Using false here would
    // flash an unchecked switch for one frame even for users who have
    // sound ON (the real, post-fix default).
    val videoSoundEnabled by settingsStore.videoSoundEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val shareTextEnabled by settingsStore.shareTextEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val animateButtonsEnabled by settingsStore.animateButtonsEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    // [Batch146] 4 toggle "Tampilan layar bersih-bersih" (default sama dgn SettingsStore)
    val showTopMediaStrip by settingsStore.showTopMediaStripFlow.collectAsStateWithLifecycle(initialValue = true)
    val showFileDetails by settingsStore.showFileDetailsFlow.collectAsStateWithLifecycle(initialValue = true)
    val showMoveFolders by settingsStore.showMoveFoldersFlow.collectAsStateWithLifecycle(initialValue = true)
    val proceedButtonOnTop by settingsStore.proceedButtonOnTopFlow.collectAsStateWithLifecycle(initialValue = false)
    val appLockEnabled by settingsStore.appLockEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val backupBeforeDeleteEnabled by settingsStore.backupBeforeDeleteEnabledFlow.collectAsStateWithLifecycle(initialValue = false)
    val isDeviceSecure = remember {
        (context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager)?.isDeviceSecure == true
    }

    // Batch145 (Notifications split): 2 toggle — bulanan (`monthly = true`,
    // cleaningReminderEnabledFlow) + sesi belum kelar (`monthly = false`) —
    // berbagi 1 launcher izin dan 1 worker (CleaningReminderWorker). Worker
    // dijadwalin kalau SALAH SATU nyala dan dibatalin cuma kalau KEDUANYA mati.
    // `pendingReminderMonthly` ngingat toggle mana yang minta izin (rememberSaveable
    // supaya selamat dari recreate activity pas dialog izin muncul).
    var pendingReminderMonthly by rememberSaveable { mutableStateOf<Boolean?>(null) }

    fun applyReminderToggle(monthly: Boolean, enabled: Boolean) {
        val monthlyAfter = if (monthly) enabled else reminderEnabled
        val inProgressAfter = if (monthly) inProgressReminderEnabled else enabled
        scope.launch {
            if (monthly) settingsStore.setCleaningReminderEnabled(enabled)
            else settingsStore.setInProgressReminderEnabled(enabled)
        }
        if (monthlyAfter || inProgressAfter) {
            CleaningReminderWorker.schedule(context)
        } else {
            CleaningReminderWorker.cancel(context)
        }
    }

    // Only reached on API 33+ when a toggle is turned on and permission
    // isn't already granted. On denial we deliberately do nothing — the
    // Flow-backed toggle state stays false since we never persisted true
    // in that branch, so the switch snaps back on its own.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val monthly = pendingReminderMonthly
        pendingReminderMonthly = null
        if (granted && monthly != null) applyReminderToggle(monthly, true)
    }

    fun onReminderToggle(monthly: Boolean, enabled: Boolean) {
        if (enabled) {
            val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            if (needsRuntimePermission) {
                pendingReminderMonthly = monthly
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                applyReminderToggle(monthly, true)
            }
        } else {
            applyReminderToggle(monthly, false)
        }
    }

    // Batch50: in-app update (UpdateChecker/ApkDownloader are Batch49).
    // One state machine drives both the Settings row subtitle and the
    // dialog below — Idle/UpToDate/Error are dismissible-by-tap-again,
    // Available/Downloading/ReadyToInstall keep the dialog open.
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }

    // Batch51 — installed version, read once via PackageManager (not
    // BuildConfig: buildConfig feature isn't enabled in app/build.gradle.kts,
    // and this avoids touching that protected file for this task).
    val currentVersionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (e: PackageManager.NameNotFoundException) {
            android.util.Log.w("SettingsScreen", "Kegagalan ditangani", e)
            "?"
        }
    }

    // Batch53 — runs once when Settings opens: if a previous session
    // downloaded an update but the person backed out before tapping
    // Install, the tag was already marked known (see onDownloadUpdate
    // below) and the file is still on disk. Without this check, tapping
    // "Check for update" here would just say "up to date" — this resumes
    // straight to ReadyToInstall instead, using the tag already recorded
    // at download time (see ApkDownloader.findDownloadedApk's doc comment).
    //
    // Batch60 — hardened: a leftover file here doesn't always mean the
    // install is still pending. launchInstall() below deletes the file
    // 5s after launching the system installer, but that cleanup is tied
    // to this screen's own coroutine scope — if the person leaves
    // Settings (or the app/process dies) in that 5s window, which is
    // completely normal right after tapping Install (the system
    // installer takes over the screen), the delete never runs. The file
    // then survives a REAL successful install forever, and every future
    // Settings visit was re-showing "Downloaded — tap to install." even
    // though the running app is already current — the "recall" bug.
    // Fix: compare the leftover file's own versionName (read from its
    // manifest, not trusted from network state) against what's actually
    // installed right now. If they match, the install already happened —
    // delete the stale copy instead of re-prompting.
    LaunchedEffect(Unit) {
        val existingFile = ApkDownloader.findDownloadedApk(context)
        val lastKnownTag = UpdateChecker.getLastKnownTag(context)
        if (existingFile != null && lastKnownTag != null) {
            val archiveVersion = context.packageManager
                .getPackageArchiveInfo(existingFile.path, 0)?.versionName
            if (archiveVersion != null && archiveVersion == currentVersionName) {
                if (!existingFile.delete()) android.util.Log.w("SettingsScreen", "Gagal menghapus APK")
            } else {
                updateState = UpdateUiState.ReadyToInstall(existingFile, lastKnownTag)
            }
        }
    }

    // Batch53 — shared by both install-trigger paths below (direct tap, and
    // the "granted install-source permission" resume path) so the delayed
    // cleanup isn't duplicated or, worse, forgotten on one of the two.
    fun launchInstall(file: File) {
        installDownloadedApk(context, file)
        // Delayed, not immediate: the system installer reads the file via
        // the FileProvider content:// URI shortly after the intent is
        // dispatched, not necessarily before this call returns — deleting
        // right away risked a race (installer opening a file that's
        // already gone). Once this fires, findDownloadedApk (on the next
        // Settings open) no longer finds it, so a real successful install
        // doesn't get re-prompted forever — the tradeoff is that if the
        // person cancels the system's own install confirmation after this
        // point, they'd need to tap "Check for update" again to re-fetch
        // it, which is minor next to the alternative (permanent re-prompt).
        //
        // Batch60: deliberately NOT `scope` (this screen's
        // rememberCoroutineScope) — tapping Install hands control to the
        // system installer, and the person backing out of Settings (or
        // the app going to background) in the next 5s is the normal case,
        // not an edge case. `scope` gets cancelled the moment this
        // Composable leaves composition, which was silently skipping this
        // delete and leaving the file on disk — the file+tag combo then
        // read as "still needs install" forever (see the resume-check
        // LaunchedEffect above), even after a real successful install.
        // A detached scope survives that navigation so the cleanup
        // actually runs.
        CoroutineScope(Dispatchers.IO).launch {
            delay(5000)
            if (!file.delete()) android.util.Log.w("SettingsScreen", "Gagal menghapus APK")
        }
    }

    // Returned from the "Allow from this source" system settings screen
    // (only reached on API26+ when the permission isn't granted yet) — if
    // the person granted it, retry the install immediately instead of
    // making them tap "Install" a second time.
    val installSourcePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val current = updateState
        if (current is UpdateUiState.ReadyToInstall &&
            context.packageManager.canRequestPackageInstalls()
        ) {
            launchInstall(current.file)
        }
    }

    fun onCheckForUpdate() {
        updateState = UpdateUiState.Checking
        scope.launch {
            updateState = when (val result = UpdateChecker.checkForUpdate(context)) {
                is UpdateChecker.CheckResult.UpToDate -> UpdateUiState.UpToDate
                is UpdateChecker.CheckResult.UpdateAvailable -> UpdateUiState.Available(result.info)
                is UpdateChecker.CheckResult.Error -> UpdateUiState.Error(result.message)
            }
        }
    }

    fun onDownloadUpdate(info: UpdateChecker.UpdateInfo) {
        scope.launch {
            updateState = UpdateUiState.Downloading(info, 0f)
            val result = ApkDownloader.download(
                context = context,
                url = info.apkDownloadUrl,
                fileName = info.apkFileName,
                expectedSizeBytes = info.apkSizeBytes
            ) { bytesRead, totalBytes ->
                // Written from Dispatchers.IO inside ApkDownloader — safe:
                // Compose's snapshot state system is thread-safe for
                // writes and schedules the recomposition on the main
                // thread itself, no manual withContext(Main) needed here.
                updateState = UpdateUiState.Downloading(
                    info,
                    if (totalBytes > 0) bytesRead.toFloat() / totalBytes else 0f
                )
            }
            updateState = when (result) {
                is ApkDownloader.DownloadResult.Success -> {
                    // Mark known now (on successful download, not on
                    // confirmed install) — see UpdateChecker's class doc
                    // for why. If the person backs out before tapping
                    // Install, leaving Settings resets this screen's local
                    // state — but the LaunchedEffect(Unit) above now
                    // catches that on the next open (Batch53) instead of
                    // this state being lost until the file is stumbled on
                    // some other way.
                    UpdateChecker.markTagAsKnown(context, info.tagName)
                    UpdateUiState.ReadyToInstall(result.file, info.tagName, info.shortSummary)
                }
                is ApkDownloader.DownloadResult.Error -> UpdateUiState.Error(result.message)
            }
        }
    }

    fun onInstallUpdate(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            installSourcePermissionLauncher.launch(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        } else {
            launchInstall(file)
        }
    }

    BackHandler(enabled = section != null) { section = null }

    Scaffold(
        // Transparent (Batch22) — see matching comment in HomeScreen.kt.
        // contentColor (Batch24 fix): M3 Scaffold derives its default
        // contentColor from containerColor via contentColorFor(); a
        // transparent container isn't a themed color so that lookup
        // returns Unspecified, which Text() resolves to hard-default
        // black instead of the theme's text color. Every Text()/label in
        // this screen without its own explicit color= (radio row labels,
        // color-style card titles, toggle titles) was rendering black on
        // the dark glass background. Set explicitly to onBackground.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(section?.titleRes ?: R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = { if (section == null) onBack() else section = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back_cd))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                )
            )
        }
    ) { padding ->
        val openSection = section
        if (openSection == null) {
            SettingsMenu(
                onSelect = { section = it },
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                when (openSection) {
                    SettingsSection.APPEARANCE -> {
                item {
                    // Batch26 — rearsitektur: 3-way RadioButton (Match system /
                    // Light / Dark, one-directional single-select) diganti 2
                    // toggle Switch "disama ratakan" ke pola Row+Switch yang
                    // sudah dipakai konsisten di semua section lain di layar
                    // ini (Backup/Notifications/Swiping/Feedback/Privacy di
                    // bawah) — sebelumnya Appearance adalah satu-satunya
                    // section berbentuk radio-list, bukan toggle, jadi terasa
                    // beda sendiri di tengah layar yang isinya toggle semua.
                    //
                    // "Match system" ON  -> ThemeMode.SYSTEM, brightness ikut
                    //   `isSystemInDarkTheme()` live (MainActivity sudah baca
                    //   ini persis sama seperti sebelumnya, lihat komentar di
                    //   Theme.kt). Toggle "Dark mode" di bawahnya jadi
                    //   read-only (enabled=false) tapi tetap mencerminkan
                    //   status sistem saat ini secara real-time — bukan
                    //   disembunyikan — supaya user tetap lihat "oh sekarang
                    //   lagi dark karena sistem", bukan tiba-tiba blank.
                    // "Match system" OFF -> resolve ke ThemeMode konkret
                    //   (DARK/LIGHT) berdasarkan status sistem SAAT toggle
                    //   dimatikan, supaya tidak ada lompatan visual mendadak
                    //   di momen switch-off; setelah itu user bebas atur
                    //   manual lewat toggle "Dark mode" di bawahnya.
                    val systemDark = isSystemInDarkTheme()
                    val matchSystem = themeMode == ThemeMode.SYSTEM
                    val resolvedDark = if (matchSystem) systemDark else themeMode == ThemeMode.DARK

                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(stringResource(R.string.settings_match_system_title), style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    stringResource(R.string.settings_match_system_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = matchSystem,
                                onCheckedChange = { on ->
                                    scope.launch {
                                        settingsStore.setThemeMode(
                                            if (on) ThemeMode.SYSTEM
                                            else if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
                                        )
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(stringResource(R.string.settings_dark_mode_title), style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (matchSystem) stringResource(R.string.settings_dark_mode_subtitle_system)
                                    else stringResource(R.string.settings_dark_mode_subtitle_off),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = resolvedDark,
                                enabled = !matchSystem,
                                onCheckedChange = { on ->
                                    scope.launch {
                                        settingsStore.setThemeMode(if (on) ThemeMode.DARK else ThemeMode.LIGHT)
                                    }
                                }
                            )
                        }
                    }
                }
                    }
                    SettingsSection.COLOR_STYLE -> {
                item {
                    Text(
                        stringResource(R.string.settings_color_style_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 0.dp, end = 4.dp, bottom = 8.dp)
                    )
                }
                item {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        THEME_STYLES.forEach { style ->
                            ThemeStyleCard(
                                style = style,
                                selected = appTheme == style.appTheme,
                                onClick = { scope.launch { settingsStore.setAppTheme(style.appTheme) } }
                            )
                        }
                    }
                }
                    }
                    SettingsSection.TRASH -> {
                item {
                    Text(
                        stringResource(R.string.settings_trash_retention_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsStore.RETENTION_OPTIONS.forEach { days ->
                            FilterChip(
                                selected = retentionDays == days,
                                onClick = { scope.launch { settingsStore.setTrashRetentionDays(days) } },
                                label = { Text(stringResource(R.string.settings_trash_retention_days, days)) }
                            )
                        }
                    }
                }
                    }
                    SettingsSection.BACKUP -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_backup_before_delete_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_backup_before_delete_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = backupBeforeDeleteEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setBackupBeforeDeleteEnabled(it) } }
                        )
                    }
                }
                    }
                    SettingsSection.NOTIFICATIONS -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_in_progress_reminder_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_in_progress_reminder_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = inProgressReminderEnabled,
                            onCheckedChange = { onReminderToggle(false, it) }
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_cleaning_reminders_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_cleaning_reminders_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = reminderEnabled, onCheckedChange = { onReminderToggle(true, it) })
                    }
                }
                    }
                    SettingsSection.SWIPING -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_random_mode_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_random_mode_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = randomModeEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setRandomModeEnabled(it) } }
                        )
                    }
                }
                item {
                    // [Batch137] Random count — Sponge parity (ROADMAP Fase E,
                    // "Cleaning Options"): a custom number instead of always
                    // shuffling every item in a group. Discrete +/- stepper
                    // (step 5) rather than a Slider — persists once per tap,
                    // same immediate-commit pattern as the switches on this
                    // screen, no drag-time DataStore write spam to worry about.
                    // Plain "−"/"+" glyphs, not new Icons — this project has 3x
                    // CI history of guessed-icon-name failures (Batch110/113/128),
                    // so a text glyph sidesteps that risk class entirely for a
                    // control this minor.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_random_count_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_random_count_subtitle, randomCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    settingsStore.setRandomCount(randomCount - RANDOM_COUNT_STEP)
                                }
                            },
                            enabled = randomModeEnabled && randomCount > MIN_RANDOM_COUNT
                        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                        Text(
                            "$randomCount",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    settingsStore.setRandomCount(randomCount + RANDOM_COUNT_STEP)
                                }
                            },
                            enabled = randomModeEnabled && randomCount < MAX_RANDOM_COUNT
                        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
                    }
                }
                    }
                    SettingsSection.CLEANING_OPTIONS -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_video_sound_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_video_sound_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = videoSoundEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setVideoSoundEnabled(it) } }
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_share_text_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_share_text_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = shareTextEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setShareTextEnabled(it) } }
                        )
                    }
                }
                item {
                    // [Batch138] Animate on buttons — 4th Fase E "Cleaning
                    // Options" item. Read/write here is identical shape to
                    // the 2 switches above; the actual animation lives in
                    // GlassButton.kt (this screen just flips the stored flag).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_animate_buttons_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_animate_buttons_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = animateButtonsEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setAnimateButtonsEnabled(it) } }
                        )
                    }
                }

                // [Batch146] "Personalize cleaning screen" (ROADMAP Fase E) —
                // 4 toggle dirujuk dari Sponge 2.6.1. Efek sebenarnya ada di
                // SwipeScreen.kt/SwipeScreenControls.kt; layar ini cuma nyimpen flag.
                    }
                    SettingsSection.CLEANING_SCREEN -> {
                item {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_top_strip_title),
                        subtitle = stringResource(R.string.settings_top_strip_subtitle),
                        checked = showTopMediaStrip,
                        onCheckedChange = { scope.launch { settingsStore.setShowTopMediaStrip(it) } }
                    )
                }
                item {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_file_details_title),
                        subtitle = stringResource(R.string.settings_file_details_subtitle),
                        checked = showFileDetails,
                        onCheckedChange = { scope.launch { settingsStore.setShowFileDetails(it) } }
                    )
                }
                item {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_move_folders_title),
                        subtitle = stringResource(R.string.settings_move_folders_subtitle),
                        checked = showMoveFolders,
                        onCheckedChange = { scope.launch { settingsStore.setShowMoveFolders(it) } }
                    )
                }
                item {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_proceed_top_title),
                        subtitle = stringResource(R.string.settings_proceed_top_subtitle),
                        checked = proceedButtonOnTop,
                        onCheckedChange = { scope.launch { settingsStore.setProceedButtonOnTop(it) } }
                    )
                }
                    }
                    SettingsSection.FEEDBACK -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_swipe_haptics_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stringResource(R.string.settings_swipe_haptics_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hapticsEnabled,
                            onCheckedChange = { scope.launch { settingsStore.setHapticFeedbackEnabled(it) } }
                        )
                    }
                }
                    }
                    SettingsSection.PRIVACY -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_app_lock_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (isDeviceSecure) {
                                    stringResource(R.string.settings_app_lock_subtitle_secure)
                                } else {
                                    stringResource(R.string.settings_app_lock_subtitle_insecure)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appLockEnabled,
                            enabled = isDeviceSecure,
                            onCheckedChange = { scope.launch { settingsStore.setAppLockEnabled(it) } }
                        )
                    }
                }
                    }
                    SettingsSection.ABOUT -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clickable(
                                enabled = updateState is UpdateUiState.Idle ||
                                    updateState is UpdateUiState.UpToDate ||
                                    updateState is UpdateUiState.Error
                            ) { onCheckForUpdate() },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.settings_check_update_title), style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(2.dp))
                            val subtitle = when (val current = updateState) {
                                UpdateUiState.Idle -> stringResource(R.string.settings_update_idle)
                                UpdateUiState.Checking -> stringResource(R.string.settings_update_checking)
                                UpdateUiState.UpToDate -> stringResource(R.string.settings_update_uptodate)
                                is UpdateUiState.Available -> stringResource(R.string.settings_update_available, current.info.tagName)
                                is UpdateUiState.Downloading -> stringResource(R.string.settings_update_downloading, (current.progress * 100).toInt())
                                is UpdateUiState.ReadyToInstall -> stringResource(R.string.settings_update_ready)
                                is UpdateUiState.Error -> stringResource(R.string.settings_update_error, current.message)
                            }
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (updateState is UpdateUiState.Error) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        when (updateState) {
                            UpdateUiState.Checking -> CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            is UpdateUiState.Downloading -> CircularProgressIndicator(
                                progress = { (updateState as UpdateUiState.Downloading).progress },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            else -> {}
                        }
                    }
                }
                    }
                }
            }
        }
    }

    // Dialog for Available/Downloading/ReadyToInstall — Idle/UpToDate/Error
    // stay inline in the row above, no dialog needed for those.
    val dialogState = updateState
    if (dialogState is UpdateUiState.Available ||
        dialogState is UpdateUiState.Downloading ||
        dialogState is UpdateUiState.ReadyToInstall
    ) {
        val isDownloading = dialogState is UpdateUiState.Downloading
        val newTagName = when (dialogState) {
            is UpdateUiState.Available -> dialogState.info.tagName
            is UpdateUiState.Downloading -> dialogState.info.tagName
            is UpdateUiState.ReadyToInstall -> dialogState.tagName
            else -> ""
        }
        val releaseName = when (dialogState) {
            is UpdateUiState.Available -> dialogState.info.releaseName
            is UpdateUiState.Downloading -> dialogState.info.releaseName
            is UpdateUiState.ReadyToInstall -> dialogState.tagName
            else -> ""
        }
        AlertDialog(
            onDismissRequest = { if (!isDownloading) updateState = UpdateUiState.Idle },
            properties = DialogProperties(
                dismissOnBackPress = !isDownloading,
                dismissOnClickOutside = !isDownloading
            ),
            title = { Text(releaseName) },
            text = {
                Column {
                    // Batch51 — installed vs incoming version, shown across
                    // all three dialog states (Available/Downloading/
                    // ReadyToInstall) so it stays visible through the flow.
                    Text(
                        stringResource(R.string.settings_update_dialog_version_line, currentVersionName, newTagName),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    // Batch75 — "what's new" summary now persists across the
                    // whole in-app update flow (Available -> Downloading ->
                    // ReadyToInstall), not just the initial prompt, so the
                    // person always sees it directly here instead of needing
                    // to check anywhere else for what changed.
                    val summaryText = when (dialogState) {
                        is UpdateUiState.Available -> dialogState.info.shortSummary
                        is UpdateUiState.Downloading -> dialogState.info.shortSummary
                        is UpdateUiState.ReadyToInstall -> dialogState.shortSummary
                        else -> null
                    }
                    if (summaryText != null) {
                        Text(summaryText, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                    }
                    when (dialogState) {
                        is UpdateUiState.Available -> {}
                        is UpdateUiState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { dialogState.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.settings_update_dialog_downloading_progress, (dialogState.progress * 100).toInt()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is UpdateUiState.ReadyToInstall -> {
                            Text(
                                stringResource(R.string.settings_update_dialog_ready_body),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        else -> {}
                    }
                }
            },
            confirmButton = {
                when (dialogState) {
                    is UpdateUiState.Available -> TextButton(
                        onClick = { onDownloadUpdate(dialogState.info) }
                    ) { Text(stringResource(R.string.settings_update_dialog_download_btn)) }
                    is UpdateUiState.ReadyToInstall -> TextButton(
                        onClick = { onInstallUpdate(dialogState.file) }
                    ) { Text(stringResource(R.string.settings_update_dialog_install_btn)) }
                    else -> {}
                }
            },
            dismissButton = {
                if (!isDownloading) {
                    TextButton(onClick = { updateState = UpdateUiState.Idle }) { Text(stringResource(R.string.settings_update_dialog_cancel_btn)) }
                }
            }
        )
    }
}

/** Batch50 — one state machine drives the "Check for update" row and its
 *  dialog together (see call-site in [SettingsScreen]). */
private sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data object UpToDate : UpdateUiState()
    data class Available(val info: UpdateChecker.UpdateInfo) : UpdateUiState()
    data class Downloading(val info: UpdateChecker.UpdateInfo, val progress: Float) : UpdateUiState()
    data class ReadyToInstall(val file: File, val tagName: String, val shortSummary: String? = null) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

/** Batch50 — hands the downloaded APK (app-specific external storage, see
 *  ApkDownloader.kt) to the system installer via a FileProvider content://
 *  URI, since a plain file:// Intent data throws FileUriExposedException
 *  on API24+ and installers can't read an app-private path directly. */
private fun installDownloadedApk(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

/** Satu ubin menu per bagian; tiap bagian dibuka di layar penuh sendiri. */
private enum class SettingsSection(@StringRes val titleRes: Int, val icon: ImageVector) {
    APPEARANCE(R.string.settings_section_appearance, Icons.Filled.Brightness6),
    COLOR_STYLE(R.string.settings_section_color_style, Icons.Filled.Palette),
    TRASH(R.string.settings_section_trash, Icons.Filled.Delete),
    BACKUP(R.string.settings_section_backup, Icons.Filled.Backup),
    NOTIFICATIONS(R.string.settings_section_notifications, Icons.Filled.Notifications),
    SWIPING(R.string.settings_section_swiping, Icons.Filled.Swipe),
    CLEANING_OPTIONS(R.string.settings_section_cleaning_options, Icons.Filled.CleaningServices),
    CLEANING_SCREEN(R.string.settings_section_cleaning_screen, Icons.Filled.ViewAgenda),
    FEEDBACK(R.string.settings_section_feedback, Icons.Filled.Vibration),
    PRIVACY(R.string.settings_section_privacy, Icons.Filled.Lock),
    ABOUT(R.string.settings_section_about, Icons.Filled.Info),
}

@Composable
private fun SettingsMenu(onSelect: (SettingsSection) -> Unit, modifier: Modifier = Modifier) {
    // Gulir hanya terpakai bila skala huruf besar membuat ubin tidak muat.
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsSection.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { item ->
                    GlassCard(
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 112.dp),
                        onClick = { onSelect(item) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

/** Describes one selectable color style for the swatch card below. The two
 *  swatch colors shown are each style's actual Keep/Delete accents (dark
 *  variant) — previewing the real palette rather than a generic labeled
 *  list is what makes the picker itself feel considered rather than a
 *  bare settings toggle. */
private class ThemeStyle(
    val appTheme: AppTheme,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    val previewBg: Color,
    val swatchKeep: Color,
    val swatchDelete: Color
)

private val THEME_STYLES = listOf(
    ThemeStyle(
        appTheme = AppTheme.SIGNATURE,
        labelRes = R.string.settings_theme_signature_label,
        descriptionRes = R.string.settings_theme_signature_desc,
        previewBg = MidnightGlass.NavyCore,
        swatchKeep = SageKeep,
        swatchDelete = CoralDelete
    ),
    ThemeStyle(
        appTheme = AppTheme.AMBER_RESERVE,
        labelRes = R.string.settings_theme_amber_reserve_label,
        // Batch36 redesign: was "Espresso skeuomorphism-lite — raised
        // brass-bevel panels, not glass." (Batch27/28) — now pure Soft UI.
        descriptionRes = R.string.settings_theme_amber_reserve_desc,
        previewBg = Neumorph.DeepNavy,
        swatchKeep = Neumorph.ClassicBrass,
        swatchDelete = OxbloodDelete
    ),
    ThemeStyle(
        appTheme = AppTheme.INDIGO_NOIR,
        labelRes = R.string.settings_theme_indigo_noir_label,
        descriptionRes = R.string.settings_theme_indigo_noir_desc,
        previewBg = IndigoBg,
        swatchKeep = PeriwinkleKeep,
        swatchDelete = DustyRoseDelete
    ),
    // Batch119: 4th color style — Material 3 foundation, calm moss/
    // terracotta accents, painted/watercolor material language. See
    // MaterialStyle.PAINTED + PaintedTokens.kt for the full palette.
    ThemeStyle(
        appTheme = AppTheme.SAGE_WASH,
        labelRes = R.string.settings_theme_sage_wash_label,
        descriptionRes = R.string.settings_theme_sage_wash_desc,
        previewBg = Painted.Bg,
        swatchKeep = Painted.Moss,
        swatchDelete = Painted.Terracotta
    )
)

@Composable
private fun ThemeStyleCard(style: ThemeStyle, selected: Boolean, onClick: () -> Unit) {
    // Theme-agnostic by design: this card is used to pick between Signature
    // (Midnight-Blue Glassmorphism), Amber Reserve, Indigo Noir, and — as
    // of Batch119 — Sage Wash, so it stays plain M3 (colorScheme-driven)
    // rather than any one theme's own components — using GlassCard here
    // would look wrong once any non-Signature style is selected. Manual
    // clip+background+border Row, same technique kept since before
    // Batch10's short-lived Tactile/Glass migration.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Small preview swatch: the style's actual background with its two
        // accent dots overlapping on top — a miniature of what the app will
        // actually look like, not just a color name.
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(style.previewBg)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .clip(CircleShape)
                    .background(style.swatchKeep)
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .clip(CircleShape)
                    .background(style.swatchDelete)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(style.labelRes), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(style.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.settings_theme_selected_cd),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** [Batch146] Baris judul + subtitle + Switch, bentuknya identik dengan 3
 *  baris "Opsi Bersih-bersih" di atas (Batch129/131/138) — dipakai cuma buat
 *  4 toggle "Tampilan layar bersih-bersih" baru supaya nggak nyalin blok yang
 *  sama 4x. Baris lama sengaja nggak disentuh (NO STRUCTURAL REWRITE). */
@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
