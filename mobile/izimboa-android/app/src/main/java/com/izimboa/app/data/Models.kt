package com.izimboa.app.data

import kotlinx.serialization.Serializable

/** Formats de l'API Izimboa Delivery (mêmes champs que l'espace vendeur web). */

@Serializable
data class LatLng(val lat: Double, val lng: Double)

@Serializable
data class Place(val name: String, val detail: String = "", val lat: Double, val lng: Double)

@Serializable
data class Quote(
    val currency: String = "XAF",
    val distanceKm: Double = 0.0,
    val onRequest: Boolean = false,
    val basePrice: Long = 0,
    val expressSurcharge: Long = 0,
    val codCommission: Long = 0,
    val total: Long = 0,
)

@Serializable
data class QuoteBody(val pickup: LatLng, val dropoff: LatLng, val express: Boolean, val codAmount: Long)

@Serializable
data class NewDelivery(
    val pickup: LatLng,
    val pickupAddress: String,
    val pickupLandmark: String? = null,
    val pickupPhone: String,
    val dropoff: LatLng,
    val dropoffAddress: String,
    val dropoffLandmark: String? = null,
    val recipientName: String,
    val recipientPhone: String,
    val packageDescription: String? = null,
    val express: Boolean = false,
    val codAmount: Long = 0,
    val dropoffByClient: Boolean = false,
)

@Serializable
data class Stop(val lat: Double, val lng: Double, val address: String? = null, val landmark: String? = null)

@Serializable
data class Pricing(
    val currency: String = "XAF",
    val basePrice: Long = 0,
    val expressSurcharge: Long = 0,
    val codAmount: Long = 0,
    val codCommission: Long = 0,
    val totalFee: Long = 0,
    val feePayment: String? = null,
    val returnFee: Long? = null,
    val sellerPayout: Long = 0,
)

@Serializable
data class Event(val status: String, val at: String, val note: String? = null)

@Serializable
data class Delivery(
    val id: String,
    val reference: String,
    val status: String,
    val trackingUrl: String? = null,
    val pickup: Stop,
    val pickupPhone: String? = null,
    val dropoff: Stop,
    val recipientName: String? = null,
    val recipientPhone: String? = null,
    val packageDescription: String? = null,
    val express: Boolean = false,
    val distanceKm: Double? = null,
    val pricing: Pricing = Pricing(),
    val handoverCode: String? = null,
    val courierId: String? = null,
    val createdAt: String? = null,
    val timeline: List<Event> = emptyList(),
    val dropoffState: String? = null,
)

@Serializable
data class DeliverySummary(
    val id: String,
    val reference: String,
    val status: String,
    val dropoffAddress: String? = null,
    val recipientName: String? = null,
    val express: Boolean = false,
    val codAmount: Long = 0,
    val totalFee: Long = 0,
    val createdAt: String? = null,
)

@Serializable
data class LivePosition(val lat: Double, val lng: Double, val accuracyMeters: Double? = null, val at: String? = null)

@Serializable
data class ReasonBody(val reason: String)

@Serializable
data class ResolveBody(val text: String)

/** Étapes d'une livraison, avec le libellé montré à l'expéditeur. */
object Statuses {
    val label = mapOf(
        "CREATED" to "Recherche d'un livreur",
        "ASSIGNED" to "Livreur en route vers le colis",
        "PICKED_UP" to "Colis ramassé",
        "IN_TRANSIT" to "En route vers le destinataire",
        "DELIVERED" to "Livré",
        "FAILED" to "Remise impossible",
        "RETURNED" to "Retourné",
        "CANCELLED" to "Annulée",
    )
    /** Libellés courts pour les étiquettes des listes. */
    val short = mapOf(
        "CREATED" to "Recherche", "ASSIGNED" to "Livreur trouvé", "PICKED_UP" to "Ramassé", "IN_TRANSIT" to "En route",
        "DELIVERED" to "Livré", "FAILED" to "Échec", "RETURNED" to "Retourné", "CANCELLED" to "Annulée",
    )
    val progress = listOf("CREATED", "ASSIGNED", "PICKED_UP", "IN_TRANSIT", "DELIVERED")
    val final = setOf("DELIVERED", "RETURNED", "CANCELLED")
    /** L'expéditeur peut encore annuler (gratuitement) tant que le colis n'est pas ramassé. */
    val cancellable = setOf("CREATED", "ASSIGNED")

    fun of(status: String) = label[status] ?: status
}
