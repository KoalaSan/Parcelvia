package com.koalasan.parcelvia.core.model

/** Universal parcel stages. The carrier's original message is always kept alongside. */
enum class ParcelStatus(val progress: Float) {
    INFO_RECEIVED(0.08f), PENDING_PICKUP(0.15f), PICKED_UP(0.25f), IN_TRANSIT(0.45f),
    CUSTOMS(0.55f), DISTRIBUTION(0.65f), OUT_FOR_DELIVERY(0.85f), AVAILABLE_PICKUP(0.9f),
    DELIVERED(1f), FAILED(0.85f), DELAYED(0.5f), ISSUE(0.5f), RETURNED(1f), UNKNOWN(0f);
    val isFinal get() = this == DELIVERED || this == RETURNED
    val isIssue get() = this == FAILED || this == DELAYED || this == ISSUE
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: UNKNOWN }
}

enum class Direction { INCOMING, SENT, RETURN;
    companion object { fun from(name: String?) = entries.firstOrNull { it.name == name } ?: INCOMING } }

/** Honest support classification; never claim a carrier works before verifying it. */
enum class CarrierClass { OPERATIVE, LIMITED, PENDING, INCOMPATIBLE }
