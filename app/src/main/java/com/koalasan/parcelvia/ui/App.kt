package com.koalasan.parcelvia.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.koalasan.parcelvia.sync.SyncScheduler
import kotlinx.coroutines.launch

sealed interface Screen {
    data class Tab(val index: Int) : Screen
    data class Detail(val id: Long) : Screen
    data class Edit(val id: Long?, val prefillNumber: String = "") : Screen
    data class Import(val initialText: String = "") : Screen
}

class AppState(val repo: Repository, val settingsStore: SettingsStore) {
    var screen by mutableStateOf<Screen>(Screen.Tab(0))
    var snackbar by mutableStateOf<String?>(null)
}

@Composable
fun ParcelviaApp(initialImportText: String? = null, initialParcelId: Long? = null) {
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
        }
    }
    LaunchedEffect(state.snackbar) {
        state.snackbar?.let { snackbarHost.showSnackbar(it); state.snackbar = null }
    }
    val currentSettings = settings
    LaunchedEffect(currentSettings?.refreshHours) {
        currentSettings?.let { SyncScheduler.schedule(context, it.refreshHours) }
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
                            if (state.screen is Screen.Tab) NavigationBar {
                                val items = listOf(
                                    Triple(Icons.Filled.Home, R.string.nav_home, 0),
                                    Triple(Icons.Filled.Inventory2, R.string.nav_parcels, 1),
                                    Triple(Icons.Filled.CalendarMonth, R.string.nav_calendar, 2),
                                    Triple(Icons.Filled.Settings, R.string.nav_settings, 3),
                                )
                                items.forEach { (icon, label, index) ->
                                    NavigationBarItem(
                                        selected = tab == index,
                                        onClick = { state.screen = Screen.Tab(index) },
                                        icon = { Icon(icon, contentDescription = stringResource(label)) },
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
                                    0 -> HomeScreen(state, parcels!!)
                                    1 -> ParcelsScreen(state, parcels!!, labels.map { it.name })
                                    2 -> CalendarScreen(state, parcels!!)
                                    else -> SettingsScreen(state, currentSettings, apiKeys)
                                }
                                is Screen.Detail -> DetailScreen(state, screen.id, apiKeys)
                                is Screen.Edit -> EditScreen(state, screen.id, screen.prefillNumber)
                                is Screen.Import -> ImportScreen(state, screen.initialText)
                            }
                        }
                    }
                }
            }
        }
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
            }) { Icon(Icons.Filled.QrCodeScanner, contentDescription = stringResource(R.string.scan)) }
            SmallFloatingActionButton(onClick = { expanded = false; state.screen = Screen.Import() }) {
                Icon(Icons.Filled.ContentPaste, contentDescription = stringResource(R.string.import_text))
            }
            SmallFloatingActionButton(onClick = { expanded = false; state.screen = Screen.Edit(null) }) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.add_parcel))
            }
        }
        FloatingActionButton(onClick = { expanded = !expanded }) {
            Icon(if (expanded) Icons.Filled.Close else Icons.Filled.Add,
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
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_start)) }
            OutlinedButton(onClick = {
                scope.launch { state.settingsStore.update({ it.copy(onboarded = true) }, settings) }
                state.screen = Screen.Import()
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_import)) }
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
private fun HomeScreen(state: AppState, parcels: List<ParcelEntity>) {
    val active = parcels.filter { !it.archived }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.primary)
        }
        if (active.isEmpty()) {
            item { EmptyState(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body)) }
        } else {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat(stringResource(R.string.stats_active), active.count { !ParcelStatus.from(it.status).isFinal })
                        Stat(stringResource(R.string.stats_delivered), parcels.count { ParcelStatus.from(it.status) == ParcelStatus.DELIVERED })
                        Stat(stringResource(R.string.stats_total), parcels.size)
                    }
                }
            }
            homeSection(this, state, R.string.home_out_for_delivery, active.filter {
                ParcelStatus.from(it.status) in listOf(ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.AVAILABLE_PICKUP) })
            homeSection(this, state, R.string.home_upcoming, active.filter { it.estimatedDelivery != null && !ParcelStatus.from(it.status).isFinal }
                .sortedBy { it.estimatedDelivery }.take(5))
            homeSection(this, state, R.string.home_issues, active.filter { ParcelStatus.from(it.status).isIssue })
            homeSection(this, state, R.string.home_in_transit, active.filter {
                ParcelStatus.from(it.status) in listOf(ParcelStatus.IN_TRANSIT, ParcelStatus.CUSTOMS,
                    ParcelStatus.DISTRIBUTION, ParcelStatus.PICKED_UP) })
            homeSection(this, state, R.string.home_recent, active.sortedByDescending { it.updatedAt }.take(5))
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
private fun ParcelsScreen(state: AppState, parcels: List<ParcelEntity>, labelNames: List<String>) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var labelFilter by remember { mutableStateOf<String?>(null) }
    val filtered = parcels.filter { parcel ->
        val matchesFilter = when (filter) {
            1 -> !parcel.archived && Direction.from(parcel.direction) == Direction.INCOMING
            2 -> !parcel.archived && Direction.from(parcel.direction) == Direction.SENT
            3 -> !parcel.archived && Direction.from(parcel.direction) == Direction.RETURN
            4 -> !parcel.archived && parcel.favorite
            5 -> parcel.archived
            else -> !parcel.archived
        }
        val q = query.trim().lowercase()
        val matchesQuery = q.isEmpty() || parcel.name.lowercase().contains(q) ||
            parcel.trackingNumber.lowercase().contains(q) ||
            Carriers.byId(parcel.carrierId).name.lowercase().contains(q)
        val matchesLabel = labelFilter == null || parcel.labelList.contains(labelFilter)
        matchesFilter && matchesQuery && matchesLabel
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, singleLine = true)
        LazyRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(R.string.filter_all, R.string.filter_incoming, R.string.filter_sent,
                R.string.filter_returns, R.string.filter_favorites, R.string.filter_archived)
            items(filters.withIndex().toList()) { (index, label) ->
                FilterChip(selected = filter == index, onClick = { filter = index },
                    label = { Text(stringResource(label)) })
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
        if (filtered.isEmpty()) {
            EmptyState(stringResource(R.string.nav_parcels), stringResource(R.string.parcels_empty))
        } else {
            LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { parcel ->
                    ParcelCard(parcel) { state.screen = Screen.Detail(parcel.id) }
                }
                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }
}

@Composable
private fun CalendarScreen(state: AppState, parcels: List<ParcelEntity>) {
    val active = parcels.filter { !it.archived && !ParcelStatus.from(it.status).isFinal }
    val now = System.currentTimeMillis()
    val withDate = active.filter { it.estimatedDelivery != null }.sortedBy { it.estimatedDelivery }
    val overdue = withDate.filter { it.estimatedDelivery!! < now - 86_400_000L }
    val upcoming = withDate - overdue.toSet()
    val noDate = active.filter { it.estimatedDelivery == null }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.nav_calendar), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.estimated_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (active.isEmpty()) item {
            EmptyState(stringResource(R.string.nav_calendar), stringResource(R.string.calendar_empty))
        }
        if (overdue.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_overdue)) }
            items(overdue, key = { "o-${it.id}" }) { ParcelCard(it) { state.screen = Screen.Detail(it.id) } }
        }
        upcoming.groupBy { formatDate(it.estimatedDelivery!!) }.forEach { (day, list) ->
            item { SectionTitle(day) }
            items(list, key = { "u-${it.id}" }) { ParcelCard(it) { state.screen = Screen.Detail(it.id) } }
        }
        if (noDate.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.calendar_no_date)) }
            items(noDate, key = { "n-${it.id}" }) { ParcelCard(it) { state.screen = Screen.Detail(it.id) } }
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

private fun homeSection(scope: LazyListScope, state: AppState, titleRes: Int, list: List<ParcelEntity>) {
    if (list.isEmpty()) return
    scope.item { SectionTitle(stringResource(titleRes)) }
    scope.items(list, key = { "$titleRes-${it.id}" }) { parcel ->
        ParcelCard(parcel) { state.screen = Screen.Detail(parcel.id) }
    }
}
