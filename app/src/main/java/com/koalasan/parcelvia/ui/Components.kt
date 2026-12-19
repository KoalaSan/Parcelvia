package com.koalasan.parcelvia.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.providers.Carriers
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
    AssistChip(onClick = {}, label = { Text(stringResource(statusLabelRes(status))) }, colors = colors)
}

@Composable
fun ParcelCard(parcel: ParcelEntity, onClick: () -> Unit) {
    val status = ParcelStatus.from(parcel.status)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(parcel.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${Carriers.byId(parcel.carrierId).name} · ${parcel.trackingNumber}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (parcel.favorite) Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.action_favorite),
                    tint = MaterialTheme.colorScheme.tertiary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(status)
                Text(
                    parcel.estimatedDelivery?.let { stringResource(R.string.eta, formatDate(it)) }
                        ?: stringResource(R.string.eta_none),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (status != ParcelStatus.UNKNOWN) {
                LinearProgressIndicator(progress = { status.progress }, modifier = Modifier.fillMaxWidth()
                    .height(6.dp).clip(RoundedCornerShape(3.dp)))
            }
            parcel.statusMessage?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
fun EmptyState(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary)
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
