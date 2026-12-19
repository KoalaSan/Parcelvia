package com.koalasan.parcelvia.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.datastore.*
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.Direction
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.data.Repository
import com.koalasan.parcelvia.providers.Carriers
import com.koalasan.parcelvia.BuildConfig
import com.koalasan.parcelvia.sync.Notifications
import com.koalasan.parcelvia.sync.SyncScheduler
import com.koalasan.parcelvia.update.ReleaseInfo
import com.koalasan.parcelvia.update.UpdateChecker
import kotlinx.coroutines.launch

sealed interface Screen {
    data class Tab(val index: Int) : Screen
    data class Detail(val id: Long) : Screen
    data class Edit(val id: Long?, val prefillNumber: String = "") : Screen
    data class Import(val initialText: String = "") : Screen
    data class Map(val id: Long) : Screen
}

class AppState(val repo: Repository, val settingsStore: SettingsStore) {
    var screen by mutableStateOf<Screen>(Screen.Tab(0))
    var snackbar by mutableStateOf<String?>(null)
    var undoAction by mutableStateOf<(() -> Unit)?>(null)
    var checkUpdatesSignal by mutableStateOf(0)
}

@Composable
fun ParcelviaApp(initialImportText: String? = null, initialParcelId: Long? = null,
    initialShortcut: String? = null) {
    val context = LocalContext.current
    val state = remember { AppState(Repository(context.applicationContext), SettingsStore(context.applicationContext)) }
    val settings by state.settingsStore.settings.collectAsState(initial = null)
    val parcels by state.repo.parcels.collectAsState(initial = null)
    val labels by state.repo.labels.collectAsState(initial = emptyList())
    val apiKeys by state.settingsStore.apiKeys.collectAsState(initial = emptyMap())
    val snackbarHost = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        when {
            initialParcelId != null -> state.screen = Screen.Detail(initialParcelId)
            !initialImportText.isNullOrBlank() -> state.screen = Screen.Import(initialImportText)
            initialShortcut == "add" -> state.screen = Screen.Edit(null)
            initialShortcut == "import" -> state.screen = Screen.Import()
            initialShortcut == "search" -> state.screen = Screen.Tab(1)
        }
    }
    val undoLabel = stringResource(R.string.action_undo)
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { message ->
            val undo = state.undoAction
            val result = if (undo != null) {
                snackbarHost.showSnackbar(message, actionLabel = undoLabel,
                    duration = SnackbarDuration.Long)
            } else snackbarHost.showSnackbar(message)
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
            state.snackbar = null; state.undoAction = null
        }
    }
    val currentSettings = settings
    LaunchedEffect(currentSettings?.refreshHours) {
        currentSettings?.let { SyncScheduler.schedule(context, it.refreshHours) }
    }
    LaunchedEffect(currentSettings?.autoBackup) {
        if (currentSettings?.autoBackup == true) {
            runCatching { state.repo.writeAutoBackup() }
        }
    }
    var updateInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    val upToDateMsg = stringResource(R.string.update_up_to_date)
    LaunchedEffect(currentSettings?.autoUpdateCheck) {
        if (currentSettings?.autoUpdateCheck == true) {
            val info = UpdateChecker.check(BuildConfig.VERSION_CODE)
            if (info != null) {
                updateInfo = info
                if (currentSettings.notifUpdates && currentSettings.notifications) {
                    Notifications.notifyUpdateAvailable(context, info.tag)
                }
            }
        }
    }
    LaunchedEffect(state.checkUpdatesSignal) {
        if (state.checkUpdatesSignal > 0) {
            val info = UpdateChecker.check(BuildConfig.VERSION_CODE)
            if (info != null) updateInfo = info else state.snackbar = upToDateMsg
        }
    }

    ParcelviaTheme(currentSettings ?: Settings()) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                currentSettings == null || parcels == null -> SkeletonList()
                !currentSettings.onboarded && state.screen is Screen.Tab ->
                    Onboarding(state, currentSettings)
                else -> {
                    val tab = (state.screen as? Screen.Tab)?.index ?: 0
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHost) },
                        bottomBar = {
                            if (state.screen is Screen.Tab) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                                val items = listOf(
                                    Triple(PIcons.Home, R.string.nav_home, 0),
                                    Triple(PIcons.Parcel, R.string.nav_parcels, 1),
                                    Triple(PIcons.Calendar, R.string.nav_calendar, 2),
                                    Triple(PIcons.Sliders, R.string.nav_settings, 3),
                                )
                                items.forEach { (icon, label, index) ->
                                    NavigationBarItem(
                                        selected = tab == index,
                                        onClick = { state.screen = Screen.Tab(index) },
                                        icon = { Icon(icon, contentDescription = stringResource(label),
                                            modifier = Modifier.size(24.dp)) },
                                        label = { Text(stringResource(label)) })
                                }
                            }
                        },
                        floatingActionButton = {
                            if (state.screen is Screen.Tab && tab != 3) AddFab(state)
                        },
                    ) { padding ->
                        Box(Modifier.padding(padding)) {
                            when (val screen = state.screen) {
                                is Screen.Tab -> when (screen.index) {
                                    0 -> HomeScreen(state, parcels!!, currentSettings)
                                    1 -> ParcelsScreen(state, parcels!!, labels.map { it.name }, currentSettings)
                                    2 -> CalendarScreen(state, parcels!!, currentSettings)
                                    else -> SettingsScreen(state, currentSettings, apiKeys)
                                }
                                is Screen.Detail -> DetailScreen(state, screen.id, apiKeys)
                                is Screen.Edit -> EditScreen(state, screen.id, screen.prefillNumber)
                                is Screen.Import -> ImportScreen(state, screen.initialText)
                                is Screen.Map -> MapScreen(state, screen.id)
                            }
                        }
                    }
                }
            }
        }
    }
    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) updateInfo = null },
            title = { Text(stringResource(R.string.update_available_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(info.name, fontWeight = FontWeight.Bold)
                    Text(info.notes.ifBlank { stringResource(R.string.update_no_notes) },
                        style = MaterialTheme.typography.bodyMedium)
                    downloadProgress?.let { progress ->
                        LinearProgressIndicator(progress = { progress },
                            modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.update_downloading, (progress * 100).toInt()))
                    }
                    if (!UpdateChecker.canInstall(context)) {
                        Text(stringResource(R.string.update_unknown_sources),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!UpdateChecker.canInstall(context)) {
                        context.startActivity(UpdateChecker.unknownSourcesIntent(context))
                    } else {
                        scope.launch {
                            downloadProgress = 0f
                            val file = UpdateChecker.download(context, info) { downloadProgress = it }
                            downloadProgress = null
                            if (file != null) {
                                UpdateChecker.install(context, file)
                                updateInfo = null
                            } else state.snackbar = upToDateMsg
                        }
                    }
                }, enabled = downloadProgress == null) {
                    Text(stringResource(R.string.update_now))
                }
            },
            dismissButton = {
                TextButton(onClick = { updateInfo = null },
                    enabled = downloadProgress == null) {
                    Text(stringResource(R.string.update_later))
                }
            },
        )
    }
    BackHandler(state.screen !is Screen.Tab) { state.screen = Screen.Tab(0) }
}

@Composable
private fun AddFab(state: AppState) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scanFailed = stringResource(R.string.scan_unavailable)
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (expanded) {
            SmallFloatingActionButton(onClick = {
                expanded = false
                // Scanner interface: delegate to a system barcode app when present;
                // CameraX+ML Kit is deliberately not bundled in v0.1 (see docs).
                val intent = Intent("com.google.zxing.client.android.SCAN")
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else state.snackbar = scanFailed
            }) { Icon(PIcons.Scan, contentDescription = stringResource(R.string.scan)) }
            SmallFloatingActionButton(onClick = { expanded = false; state.screen = Screen.Import() }) {
                Icon(PIcons.Paste, contentDescription = stringResource(R.string.import_text))
            }
            SmallFloatingActionButton(onClick = { expanded = false; state.screen = Screen.Edit(null) }) {
                Icon(PIcons.Edit, contentDescription = stringResource(R.string.add_parcel))
            }
        }
        FloatingActionButton(onClick = { expanded = !expanded },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary) {
            Icon(if (expanded) PIcons.Close else PIcons.Add,
                contentDescription = stringResource(R.string.add_parcel))
        }
    }
}

@Composable
private fun Onboarding(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Box(Modifier.size(88.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(PIcons.Parcel, contentDescription = null, Modifier.size(46.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.onboarding_body))
        }
        item { LanguagePicker(state, settings) }
        item { ThemePicker(state, settings) }
        item { FrequencyPicker(state, settings) }
        item {
            Text(stringResource(R.string.notif_permission_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_notifications), Modifier.weight(1f))
                Switch(checked = settings.notifications, onCheckedChange = { v ->
                    scope.launch { state.settingsStore.update({ it.copy(notifications = v) }, settings) }
                    if (v && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                })
            }
        }
        item {
            Button(onClick = {
                scope.launch { state.settingsStore.update({ it.copy(onboarded = true) }, settings) }
            }, Modifier.fillMaxWidth().height(54.dp)) { Text(stringResource(R.string.onboarding_start)) }
            OutlinedButton(onClick = {
                scope.launch { state.settingsStore.update({ it.copy(onboarded = true) }, settings) }
                state.screen = Screen.Import()
            }, Modifier.fillMaxWidth().height(54.dp)) { Text(stringResource(R.string.onboarding_import)) }
        }
    }
}

@Composable
fun LanguagePicker(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope(); val context = LocalContext.current
    Column {
        Text(stringResource(R.string.settings_language), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(LanguageMode.SYSTEM to R.string.language_system,
                LanguageMode.ES to R.string.language_es, LanguageMode.EN to R.string.language_en)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.language == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(language = mode) }, settings) }
                    context.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
                        .edit().putString("language", mode.name).apply()
                    (context as? android.app.Activity)?.recreate()
                }, label = { Text(stringResource(label)) })
            }
        }
    }
}

@Composable
fun ThemePicker(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    Column {
        Text(stringResource(R.string.settings_theme), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark, ThemeMode.AMOLED to R.string.theme_amoled)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.theme == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(theme = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
        }
    }
}

@Composable
fun FrequencyPicker(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    Column {
        Text(stringResource(R.string.settings_frequency), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(0, 1, 3, 6, 12, 24)) { hours ->
                FilterChip(selected = settings.refreshHours == hours, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(refreshHours = hours) }, settings) }
                }, label = {
                    Text(if (hours == 0) stringResource(R.string.freq_manual)
                    else stringResource(R.string.freq_hours, hours))
                })
            }
        }
    }
}

@Composable
private fun HomeScreen(state: AppState, parcels: List<ParcelEntity>, settings: Settings) {
    val active = parcels.filter { !it.archived }
    val hour = remember { java.time.LocalTime.now().hour }
    val greetingRes = when (Personal.greeting(hour)) {
        Greeting.MORNING -> R.string.greeting_morning
        Greeting.AFTERNOON -> R.string.greeting_afternoon
        Greeting.EVENING -> R.string.greeting_evening
        Greeting.NIGHT -> R.string.greeting_night
    }
    val outCount = active.count {
        ParcelStatus.from(it.status) in listOf(ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.AVAILABLE_PICKUP) }
    val issueCount = active.count { ParcelStatus.from(it.status).isIssue }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(
            if (settings.density == DensityMode.COMPACT) 6.dp else 10.dp)) {
        item {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(settings.profileName.ifBlank { "Koala" }, settings.avatarColor, 52)
                Column {
                    Text(
                        if (settings.profileName.isBlank()) stringResource(greetingRes)
                        else stringResource(R.string.greeting_name, stringResource(greetingRes), settings.profileName),
                        style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.home_summary, outCount,
                        active.count { !ParcelStatus.from(it.status).isFinal }, issueCount),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium)
                    if (settings.city.isNotBlank()) {
                        Text(settings.city, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (active.isEmpty()) {
            item { EmptyState(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) }
        } else {
            val hidden = Personal.parseHidden(settings.homeHidden)
            Personal.parseOrder(settings.homeOrder).filter { it !in hidden }.forEach { section ->
                when (section) {
                    HomeSection.STATS -> item(key = "stats") {
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Stat(stringResource(R.string.stats_active), active.count { !ParcelStatus.from(it.status).isFinal })
                                Stat(stringResource(R.string.stats_delivered), parcels.count { ParcelStatus.from(it.status) == ParcelStatus.DELIVERED })
                                Stat(stringResource(R.string.stats_total), parcels.size)
                            }
                            val delivered = parcels.filter { ParcelStatus.from(it.status) == ParcelStatus.DELIVERED }
                            val nowMs = System.currentTimeMillis()
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(R.string.stats_month,
                                    Personal.deliveredThisMonth(delivered.map { it.updatedAt }, nowMs)),
                                    style = MaterialTheme.typography.bodyMedium)
                                Personal.averageDeliveryDays(delivered.map { it.createdAt to it.updatedAt })?.let {
                                    Text(stringResource(R.string.stats_avg_days, it),
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                                Personal.mostUsedCarrier(parcels.map { it.carrierId })?.let {
                                    Text(stringResource(R.string.stats_top_carrier, Carriers.byId(it).name),
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(stringResource(R.string.stats_week,
                                    Personal.deliveriesLast7Days(delivered.map { it.updatedAt }, nowMs)),
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    HomeSection.OUT -> homeSection(this, state, settings, R.string.home_out_for_delivery, active.filter {
                        ParcelStatus.from(it.status) in listOf(ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.AVAILABLE_PICKUP) })
                    HomeSection.UPCOMING -> homeSection(this, state, settings, R.string.home_upcoming,
                        active.filter { it.estimatedDelivery != null && !ParcelStatus.from(it.status).isFinal }
                            .sortedBy { it.estimatedDelivery }.take(5))
                    HomeSection.ISSUES -> homeSection(this, state, settings, R.string.home_issues,
                        active.filter { ParcelStatus.from(it.status).isIssue })
                    HomeSection.TRANSIT -> homeSection(this, state, settings, R.string.home_in_transit, active.filter {
                        ParcelStatus.from(it.status) in listOf(ParcelStatus.IN_TRANSIT, ParcelStatus.CUSTOMS,
                            ParcelStatus.DISTRIBUTION, ParcelStatus.PICKED_UP) })
                    HomeSection.RECENT -> homeSection(this, state, settings, R.string.home_recent,
                        active.sortedByDescending { it.updatedAt }.take(5))
                }
            }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun quickHandler(state: AppState, parcel: ParcelEntity): (String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val archivedMsg = stringResource(R.string.quick_archived)
    val deliveredMsg = stringResource(R.string.quick_delivered)
    return { action ->
        when (action) {
            "open" -> Carriers.byId(parcel.carrierId).trackingUrl(parcel.trackingNumber)?.let { url ->
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
            "delivered" -> scope.launch {
                state.repo.setManualStatus(parcel, ParcelStatus.DELIVERED)
                state.snackbar = deliveredMsg
            }
            "archive" -> scope.launch {
                state.repo.save(parcel.copy(archived = true), isNew = false)
                state.undoAction = {
                    scope.launch { state.repo.save(parcel.copy(archived = false), isNew = false) }
                }
                state.snackbar = archivedMsg
            }
        }
    }
}

@Composable
private fun ParcelsScreen(state: AppState, parcels: List<ParcelEntity>, labelNames: List<String>, settings: Settings) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var labelFilter by remember { mutableStateOf<String?>(null) }
    var carrierFilter by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val scope = rememberCoroutineScope()
    val archivedMsg = stringResource(R.string.quick_archived)
    val deletedMsg = stringResource(R.string.quick_deleted)
    val filtered = parcels.filter { parcel ->
        val matchesFilter = when (filter) {
            1 -> !parcel.archived && Direction.from(parcel.direction) == Direction.INCOMING
            2 -> !parcel.archived && Direction.from(parcel.direction) == Direction.SENT
            3 -> !parcel.archived && Direction.from(parcel.direction) == Direction.RETURN
            4 -> !parcel.archived && parcel.favorite
            5 -> parcel.archived
            6 -> !parcel.archived && ParcelStatus.from(parcel.status).isIssue
            else -> !parcel.archived
        }
        val q = query.trim().lowercase()
        val matchesQuery = q.isEmpty() || parcel.name.lowercase().contains(q) ||
            parcel.trackingNumber.lowercase().contains(q) ||
            parcel.notes.lowercase().contains(q) ||
            parcel.labelList.any { it.lowercase().contains(q) } ||
            Carriers.byId(parcel.carrierId).name.lowercase().contains(q)
        val matchesLabel = labelFilter == null || parcel.labelList.contains(labelFilter)
        val matchesCarrier = carrierFilter == null || parcel.carrierId == carrierFilter
        matchesFilter && matchesQuery && matchesLabel && matchesCarrier
    }.let { list ->
        when (settings.sortMode) {
            SortMode.RECENT -> list.sortedByDescending { it.updatedAt }
            SortMode.ETA -> list.sortedBy { it.estimatedDelivery ?: Long.MAX_VALUE }
            SortMode.NAME -> list.sortedBy { it.name.lowercase() }
            SortMode.CARRIER -> list.sortedBy { Carriers.byId(it.carrierId).name }
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(PIcons.Search, contentDescription = null) }, singleLine = true)
        LazyRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(R.string.filter_all, R.string.filter_incoming, R.string.filter_sent,
                R.string.filter_returns, R.string.filter_favorites, R.string.filter_archived,
                R.string.filter_issues)
            items(filters.withIndex().toList()) { (index, label) ->
                FilterChip(selected = filter == index, onClick = { filter = index },
                    label = { Text(stringResource(label)) })
            }
        }
        LazyRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sortOptions = listOf(SortMode.RECENT to R.string.sort_recent, SortMode.ETA to R.string.sort_eta,
                SortMode.NAME to R.string.sort_name, SortMode.CARRIER to R.string.sort_carrier)
            items(sortOptions) { (mode, label) ->
                FilterChip(selected = settings.sortMode == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(sortMode = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
            item {
                FilterChip(selected = settings.gridView, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(gridView = !it.gridView) }, settings) }
                }, label = { Text(stringResource(R.string.view_grid)) })
            }
            item {
                FilterChip(selected = settings.groupByStatus, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(groupByStatus = !it.groupByStatus) }, settings) }
                }, label = { Text(stringResource(R.string.view_group)) })
            }
            item {
                FilterChip(selected = selectionMode, onClick = {
                    selectionMode = !selectionMode; selected = emptySet()
                }, label = { Text(stringResource(R.string.selection_mode)) })
            }
        }
        val carrierIds = parcels.map { it.carrierId }.distinct()
        if (carrierIds.size > 1) {
            LazyRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(carrierIds) { carrierId ->
                    FilterChip(selected = carrierFilter == carrierId,
                        onClick = { carrierFilter = if (carrierFilter == carrierId) null else carrierId },
                        label = { Text(Carriers.byId(carrierId).name) })
                }
            }
        }
        if (labelNames.isNotEmpty()) {
            LazyRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(labelNames) { label ->
                    FilterChip(selected = labelFilter == label,
                        onClick = { labelFilter = if (labelFilter == label) null else label },
                        label = { Text(label) })
                }
            }
        }
        if (selectionMode && selected.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chosen = parcels.filter { it.id in selected }
                OutlinedButton(onClick = {
                    scope.launch {
                        chosen.forEach { state.repo.save(it.copy(archived = true), isNew = false) }
                        state.undoAction = { scope.launch {
                            chosen.forEach { state.repo.save(it.copy(archived = false), isNew = false) } } }
                        state.snackbar = archivedMsg
                        selected = emptySet(); selectionMode = false
                    }
                }) { Text(stringResource(R.string.action_archive)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        chosen.forEach { state.repo.delete(it) }
                        state.snackbar = deletedMsg
                        selected = emptySet(); selectionMode = false
                    }
                }) { Text(stringResource(R.string.action_delete)) }
            }
        }
        if (filtered.isEmpty()) {
            EmptyState(stringResource(R.string.nav_parcels), stringResource(R.string.parcels_empty))
        } else if (settings.gridView) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                gridItems(filtered, key = { it.id }) { parcel ->
                    ParcelCard(parcel, settings, quickHandler(state, parcel)) {
                        if (selectionMode) {
                            selected = if (parcel.id in selected) selected - parcel.id else selected + parcel.id
                        } else state.screen = Screen.Detail(parcel.id)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (settings.groupByStatus) {
                    filtered.groupBy { ParcelStatus.from(it.status) }.forEach { (status, list) ->
                        item(key = "group-${status.name}") {
                            SectionTitle(stringResource(statusLabelRes(status)))
                        }
                        items(list, key = { it.id }) { parcel ->
                            ParcelRow(state, parcel, settings, selectionMode, parcel.id in selected) {
                                if (selectionMode) {
                                    selected = if (parcel.id in selected) selected - parcel.id else selected + parcel.id
                                } else state.screen = Screen.Detail(parcel.id)
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { parcel ->
                        ParcelRow(state, parcel, settings, selectionMode, parcel.id in selected) {
                            if (selectionMode) {
                                selected = if (parcel.id in selected) selected - parcel.id else selected + parcel.id
                            } else state.screen = Screen.Detail(parcel.id)
                        }
                    }
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
private fun ParcelRow(state: AppState, parcel: ParcelEntity, settings: Settings,
    selectionMode: Boolean, isSelected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (selectionMode) {
            Checkbox(checked = isSelected, onCheckedChange = { onClick() })
        }
        Box(Modifier.weight(1f)) {
            ParcelCard(parcel, settings, quickHandler(state, parcel), onClick)
        }
    }
}

@Composable
private fun CalendarScreen(state: AppState, parcels: List<ParcelEntity>, settings: Settings) {
    val active = parcels.filter { !it.archived && !ParcelStatus.from(it.status).isFinal }
    val now = System.currentTimeMillis()
    val withDate = active.filter { it.estimatedDelivery != null }.sortedBy { it.estimatedDelivery }
    val overdue = withDate.filter { it.estimatedDelivery!! < now - 86_400_000L }
    val upcoming = withDate - overdue.toSet()
    val noDate = active.filter { it.estimatedDelivery == null }
    val reminders = Personal.parseReminders(settings.reminders)
    val reminderParcels = parcels.filter { it.id in reminders.keys && !it.archived }
    val today = remember { java.time.LocalDate.now() }
    var selectedDay by remember { mutableStateOf(today) }
    val etaDays = remember(withDate) {
        withDate.map {
            java.time.Instant.ofEpochMilli(it.estimatedDelivery!!)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        }.toSet()
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.nav_calendar), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.estimated_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            // Mes actual con punto en días con entrega estimada.
            val first = today.withDayOfMonth(1)
            val daysInMonth = today.lengthOfMonth()
            val leadingBlanks = first.dayOfWeek.value - 1
            Column {
                Text(formatDate(today.atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli()),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val cells = (List(leadingBlanks) { null } + (1..daysInMonth).map { first.withDayOfMonth(it) })
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                if (day != null) {
                                    val isSelected = day == selectedDay
                                    Surface(
                                        shape = androidx.compose.foundation.shape.CircleShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else androidx.compose.ui.graphics.Color.Transparent,
                                        modifier = Modifier.size(38.dp),
                                        onClick = { selectedDay = day }) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center) {
                                            Text(day.dayOfMonth.toString(),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.bodyMedium)
                                            if (day in etaDays) {
                                                Box(Modifier.size(5.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(if (isSelected)
                                                        MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.primary))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val dayParcels = withDate.filter {
            java.time.Instant.ofEpochMilli(it.estimatedDelivery!!)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate() == selectedDay
        }
        if (dayParcels.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_day, formatDate(
                selectedDay.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()))) }
            items(dayParcels, key = { "day-${it.id}" }) {
                ParcelCard(it, settings, quickHandler(state, it)) { state.screen = Screen.Detail(it.id) }
            }
        }
        if (reminderParcels.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_reminders)) }
            items(reminderParcels, key = { "rem-${it.id}" }) { parcel ->
                Column {
                    Text(stringResource(R.string.reminder_on, formatDate(
                        java.time.LocalDate.ofEpochDay(reminders[parcel.id] ?: 0)
                            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary)
                    ParcelCard(parcel, settings, quickHandler(state, parcel)) {
                        state.screen = Screen.Detail(parcel.id) }
                }
            }
        }
        if (active.isEmpty()) item {
            EmptyState(stringResource(R.string.nav_calendar), stringResource(R.string.calendar_empty))
        }
        if (overdue.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_overdue)) }
            items(overdue, key = { "o-${it.id}" }) {
                ParcelCard(it, settings, quickHandler(state, it)) { state.screen = Screen.Detail(it.id) } }
        }
        upcoming.groupBy { formatDate(it.estimatedDelivery!!) }.forEach { (day, list) ->
            item { SectionTitle(day) }
            items(list, key = { "u-${it.id}" }) {
                ParcelCard(it, settings, quickHandler(state, it)) { state.screen = Screen.Detail(it.id) } }
        }
        if (noDate.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_no_date)) }
            items(noDate, key = { "n-${it.id}" }) {
                ParcelCard(it, settings, quickHandler(state, it)) { state.screen = Screen.Detail(it.id) } }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

private fun homeSection(scope: LazyListScope, state: AppState, settings: Settings, titleRes: Int, list: List<ParcelEntity>) {
    if (list.isEmpty()) return
    scope.item { SectionTitle(stringResource(titleRes)) }
    scope.items(list, key = { "$titleRes-${it.id}" }) { parcel ->
        ParcelCard(parcel, settings, quickHandler(state, parcel)) { state.screen = Screen.Detail(parcel.id) }
    }
}
