package com.koalasan.parcelvia.providers

import com.koalasan.parcelvia.core.model.CarrierClass
import com.koalasan.parcelvia.core.model.ParcelStatus
import com.koalasan.parcelvia.detection.StatusNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class TrackingEventData(
    val timestamp: Long, val status: ParcelStatus, val title: String,
    val description: String? = null, val location: String? = null,
)

data class TrackingResult(
    val status: ParcelStatus, val message: String?, val estimatedDelivery: Long?,
    val lastLocation: String?, val events: List<TrackingEventData>,
)

sealed interface ProviderOutcome {
    data class Success(val result: TrackingResult) : ProviderOutcome
    /** No verified automatic lookup (yet) or no user API key: keep known state. */
    data class Unavailable(val reason: Reason) : ProviderOutcome
    data class Failure(val message: String) : ProviderOutcome
    enum class Reason { NOT_VERIFIED, NO_API_KEY }
}

/** One independent provider per carrier; adding a carrier never touches the core. */
interface TrackingProvider {
    val carrier: Carrier
    suspend fun track(number: String, apiKey: String?): ProviderOutcome
}

/** Default for pending/incompatible carriers: honest manual mode + official link. */
class ManualProvider(override val carrier: Carrier) : TrackingProvider {
    override suspend fun track(number: String, apiKey: String?) =
        ProviderOutcome.Unavailable(ProviderOutcome.Reason.NOT_VERIFIED)
}

/**
 * DHL Shipment Tracking (official API, user's own key — BYOK). Parsed defensively:
 * anything unexpected is a Failure, never invented data. LIMITED until verified
 * with a real key/number; without a key it reports NO_API_KEY.
 */
class DhlProvider(override val carrier: Carrier) : TrackingProvider {
    override suspend fun track(number: String, apiKey: String?): ProviderOutcome {
        if (apiKey.isNullOrBlank()) return ProviderOutcome.Unavailable(ProviderOutcome.Reason.NO_API_KEY)
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://api-eu.dhl.com/track/shipments?trackingNumber=" +
                    java.net.URLEncoder.encode(number, "UTF-8"))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    setRequestProperty("DHL-API-Key", apiKey)
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 15_000; readTimeout = 15_000
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.readText().orEmpty()
                if (code !in 200..299) return@runCatching ProviderOutcome.Failure("HTTP $code")
                parse(body)
            }.getOrElse { ProviderOutcome.Failure(it.message ?: "network") }
        }
    }

    internal fun parse(body: String): ProviderOutcome {
        val root = Json.parseToJsonElement(body).jsonObject
        val shipment = root["shipments"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: return ProviderOutcome.Failure("empty")
        val statusObj = shipment["status"]?.jsonObject
        val message = statusObj?.get("description")?.jsonPrimitive?.content
        val eta = shipment["estimatedTimeOfDelivery"]?.jsonPrimitive?.content
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        val events = shipment["events"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val desc = o["description"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val ts = o["timestamp"]?.jsonPrimitive?.content
                ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                ?: return@mapNotNull null
            val loc = o["location"]?.jsonObject?.get("address")?.jsonObject
                ?.get("addressLocality")?.jsonPrimitive?.content
            TrackingEventData(ts, StatusNormalizer.normalize(desc), desc, null, loc)
        }?.sortedBy { it.timestamp } ?: emptyList()
        val status = events.lastOrNull()?.status?.takeIf { it != ParcelStatus.UNKNOWN }
            ?: StatusNormalizer.normalize(message)
        return ProviderOutcome.Success(
            TrackingResult(status, message, eta, events.lastOrNull()?.location, events))
    }
}

object ProviderRegistry {
    private val providers: Map<String, TrackingProvider> = Carriers.all.associate { carrier ->
        carrier.id to when (carrier.id) {
            "dhl" -> DhlProvider(carrier)
            // UPS/FedEx official APIs need OAuth client credentials; stored keys are
            // kept for a future verified implementation. No fake success meanwhile.
            else -> ManualProvider(carrier)
        }
    }
    fun forCarrier(id: String): TrackingProvider =
        providers[id] ?: ManualProvider(Carriers.byId(id))
    fun classification(id: String): CarrierClass = Carriers.byId(id).classification
}
