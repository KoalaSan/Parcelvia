package com.koalasan.parcelvia.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.core.datastore.CardShapeMode
import com.koalasan.parcelvia.core.datastore.DensityMode
import com.koalasan.parcelvia.core.datastore.Personal
import com.koalasan.parcelvia.core.datastore.Settings
import com.koalasan.parcelvia.providers.Carriers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

fun statusLabelRes(status: ParcelStatus): Int = when (status) {
    ParcelStatus.INFO_RECEIVED -> R.string.status_info_received
    ParcelStatus.PENDING_PICKUP -> R.string.status_pending_pickup
    ParcelStatus.PICKED_UP -> R.string.status_picked_up
    ParcelStatus.IN_TRANSIT -> R.string.status_in_transit
    ParcelStatus.CUSTOMS -> R.string.status_customs
    ParcelStatus.DISTRIBUTION -> R.string.status_distribution
    ParcelStatus.OUT_FOR_DELIVERY -> R.string.status_out_for_delivery
    ParcelStatus.AVAILABLE_PICKUP -> R.string.status_available_pickup
    ParcelStatus.DELIVERED -> R.string.status_delivered
    ParcelStatus.FAILED -> R.string.status_failed
    ParcelStatus.DELAYED -> R.string.status_delayed
    ParcelStatus.ISSUE -> R.string.status_issue
    ParcelStatus.RETURNED -> R.string.status_returned
    ParcelStatus.UNKNOWN -> R.string.status_unknown
}

fun formatDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))
fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** Icono propio por estado, mismo estilo en tarjetas, detalle y calendario. */
fun statusIcon(status: ParcelStatus) = when (status) {
    ParcelStatus.INFO_RECEIVED -> PIcons.Info
    ParcelStatus.PENDING_PICKUP -> PIcons.Clock
    ParcelStatus.PICKED_UP -> PIcons.BoxOpen
    ParcelStatus.IN_TRANSIT -> PIcons.Truck
    ParcelStatus.CUSTOMS -> PIcons.Globe
    ParcelStatus.DISTRIBUTION -> PIcons.Pin
    ParcelStatus.OUT_FOR_DELIVERY -> PIcons.Truck
    ParcelStatus.AVAILABLE_PICKUP -> PIcons.Pin
    ParcelStatus.DELIVERED -> PIcons.CheckCircle
    ParcelStatus.FAILED, ParcelStatus.ISSUE -> PIcons.Warning
    ParcelStatus.DELAYED -> PIcons.Clock
    ParcelStatus.RETURNED -> PIcons.Refresh
    ParcelStatus.UNKNOWN -> PIcons.Parcel
}

@Composable
fun StatusChip(status: ParcelStatus) {
    val colors = when {
        status == ParcelStatus.DELIVERED -> AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer)
        status.isIssue -> AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.errorContainer)
        status == ParcelStatus.OUT_FOR_DELIVERY -> AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        else -> AssistChipDefaults.assistChipColors()
    }
    AssistChip(onClick = {}, label = { Text(stringResource(statusLabelRes(status))) }, colors = colors,
        leadingIcon = { Icon(statusIcon(status), contentDescription = null, Modifier.size(16.dp)) },
        border = null)
}

@Composable
fun Avatar(name: String, colorArgb: Int, size: Int = 48) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color(colorArgb)),
        contentAlignment = Alignment.Center) {
        Text(Personal.initialOf(name), color = Color.White,
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CarrierAvatar(carrierId: String, carrierName: String, settings: Settings, size: Int = 40) {
    val custom = Personal.parseCarrierColors(settings.carrierColors)[carrierId]
    Box(Modifier.size(size.dp).clip(CircleShape)
        .background(custom?.let { Color(it) } ?: MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center) {
        Text(Personal.initialOf(carrierName),
            color = if (custom != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CardPhotoThumb(uriString: String) {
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
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop)
    }
}

@Composable
fun ParcelCard(parcel: ParcelEntity, settings: Settings = Settings(),
    onQuick: ((String) -> Unit)? = null, onClick: () -> Unit) {
    val status = ParcelStatus.from(parcel.status)
    val carrier = Carriers.byId(parcel.carrierId)
    val compact = settings.density == DensityMode.COMPACT
    val shape = when (settings.cardShape) {
        CardShapeMode.ROUNDED -> RoundedCornerShape(20.dp)
        CardShapeMode.SQUARE -> RoundedCornerShape(4.dp)
        CardShapeMode.PILL -> RoundedCornerShape(32.dp)
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (settings.cardShowPhoto && parcel.photoUri != null) {
                    CardPhotoThumb(parcel.photoUri)
                } else if (settings.cardShowCarrier) {
                    CarrierAvatar(parcel.carrierId, carrier.name, settings)
                }
                Column(Modifier.weight(1f)) {
                    Text(parcel.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (settings.cardShowCarrier) {
                        Text("${carrier.name} · ${parcel.trackingNumber}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(parcel.trackingNumber, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (parcel.favorite) Icon(PIcons.StarFilled, contentDescription = stringResource(R.string.action_favorite),
                    tint = MaterialTheme.colorScheme.tertiary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(status)
                if (settings.cardShowEta) {
                    Text(
                        parcel.estimatedDelivery?.let { stringResource(R.string.eta, formatDate(it)) }
                            ?: stringResource(R.string.eta_none),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (settings.cardShowLabels && parcel.labelList.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    parcel.labelList.take(3).forEach { label ->
                        AssistChip(onClick = {}, label = { Text(label) })
                    }
                }
            }
            if (settings.cardShowProgress && status != ParcelStatus.UNKNOWN) {
                LinearProgressIndicator(progress = { status.progress }, modifier = Modifier.fillMaxWidth()
                    .height(6.dp).clip(RoundedCornerShape(3.dp)))
            }
            parcel.statusMessage?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            if (onQuick != null) {
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    if (carrier.trackingUrl(parcel.trackingNumber) != null) {
                        IconButton(onClick = { onQuick("open") }) {
                            Icon(PIcons.External,
                                contentDescription = stringResource(R.string.action_open_carrier))
                        }
                    }
                    IconButton(onClick = { onQuick("delivered") }) {
                        Icon(PIcons.CheckCircle,
                            contentDescription = stringResource(R.string.action_mark_delivered))
                    }
                    IconButton(onClick = { onQuick("archive") }) {
                        Icon(PIcons.Archive,
                            contentDescription = stringResource(R.string.action_archive))
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp)) {
        if (icon != null) {
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(84.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center) {
            Icon(PIcons.Parcel, contentDescription = null, modifier = Modifier.size(42.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SkeletonList() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(0.35f, 0.8f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "alpha")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
        repeat(4) {
            Box(Modifier.fillMaxWidth().height(96.dp).alpha(alpha)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant))
        }
    }
}
