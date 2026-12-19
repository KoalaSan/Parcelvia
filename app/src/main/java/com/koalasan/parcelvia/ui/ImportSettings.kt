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
import androidx.compose.material.icons.filled.ArrowBack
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
import com.koalasan.parcelvia.core.datastore.Settings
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
    var candidates by remember { mutableStateOf<List<Candidate>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val noneMsg = stringResource(R.string.import_none)
    LaunchedEffect(initialText) {
        if (initialText.isNotBlank()) { candidates = Detection.extract(initialText); searched = true }
    }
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
        item {
            Button(onClick = {
                candidates = Detection.extract(text); searched = true
                if (candidates.isEmpty()) state.snackbar = noneMsg
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.import_extract)) }
        }
        if (searched && candidates.isNotEmpty()) {
            item { Text(stringResource(R.string.import_found, candidates.size), fontWeight = FontWeight.SemiBold) }
            items(candidates, key = { it.trackingNumber }) { candidate ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(candidate.trackingNumber, fontWeight = FontWeight.SemiBold)
                            Text(candidate.carrier?.name ?: stringResource(R.string.carrier_other),
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${candidate.confidence}%", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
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
            Text(stringResource(R.string.about_body, BuildConfig.VERSION_NAME))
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
