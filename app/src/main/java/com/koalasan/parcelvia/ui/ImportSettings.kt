package com.koalasan.parcelvia.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.koalasan.parcelvia.BuildConfig
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.datastore.CardShapeMode
import com.koalasan.parcelvia.core.datastore.ContrastMode
import com.koalasan.parcelvia.core.datastore.DensityMode
import com.koalasan.parcelvia.core.datastore.HomeSection
import com.koalasan.parcelvia.core.datastore.NotifMode
import com.koalasan.parcelvia.core.datastore.Personal
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.CarrierClass
import com.koalasan.parcelvia.detection.Candidate
import com.koalasan.parcelvia.detection.Detection
import com.koalasan.parcelvia.providers.Carriers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImportScreen(state: AppState, initialText: String) {
    var text by remember { mutableStateOf(initialText) }
    // Live extraction: carriers are detected and preselected as soon as the
    // text is pasted/typed, no button press needed.
    val found = remember(text) {
        if (text.isBlank()) emptyList() else Detection.extract(text)
    }
    // One-tap carrier corrections, keyed by tracking number.
    var overrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val candidates = found.map { c ->
        overrides[c.trackingNumber]?.let { c.copy(carrier = Carriers.byId(it)) } ?: c
    }
    val searched = text.isNotBlank()
    val settings by state.settingsStore.settings.collectAsState(initial = Settings())
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.screen = Screen.Tab(1) }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(stringResource(R.string.import_title), style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.import_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp),
                label = { Text(stringResource(R.string.import_text)) })
        }
        if (searched && candidates.isEmpty()) {
            item { Text(stringResource(R.string.import_none),
                color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (searched && candidates.isNotEmpty()) {
            item { Text(stringResource(R.string.import_found, candidates.size), fontWeight = FontWeight.SemiBold) }
            items(candidates, key = { it.trackingNumber }) { candidate ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(candidate.trackingNumber, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.detected_carrier,
                                    candidate.carrier?.name ?: stringResource(R.string.carrier_other),
                                    candidate.confidence),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            candidate.carrier?.let {
                                CarrierAvatar(it.id, it.name, settings, 36)
                            }
                        }
                        val alternatives = remember(candidate.trackingNumber) {
                            Detection.candidatesFor(candidate.trackingNumber).drop(1).take(3)
                        }
                        if (alternatives.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(alternatives) { alt ->
                                    alt.carrier?.let { altCarrier ->
                                        FilterChip(
                                            selected = candidate.carrier?.id == altCarrier.id,
                                            onClick = { overrides = overrides +
                                                (candidate.trackingNumber to altCarrier.id) },
                                            label = { Text(stringResource(
                                                R.string.detected_alternative,
                                                altCarrier.name, alt.confidence)) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                val doneTemplate = stringResource(R.string.import_done, 0)
                val skippedTemplate = stringResource(R.string.import_duplicates_skipped, 0)
                Button(onClick = {
                    scope.launch {
                        val (imported, skipped) = state.repo.importCandidates(candidates)
                        state.snackbar = doneTemplate.replace("0", imported.toString()) +
                            if (skipped > 0) " " + skippedTemplate.replace("0", skipped.toString()) else ""
                        state.screen = Screen.Tab(1)
                    }
                }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_import)) }
            }
        }
    }
}

@Composable
fun SettingsScreen(state: AppState, settings: Settings, apiKeys: Map<String, String>) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val exportDone = stringResource(R.string.export_done)
    val importError = stringResource(R.string.import_json_error)
    val importDoneTemplate = stringResource(R.string.import_json_done, 0)
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val json = state.repo.exportJson()
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }
            state.snackbar = exportDone
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                }
                state.repo.importJson(text)
            }.onSuccess { state.snackbar = importDoneTemplate.replace("0", it.toString()) }
                .onFailure { state.snackbar = importError }
        }
    }
    var autoArchiveText by remember(settings.autoArchiveDays) { mutableStateOf(settings.autoArchiveDays.toString()) }
    val demoMsg = stringResource(R.string.demo_done)
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val csv = state.repo.exportCsv()
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
            }
            state.snackbar = exportDone
        }
    }
    val importCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                }
                state.repo.importCsv(text)
            }.onSuccess { state.snackbar = importDoneTemplate.replace("0", it.toString()) }
                .onFailure { state.snackbar = importError }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
        }
        item { SectionTitle(stringResource(R.string.settings_appearance)) }
        item { LanguagePicker(state, settings) }
        item { ThemePicker(state, settings) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_dynamic), Modifier.weight(1f))
                Switch(checked = settings.dynamicColor, onCheckedChange = { v ->
                    scope.launch { state.settingsStore.update({ it.copy(dynamicColor = v) }, settings) }
                })
            }
            Text(stringResource(R.string.settings_seed), fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SeedColors) { argb ->
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(argb))
                        .border(if (settings.seedColor == argb) 3.dp else 0.dp,
                            MaterialTheme.colorScheme.onSurface, CircleShape)
                        .clickable {
                            scope.launch {
                                state.settingsStore.update(
                                    { it.copy(seedColor = argb, dynamicColor = false) }, settings)
                            }
                        })
                }
            }
        }
        item { SectionTitle(stringResource(R.string.settings_profile)) }
        item { ProfileSection(state, settings) }
        item { SectionTitle(stringResource(R.string.settings_personalize)) }
        item { PersonalizeSection(state, settings) }
        item { SectionTitle(stringResource(R.string.settings_home)) }
        item { HomeSectionsSection(state, settings) }
        item { SectionTitle(stringResource(R.string.settings_cards)) }
        item { CardFieldsSection(state, settings) }
        item { SectionTitle(stringResource(R.string.settings_carrier_colors)) }
        item { CarrierColorsSection(state, settings) }
        item { SectionTitle(stringResource(R.string.settings_icon)) }
        item { IconSection(state, settings) }
        item { SectionTitle(stringResource(R.string.nav_settings)) }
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
        item { NotifModeSection(state, settings) }
        item { NotifTypesSection(state, settings) }
        item { FrequencyPicker(state, settings) }
        item {
            OutlinedTextField(autoArchiveText, { autoArchiveText = it.filter { c -> c.isDigit() } },
                Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.settings_auto_archive)) },
                singleLine = true)
            TextButton(onClick = {
                val days = autoArchiveText.toIntOrNull() ?: 0
                scope.launch { state.settingsStore.update({ it.copy(autoArchiveDays = days) }, settings) }
            }) { Text(stringResource(R.string.action_save)) }
        }
        item { SectionTitle(stringResource(R.string.settings_keys)) }
        item { Text(stringResource(R.string.settings_keys_hint), style = MaterialTheme.typography.bodySmall) }
        item { ApiKeyField(state, "dhl", R.string.key_dhl, apiKeys["dhl"].orEmpty()) }
        item { ApiKeyField(state, "ups", R.string.key_ups, apiKeys["ups"].orEmpty()) }
        item { ApiKeyField(state, "fedex", R.string.key_fedex, apiKeys["fedex"].orEmpty()) }
        item { SectionTitle(stringResource(R.string.settings_data)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("parcelvia-backup.json") }) {
                    Text(stringResource(R.string.export_json))
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                    Text(stringResource(R.string.import_json))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportCsvLauncher.launch("parcelvia.csv") }) {
                    Text(stringResource(R.string.export_csv))
                }
                OutlinedButton(onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/plain")) }) {
                    Text(stringResource(R.string.import_csv))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_auto_backup), Modifier.weight(1f))
                Switch(checked = settings.autoBackup, onCheckedChange = { v ->
                    scope.launch { state.settingsStore.update({ it.copy(autoBackup = v) }, settings) }
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_map), Modifier.weight(1f))
                Switch(checked = settings.mapEnabled, onCheckedChange = { v ->
                    scope.launch { state.settingsStore.update({ it.copy(mapEnabled = v) }, settings) }
                })
            }
            Text(stringResource(R.string.map_privacy), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch { state.repo.addDemoParcels(); state.snackbar = demoMsg }
                }) { Text(stringResource(R.string.demo_add)) }
                OutlinedButton(onClick = {
                    scope.launch { state.repo.removeDemoParcels(); state.snackbar = demoMsg }
                }) { Text(stringResource(R.string.demo_remove)) }
            }
        }
        item { SectionTitle(stringResource(R.string.gmail_title)) }
        item { Text(stringResource(R.string.gmail_body), style = MaterialTheme.typography.bodyMedium) }
        item { SectionTitle(stringResource(R.string.settings_carriers)) }
        items(Carriers.all, key = { it.id }) { carrier ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (carrier.id == "other") stringResource(R.string.carrier_other) else carrier.name,
                        fontWeight = FontWeight.SemiBold)
                    Text(carrier.country, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(onClick = {}, label = {
                    Text(stringResource(when (carrier.classification) {
                        CarrierClass.OPERATIVE -> R.string.carrier_class_operative
                        CarrierClass.LIMITED -> R.string.carrier_class_limited
                        CarrierClass.PENDING -> R.string.carrier_class_pending
                        CarrierClass.INCOMPATIBLE -> R.string.carrier_class_incompatible
                    }))
                })
            }
        }
        item { SectionTitle(stringResource(R.string.settings_about)) }
        item {
            Text(stringResource(R.string.about_made_yours), fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.about_body, BuildConfig.VERSION_NAME))
            Text(stringResource(R.string.about_license), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/KoalaSan/Parcelvia")))
            }) { Text(stringResource(R.string.about_repo)) }
            Text(stringResource(R.string.about_changelog_title), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.about_changelog_020), style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.settings_auto_update), Modifier.weight(1f))
                Switch(checked = settings.autoUpdateCheck, onCheckedChange = { v ->
                    scope.launch { state.settingsStore.update({ it.copy(autoUpdateCheck = v) }, settings) }
                })
            }
            Button(onClick = { state.checkUpdatesSignal++ }) {
                Text(stringResource(R.string.update_check))
            }
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun ApiKeyField(state: AppState, carrier: String, labelRes: Int, initial: String) {
    var value by remember(carrier, initial) { mutableStateOf(initial) }
    val scope = rememberCoroutineScope()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value, { value = it }, Modifier.weight(1f),
            label = { Text(stringResource(labelRes)) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        TextButton(onClick = { scope.launch { state.settingsStore.setApiKey(carrier, value) } }) {
            Text(stringResource(R.string.action_save))
        }
    }
}

@Composable
private fun ProfileSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    var name by remember(settings.profileName) { mutableStateOf(settings.profileName) }
    var city by remember(settings.city) { mutableStateOf(settings.city) }
    var postal by remember(settings.postalCode) { mutableStateOf(settings.postalCode) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(name.ifBlank { "Koala" }, settings.avatarColor, 56)
            Column {
                Text(name.ifBlank { stringResource(R.string.profile_your_name) },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (city.isNotBlank()) Text(city, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(SeedColors) { argb ->
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(argb))
                    .border(if (settings.avatarColor == argb) 3.dp else 0.dp,
                        MaterialTheme.colorScheme.onSurface, CircleShape)
                    .clickable {
                        scope.launch { state.settingsStore.update({ it.copy(avatarColor = argb) }, settings) }
                    })
            }
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_name)) }, singleLine = true)
        OutlinedTextField(city, { city = it }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_city)) }, singleLine = true)
        OutlinedTextField(postal, { postal = it.filter { c -> c.isDigit() }.take(5) },
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.profile_postal)) }, singleLine = true)
        Text(stringResource(R.string.profile_postal_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            scope.launch {
                state.settingsStore.update({ it.copy(profileName = name.trim(),
                    city = city.trim(), postalCode = postal.trim()) }, settings)
            }
        }) { Text(stringResource(R.string.action_save)) }
    }
}

@Composable
private fun PersonalizeSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.settings_styles), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ParcelviaStyles) { style ->
                FilterChip(selected = settings.styleName == style.id && !settings.dynamicColor,
                    onClick = {
                        scope.launch {
                            state.settingsStore.update({ it.copy(styleName = style.id,
                                seedColor = style.seed, dynamicColor = false) }, settings)
                        }
                    },
                    label = { Text(stringResource(style.nameRes)) },
                    leadingIcon = {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(Color(style.seed)))
                    })
            }
        }
        Text(stringResource(R.string.settings_seed_tones), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items((0 until 12).toList()) { i ->
                val color = Color.hsv(i * 30f, 0.65f, 0.55f)
                val argb = android.graphics.Color.HSVToColor(floatArrayOf(i * 30f, 0.65f, 0.55f))
                Box(Modifier.size(36.dp).clip(CircleShape).background(color)
                    .border(if (settings.seedColor == argb) 3.dp else 0.dp,
                        MaterialTheme.colorScheme.onSurface, CircleShape)
                    .clickable {
                        scope.launch {
                            state.settingsStore.update({ it.copy(seedColor = argb,
                                styleName = "custom", dynamicColor = false) }, settings)
                        }
                    })
            }
        }
        Text(stringResource(R.string.settings_contrast), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(ContrastMode.NORMAL to R.string.contrast_normal,
                ContrastMode.HIGH to R.string.contrast_high)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.contrast == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(contrast = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
        }
        Text(stringResource(R.string.settings_text_size), fontWeight = FontWeight.SemiBold)
        Slider(value = settings.textScale, onValueChange = { v ->
            scope.launch { state.settingsStore.update({ it.copy(textScale = v) }, settings) }
        }, valueRange = 0.85f..1.3f, steps = 8)
        Text(stringResource(R.string.settings_density), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(DensityMode.COMFORTABLE to R.string.density_comfortable,
                DensityMode.COMPACT to R.string.density_compact)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.density == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(density = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
        }
        Text(stringResource(R.string.settings_card_shape), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(CardShapeMode.ROUNDED to R.string.shape_rounded,
                CardShapeMode.SQUARE to R.string.shape_square,
                CardShapeMode.PILL to R.string.shape_pill)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.cardShape == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(cardShape = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
        }
        Text(stringResource(R.string.settings_preview), fontWeight = FontWeight.SemiBold)
        ParcelCard(
            ParcelEntity(name = stringResource(R.string.preview_name),
                trackingNumber = "ABC123456ES", carrierId = "correos",
                status = "IN_TRANSIT",
                estimatedDelivery = System.currentTimeMillis() + 2 * 86_400_000L,
                labels = stringResource(R.string.preview_label), favorite = true),
            settings) {}
    }
}

@Composable
private fun HomeSectionsSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    val order = Personal.parseOrder(settings.homeOrder)
    val hidden = Personal.parseHidden(settings.homeHidden)
    val labels = mapOf(
        HomeSection.OUT to R.string.home_out_for_delivery,
        HomeSection.UPCOMING to R.string.home_upcoming,
        HomeSection.ISSUES to R.string.home_issues,
        HomeSection.TRANSIT to R.string.home_in_transit,
        HomeSection.RECENT to R.string.home_recent,
        HomeSection.STATS to R.string.settings_stats_section,
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        order.forEachIndexed { index, section ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(labels.getValue(section)), Modifier.weight(1f))
                IconButton(onClick = {
                    val moved = Personal.move(order, index, -1)
                    scope.launch {
                        state.settingsStore.update({ it.copy(
                            homeOrder = moved.joinToString(",") { s -> s.name }) }, settings)
                    }
                }, enabled = index > 0) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.action_move_up))
                }
                IconButton(onClick = {
                    val moved = Personal.move(order, index, 1)
                    scope.launch {
                        state.settingsStore.update({ it.copy(
                            homeOrder = moved.joinToString(",") { s -> s.name }) }, settings)
                    }
                }, enabled = index < order.lastIndex) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.action_move_down))
                }
                Switch(checked = section !in hidden, onCheckedChange = {
                    val updated = Personal.toggleHidden(hidden, section)
                    scope.launch {
                        state.settingsStore.update({ it.copy(
                            homeHidden = updated.joinToString(",") { s -> s.name }) }, settings)
                    }
                })
            }
        }
    }
}

@Composable
private fun CardFieldsSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    @Composable
    fun toggle(labelRes: Int, checked: Boolean, onChange: (Boolean) -> Settings) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(labelRes), Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = { v ->
                scope.launch { state.settingsStore.update({ onChange(v) }, settings) }
            })
        }
    }
    Column {
        toggle(R.string.card_field_carrier, settings.cardShowCarrier) { settings.copy(cardShowCarrier = it) }
        toggle(R.string.card_field_eta, settings.cardShowEta) { settings.copy(cardShowEta = it) }
        toggle(R.string.card_field_labels, settings.cardShowLabels) { settings.copy(cardShowLabels = it) }
        toggle(R.string.card_field_progress, settings.cardShowProgress) { settings.copy(cardShowProgress = it) }
        toggle(R.string.card_field_photo, settings.cardShowPhoto) { settings.copy(cardShowPhoto = it) }
    }
}

@Composable
private fun CarrierColorsSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    var selectedCarrier by remember { mutableStateOf(Carriers.all.first().id) }
    val colors = Personal.parseCarrierColors(settings.carrierColors)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.carrier_colors_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Carriers.all) { carrier ->
                FilterChip(selected = selectedCarrier == carrier.id,
                    onClick = { selectedCarrier = carrier.id },
                    label = { Text(if (carrier.id == "other") stringResource(R.string.carrier_other) else carrier.name) },
                    leadingIcon = {
                        CarrierAvatar(carrier.id, carrier.name, settings, 22)
                    })
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(SeedColors) { argb ->
                Box(Modifier.size(38.dp).clip(CircleShape).background(Color(argb))
                    .border(if (colors[selectedCarrier] == argb) 3.dp else 0.dp,
                        MaterialTheme.colorScheme.onSurface, CircleShape)
                    .clickable {
                        val updated = colors.toMutableMap().apply { put(selectedCarrier, argb) }
                        scope.launch {
                            state.settingsStore.update({ it.copy(
                                carrierColors = Personal.encodeCarrierColors(updated)) }, settings)
                        }
                    })
            }
        }
        if (colors.containsKey(selectedCarrier)) {
            TextButton(onClick = {
                val updated = colors.toMutableMap().apply { remove(selectedCarrier) }
                scope.launch {
                    state.settingsStore.update({ it.copy(
                        carrierColors = Personal.encodeCarrierColors(updated)) }, settings)
                }
            }) { Text(stringResource(R.string.carrier_color_clear)) }
        }
    }
}

@Composable
private fun IconSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val options = listOf(
        "default" to R.string.icon_default,
        "valencia" to R.string.icon_valencia,
        "grafito" to R.string.icon_grafito,
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (iconId, label) ->
            FilterChip(selected = settings.appIcon == iconId, onClick = {
                applyAppIcon(context, iconId)
                scope.launch { state.settingsStore.update({ it.copy(appIcon = iconId) }, settings) }
            }, label = { Text(stringResource(label)) })
        }
    }
}

/** Cambia el icono del launcher vía activity-alias sin matar la app. */
private fun applyAppIcon(context: android.content.Context, iconId: String) {
    val aliases = mapOf(
        "default" to "com.koalasan.parcelvia.MainActivityAliasDefault",
        "valencia" to "com.koalasan.parcelvia.MainActivityAliasValencia",
        "grafito" to "com.koalasan.parcelvia.MainActivityAliasGrafito",
    )
    val pm = context.packageManager
    aliases.forEach { (id, className) ->
        pm.setComponentEnabledSetting(
            ComponentName(context.packageName, className),
            if (id == iconId) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }
}

@Composable
private fun NotifModeSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.settings_notif_mode), fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = listOf(NotifMode.ALL to R.string.notif_mode_all,
                NotifMode.OUT_ONLY to R.string.notif_mode_out,
                NotifMode.DAILY to R.string.notif_mode_daily)
            items(options) { (mode, label) ->
                FilterChip(selected = settings.notifMode == mode, onClick = {
                    scope.launch { state.settingsStore.update({ it.copy(notifMode = mode) }, settings) }
                }, label = { Text(stringResource(label)) })
            }
        }
        if (settings.notifMode == NotifMode.DAILY) {
            Text(stringResource(R.string.notif_daily_hour, settings.dailyHour),
                style = MaterialTheme.typography.bodyMedium)
            Slider(value = settings.dailyHour.toFloat(), onValueChange = { v ->
                scope.launch {
                    state.settingsStore.update({ it.copy(dailyHour = v.toInt()) }, settings)
                }
            }, valueRange = 6f..22f, steps = 15)
            Text(stringResource(R.string.notif_daily_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NotifTypesSection(state: AppState, settings: Settings) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { }
    @Composable
    fun toggle(labelRes: Int, checked: Boolean, onChange: (Boolean) -> Settings) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(labelRes), Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = { v ->
                scope.launch { state.settingsStore.update({ onChange(v) }, settings) }
            })
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.notif_permission_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            OutlinedButton(onClick = {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }) { Text(stringResource(R.string.notif_permission_button)) }
        }
        toggle(R.string.notif_type_status, settings.notifStatus) { settings.copy(notifStatus = it) }
        toggle(R.string.notif_type_out, settings.notifOut) { settings.copy(notifOut = it) }
        toggle(R.string.notif_type_delivered, settings.notifDelivered) { settings.copy(notifDelivered = it) }
        toggle(R.string.notif_type_issues, settings.notifIssues) { settings.copy(notifIssues = it) }
        toggle(R.string.notif_type_reminders, settings.notifReminders) { settings.copy(notifReminders = it) }
        toggle(R.string.notif_type_summary, settings.notifSummary) { settings.copy(notifSummary = it) }
        toggle(R.string.notif_type_updates, settings.notifUpdates) { settings.copy(notifUpdates = it) }
        toggle(R.string.notif_type_eta, settings.notifEtaMorning) { settings.copy(notifEtaMorning = it) }
        Text(stringResource(R.string.notif_stale_days, settings.staleDays),
            style = MaterialTheme.typography.bodyMedium)
        Slider(value = settings.staleDays.toFloat(), onValueChange = { v ->
            scope.launch { state.settingsStore.update({ it.copy(staleDays = v.toInt()) }, settings) }
        }, valueRange = 0f..30f, steps = 29)
        toggle(R.string.notif_quiet, settings.quietEnabled) { settings.copy(quietEnabled = it) }
        if (settings.quietEnabled) {
            Text(stringResource(R.string.notif_quiet_range, settings.quietStart, settings.quietEnd),
                style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.notif_quiet_start), style = MaterialTheme.typography.bodySmall)
            Slider(value = settings.quietStart.toFloat(), onValueChange = { v ->
                scope.launch { state.settingsStore.update({ it.copy(quietStart = v.toInt()) }, settings) }
            }, valueRange = 0f..23f, steps = 22)
            Text(stringResource(R.string.notif_quiet_end), style = MaterialTheme.typography.bodySmall)
            Slider(value = settings.quietEnd.toFloat(), onValueChange = { v ->
                scope.launch { state.settingsStore.update({ it.copy(quietEnd = v.toInt()) }, settings) }
            }, valueRange = 0f..23f, steps = 22)
        }
        OutlinedButton(onClick = {
            com.koalasan.parcelvia.sync.Notifications.notifyTest(context)
        }) { Text(stringResource(R.string.notif_test_button)) }
    }
}
