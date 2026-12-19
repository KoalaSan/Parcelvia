package com.koalasan.parcelvia.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.Direction
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.detection.Detection
import com.koalasan.parcelvia.providers.Carriers
import com.koalasan.parcelvia.providers.ProviderOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DetailScreen(state: AppState, id: Long, apiKeys: Map<String, String>) {
    val parcel by state.repo.parcel(id).collectAsState(initial = null)
    val events by state.repo.events(id).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var refreshing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val p = parcel
    if (p == null) { SkeletonList(); return }
    val carrier = Carriers.byId(p.carrierId)
    val settings by state.settingsStore.settings.collectAsState(initial = Settings())
    val status = ParcelStatus.from(p.status)
    val msgNoProvider = stringResource(R.string.refresh_no_provider)
    val msgNoKey = stringResource(R.string.refresh_no_key)
    val msgError = stringResource(R.string.refresh_error)
    val msgUpdated = stringResource(R.string.refresh_updated)
    val copiedMsg = stringResource(R.string.copied_number)
    val duplicatedMsg = stringResource(R.string.duplicated_parcel)
    var quickNote by remember(p.id) { mutableStateOf("") }
    var reminderText by remember(p.id) { mutableStateOf("") }
    val shareText = stringResource(R.string.share_text, p.name, carrier.name, p.trackingNumber,
        stringResource(statusLabelRes(status)))

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.screen = Screen.Tab(1) }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                CarrierAvatar(p.carrierId, carrier.name, settings, 48)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${carrier.name} · ${p.trackingNumber}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = {
                    scope.launch { state.repo.save(p.copy(favorite = !p.favorite), isNew = false) }
                }) {
                    Icon(if (p.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = stringResource(R.string.action_favorite))
                }
            }
        }
        p.photoUri?.let { uri -> item { ParcelPhoto(uri) } }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(status)
                        Text(p.estimatedDelivery?.let { stringResource(R.string.eta, formatDate(it)) }
                            ?: stringResource(R.string.eta_none), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (status != ParcelStatus.UNKNOWN) {
                        LinearProgressIndicator(progress = { status.progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                    }
                    p.statusMessage?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    p.lastLocation?.takeIf { it.isNotBlank() }?.let {
                        Text(stringResource(R.string.last_location, it), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(stringResource(R.string.days_in_transit,
                        com.koalasan.parcelvia.core.datastore.Personal.daysInTransit(
                            p.createdAt, System.currentTimeMillis())),
                        style = MaterialTheme.typography.bodySmall)
                    com.koalasan.parcelvia.core.datastore.Personal
                        .parseReminders(settings.reminders)[p.id]?.let { epochDay ->
                            Text(stringResource(R.string.reminder_on, formatDate(
                                java.time.LocalDate.ofEpochDay(epochDay)
                                    .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary)
                        }
                    Text(stringResource(R.string.updated, formatDateTime(p.updatedAt)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (p.notes.isNotBlank()) Text(p.notes)
                    if (p.labelList.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(p.labelList) { label -> AssistChip(onClick = {}, label = { Text(label) }) }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    refreshing = true
                    scope.launch {
                        val outcome = state.repo.refresh(p, apiKeys)
                        refreshing = false
                        state.snackbar = when (outcome) {
                            is ProviderOutcome.Success -> msgUpdated
                            is ProviderOutcome.Unavailable -> when (outcome.reason) {
                                ProviderOutcome.Reason.NO_API_KEY -> msgNoKey
                                ProviderOutcome.Reason.NOT_VERIFIED -> msgNoProvider
                            }
                            is ProviderOutcome.Failure -> msgError
                        }
                    }
                }, enabled = !refreshing) {
                    if (refreshing) CircularProgressIndicator(Modifier.size(18.dp))
                    else Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.action_refresh))
                }
                carrier.trackingUrl(p.trackingNumber)?.let { url ->
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }) { Text(stringResource(R.string.action_open_carrier)) }
                }
                OutlinedButton(onClick = {
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("tracking", p.trackingNumber))
                    state.snackbar = copiedMsg
                }) { Text(stringResource(R.string.action_copy_number)) }
                if (settings.mapEnabled) {
                    OutlinedButton(onClick = { state.screen = Screen.Map(p.id) }) {
                        Text(stringResource(R.string.action_map))
                    }
                }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(send, null))
                }) { Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.action_share)) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    scope.launch { state.repo.setManualStatus(p, ParcelStatus.DELIVERED) }
                }) { Text(stringResource(R.string.action_mark_delivered)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        val newId = state.repo.duplicate(p)
                        state.snackbar = duplicatedMsg
                        if (newId > 0) state.screen = Screen.Detail(newId)
                    }
                }) { Text(stringResource(R.string.action_duplicate)) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(quickNote, { quickNote = it }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.quick_note)) }, singleLine = true)
                TextButton(onClick = {
                    if (quickNote.isNotBlank()) scope.launch {
                        val merged = if (p.notes.isBlank()) quickNote
                            else p.notes + "\n" + quickNote
                        state.repo.save(p.copy(notes = merged), isNew = false)
                        quickNote = ""
                    }
                }) { Text(stringResource(R.string.action_save)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(reminderText, { reminderText = it }, Modifier.weight(1f),
                    label = { Text(stringResource(R.string.reminder_date)) }, singleLine = true)
                TextButton(onClick = {
                    val date = runCatching { java.time.LocalDate.parse(reminderText.trim()) }.getOrNull()
                    if (date != null) scope.launch {
                        val map = com.koalasan.parcelvia.core.datastore.Personal
                            .parseReminders(settings.reminders).toMutableMap()
                        map[p.id] = date.toEpochDay()
                        state.settingsStore.update({ it.copy(reminders =
                            com.koalasan.parcelvia.core.datastore.Personal.encodeReminders(map)) }, settings)
                        reminderText = ""
                    }
                }) { Text(stringResource(R.string.action_save)) }
            }
        }
        item {
            Text(stringResource(R.string.manual_status), fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.manual_status_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ParcelStatus.entries) { s ->
                    FilterChip(selected = status == s, onClick = {
                        scope.launch { state.repo.setManualStatus(p, s) }
                    }, label = { Text(stringResource(statusLabelRes(s))) })
                }
            }
        }
        item { SectionTitle(stringResource(R.string.detail_timeline)) }
        if (events.isEmpty()) {
            item { Text(stringResource(R.string.detail_no_events)) }
        } else {
            items(events, key = { it.id }) { event ->
                Row(Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(12.dp).clip(CircleShape)) {
                            Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxSize()) {}
                        }
                        Box(Modifier.width(2.dp).height(44.dp)) {
                            Surface(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.fillMaxSize()) {}
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.padding(bottom = 16.dp)) {
                        Text(event.title, fontWeight = FontWeight.SemiBold)
                        Text(formatDateTime(event.timestamp) +
                            (event.location?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        event.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        Text(stringResource(statusLabelRes(ParcelStatus.from(event.status))),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { state.screen = Screen.Edit(p.id) }) {
                    Text(stringResource(R.string.action_edit))
                }
                OutlinedButton(onClick = {
                    scope.launch { state.repo.save(p.copy(archived = !p.archived), isNew = false) }
                }) {
                    Text(stringResource(if (p.archived) R.string.action_unarchive else R.string.action_archive))
                }
                OutlinedButton(onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(R.string.action_delete))
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { state.repo.delete(p) }
                    state.screen = Screen.Tab(1)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            })
    }
}

@Composable
private fun ParcelPhoto(uriString: String) {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(uriString) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    BitmapFactory.decodeStream(it)
                }
            }.getOrNull()
        }
    }
    bitmap?.let {
        Image(it.asImageBitmap(), contentDescription = stringResource(R.string.field_photo),
            modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop)
    }
}

@Composable
fun EditScreen(state: AppState, id: Long?, prefillNumber: String) {
    val existing by if (id != null) state.repo.parcel(id).collectAsState(initial = null)
        else remember { mutableStateOf<ParcelEntity?>(null) }
    val allParcels by state.repo.parcels.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var initialized by remember(id) { mutableStateOf(id == null) }
    var name by remember(id) { mutableStateOf("") }
    var number by remember(id) { mutableStateOf(prefillNumber) }
    var carrierId by remember(id) { mutableStateOf("other") }
    // True once the user picks a carrier by hand: live detection must not
    // overwrite it until the number is cleared or replaced wholesale.
    var manualCarrier by remember(id) { mutableStateOf(false) }
    var direction by remember(id) { mutableStateOf(Direction.INCOMING) }
    var notes by remember(id) { mutableStateOf("") }
    var labels by remember(id) { mutableStateOf("") }
    var etaText by remember(id) { mutableStateOf("") }
    var photoUri by remember(id) { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val errTracking = stringResource(R.string.tracking_required)
    val errDuplicate = stringResource(R.string.duplicate_warning)
    val errEta = stringResource(R.string.eta_invalid)
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            photoUri = uri.toString()
        }
    }
    LaunchedEffect(existing) {
        val e = existing
        if (e != null && !initialized) {
            name = e.name; number = e.trackingNumber; carrierId = e.carrierId
            manualCarrier = true // saved carrier counts as a manual choice
            direction = Direction.from(e.direction); notes = e.notes; labels = e.labels
            photoUri = e.photoUri
            etaText = e.estimatedDelivery?.let {
                java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString()
            } ?: ""
            initialized = true
        }
    }
    val candidates = remember(number) { Detection.liveCandidates(number) }
    val ambiguous = remember(candidates) { Detection.isAmbiguous(candidates) }
    // Prefilled number (share/scan): detect and preselect right away.
    LaunchedEffect(id) {
        if (id == null && prefillNumber.isNotBlank())
            Detection.autoSelect("", prefillNumber, null).carrierId?.let { carrierId = it }
    }
    fun onNumberChange(raw: String) {
        val pasted = Detection.pastedNumber(raw)
        val new = pasted ?: raw
        val decision = Detection.autoSelect(if (pasted != null) "" else number, new,
            if (manualCarrier) carrierId else null)
        number = new
        if (decision.resetManual) manualCarrier = false
        decision.carrierId?.let { carrierId = it }
    }
    val settings by state.settingsStore.settings.collectAsState(initial = Settings())
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.screen = if (id != null) Screen.Detail(id) else Screen.Tab(1) }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(stringResource(if (id == null) R.string.add_parcel else R.string.action_edit),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        item {
            OutlinedTextField(number, { onNumberChange(it) }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_tracking)) }, singleLine = true)
            val best = candidates.firstOrNull()
            when {
                best?.carrier != null -> {
                    val carrier = best.carrier
                    LazyRow(Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(selected = carrierId == carrier.id,
                                onClick = { carrierId = carrier.id; manualCarrier = true },
                                leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                label = { Text(stringResource(R.string.detected_carrier,
                                    carrier.name, best.confidence)) })
                        }
                        items(candidates.drop(1).take(3)) { alt ->
                            alt.carrier?.let { altCarrier ->
                                FilterChip(selected = carrierId == altCarrier.id,
                                    onClick = { carrierId = altCarrier.id; manualCarrier = true },
                                    label = { Text(stringResource(R.string.detected_alternative,
                                        altCarrier.name, alt.confidence)) })
                            }
                        }
                    }
                    if (ambiguous) Text(stringResource(R.string.detected_ambiguous),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp))
                    if (manualCarrier && carrierId != carrier.id)
                        Text(stringResource(R.string.detected_manual,
                            Carriers.byId(carrierId).name),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp))
                }
                Detection.normalize(number).length >= 6 -> Text(
                    stringResource(R.string.detected_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_name)) },
                placeholder = { Text(stringResource(R.string.field_name_hint)) }, singleLine = true)
        }
        item {
            Text(stringResource(R.string.field_carrier), fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Carriers.all) { carrier ->
                    FilterChip(selected = carrierId == carrier.id,
                        onClick = { carrierId = carrier.id; manualCarrier = true },
                        label = { Text(if (carrier.id == "other") stringResource(R.string.carrier_other) else carrier.name) })
                }
            }
        }
        if ((carrierId == "paack" || carrierId == "inpost-es") && settings.postalCode.isNotBlank()) {
            item {
                Text(stringResource(R.string.postal_hint, settings.postalCode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            Text(stringResource(R.string.field_direction), fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(Direction.INCOMING to R.string.direction_incoming,
                    Direction.SENT to R.string.direction_sent, Direction.RETURN to R.string.direction_return)
                items(options) { (dir, label) ->
                    FilterChip(selected = direction == dir, onClick = { direction = dir },
                        label = { Text(stringResource(label)) })
                }
            }
        }
        item {
            OutlinedTextField(etaText, { etaText = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_eta)) }, singleLine = true)
            Text(stringResource(R.string.estimated_note), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedTextField(labels, { labels = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_labels)) }, singleLine = true)
        }
        item {
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp),
                label = { Text(stringResource(R.string.field_notes)) })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { photoPicker.launch("image/*") }) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.photo_pick))
                }
                if (photoUri != null) {
                    TextButton(onClick = { photoUri = null }) { Text(stringResource(R.string.photo_remove)) }
                }
            }
            photoUri?.let { ParcelPhoto(it) }
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        item {
            Button(onClick = {
                val normalized = Detection.normalize(number)
                when {
                    normalized.isBlank() -> error = errTracking
                    allParcels.any { it.id != (id ?: -1) && Detection.isDuplicate(normalized, listOf(it.trackingNumber)) } ->
                        error = errDuplicate
                    else -> {
                        val eta = if (etaText.isBlank()) null else runCatching {
                            LocalDate.parse(etaText.trim()).atStartOfDay(ZoneId.systemDefault())
                                .toInstant().toEpochMilli()
                        }.getOrNull()
                        if (etaText.isNotBlank() && eta == null) { error = errEta; return@Button }
                        scope.launch {
                            val base = existing ?: ParcelEntity(name = "", trackingNumber = normalized, carrierId = carrierId)
                            val savedId = state.repo.save(base.copy(
                                name = name.ifBlank { Carriers.byId(carrierId).name },
                                trackingNumber = normalized, carrierId = carrierId,
                                direction = direction.name, notes = notes, labels = labels,
                                photoUri = photoUri, estimatedDelivery = eta), isNew = id == null)
                            state.screen = Screen.Detail(if (id != null) id else savedId)
                        }
                    }
                }
            }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_save)) }
        }
    }
}
