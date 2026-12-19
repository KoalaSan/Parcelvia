package com.koalasan.parcelvia.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.*
import androidx.glance.GlanceTheme
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.koalasan.parcelvia.MainActivity
import com.koalasan.parcelvia.R
import com.koalasan.parcelvia.core.db.ParcelEntity
import com.koalasan.parcelvia.core.db.ParcelviaDb
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.providers.Carriers
import com.koalasan.parcelvia.ui.formatDate
import com.koalasan.parcelvia.ui.statusLabelRes
import kotlinx.coroutines.flow.first

private suspend fun activeParcels(context: Context): List<ParcelEntity> =
    ParcelviaDb.get(context).dao().observeAll().first()
        .filter { !it.archived && !ParcelStatus.from(it.status).isFinal }

@Composable
private fun WidgetShell(context: Context, seedColor: Int = 0, content: @Composable () -> Unit) {
    Column(
        GlanceModifier.fillMaxSize().cornerRadius(24.dp)
            .background(if (seedColor != 0) androidx.glance.unit.ColorProvider(androidx.compose.ui.graphics.Color(seedColor)) else GlanceTheme.colors.primary)
            .clickable(actionStartActivity<MainActivity>()).padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_parcel_white), contentDescription = null,
                modifier = GlanceModifier.size(20.dp))
            Spacer(GlanceModifier.width(6.dp))
            WhiteText(context.getString(R.string.app_name), 12, bold = true)
        }
        Spacer(GlanceModifier.height(8.dp))
        content()
    }
}

@Composable
private fun WhiteText(text: String, size: Int = 14, bold: Boolean = false) {
    Text(text, style = TextStyle(color = GlanceTheme.colors.onPrimary,
        fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
}

private fun parcelLine(context: Context, parcel: ParcelEntity): String {
    val status = context.getString(statusLabelRes(ParcelStatus.from(parcel.status)))
    val eta = parcel.estimatedDelivery?.let { " · " + formatDate(it) } ?: ""
    return "${parcel.name} — $status$eta"
}

class NextParcelWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val parcels = activeParcels(context)
        val seed = runCatching { com.koalasan.parcelvia.core.datastore.SettingsStore(context).settings.first().seedColor }.getOrDefault(0)
        val next = parcels.filter { it.estimatedDelivery != null }.minByOrNull { it.estimatedDelivery!! }
            ?: parcels.firstOrNull()
        provideContent {
            WidgetShell(context, seed) {
                WhiteText(context.getString(R.string.widget_next), 12, bold = true)
                Spacer(GlanceModifier.height(6.dp))
                if (next == null) WhiteText(context.getString(R.string.widget_empty))
                else {
                    WhiteText(next.name, 17, bold = true)
                    WhiteText(Carriers.byId(next.carrierId).name, 12)
                    WhiteText(parcelLine(context, next), 12)
                }
            }
        }
    }
}
class NextParcelWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NextParcelWidget()
}

class SummaryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val parcels = activeParcels(context)
        val seed = runCatching { com.koalasan.parcelvia.core.datastore.SettingsStore(context).settings.first().seedColor }.getOrDefault(0)
        val out = parcels.count { ParcelStatus.from(it.status) == ParcelStatus.OUT_FOR_DELIVERY }
        val issues = parcels.count { ParcelStatus.from(it.status).isIssue }
        provideContent {
            WidgetShell(context, seed) {
                WhiteText(context.getString(R.string.widget_summary), 13, bold = true)
                Spacer(GlanceModifier.height(6.dp))
                WhiteText(context.getString(R.string.widget_active_count, parcels.size), 20, bold = true)
                WhiteText("${context.getString(R.string.home_out_for_delivery)}: $out · " +
                    "${context.getString(R.string.home_issues)}: $issues", 12)
                parcels.take(2).forEach { WhiteText(parcelLine(context, it), 12) }
            }
        }
    }
}
class SummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = SummaryWidget()
}

class ListWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val parcels = activeParcels(context)
        val seed = runCatching { com.koalasan.parcelvia.core.datastore.SettingsStore(context).settings.first().seedColor }.getOrDefault(0)
        provideContent {
            WidgetShell(context, seed) {
                WhiteText(context.getString(R.string.widget_list), 14, bold = true)
                Spacer(GlanceModifier.height(8.dp))
                if (parcels.isEmpty()) WhiteText(context.getString(R.string.widget_empty))
                parcels.take(6).forEach { parcel ->
                    WhiteText(parcel.name, 14, bold = true)
                    WhiteText("${Carriers.byId(parcel.carrierId).name} · " +
                        context.getString(statusLabelRes(ParcelStatus.from(parcel.status))), 12)
                    Spacer(GlanceModifier.height(6.dp))
                }
            }
        }
    }
}
class ListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ListWidget()
}
