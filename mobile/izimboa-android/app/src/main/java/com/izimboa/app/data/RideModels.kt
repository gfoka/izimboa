package com.izimboa.app.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Course (décision 83) : trajets immédiats et location de véhicules. C'est le serveur qui ouvre ou ferme chaque service. */

@Serializable
data class RideConfig(
    val ridesOpen: Boolean = false, val rentalsOpen: Boolean = false, val testing: Boolean = false, val eat: String = "HIDDEN", val categories: List<String> = emptyList(),
) {
    val open get() = ridesOpen || rentalsOpen
}

// ---- Trajets ----

@Serializable
data class RideQuoteBody(val pickup: LatLng, val dropoff: LatLng)

@Serializable
data class RideOption(val category: String, val priceXaf: Long)

@Serializable
data class RideQuote(val distanceMeters: Int, val options: List<RideOption> = emptyList())

@Serializable
data class NewRide(
    val category: String, val pickup: LatLng, val pickupAddress: String, val dropoff: LatLng, val dropoffAddress: String,
    val note: String? = null, val name: String? = null, val phone: String? = null, val expectedPriceXaf: Long,
)

@Serializable
data class RidePlace(val lat: Double, val lng: Double, val address: String)

@Serializable
data class RideDriver(
    val name: String? = null, val phone: String? = null, val vehicle: String? = null, val color: String? = null,
    val plate: String? = null, val rating: Double? = null,
)

@Serializable
data class Ride(
    val id: String, val reference: String, val category: String, val status: String, val pickup: RidePlace, val dropoff: RidePlace,
    val note: String? = null, val distanceMeters: Int = 0, val priceXaf: Long = 0, val startCode: String? = null, val driver: RideDriver? = null,
    val canCancel: Boolean = false, val cancelledBy: String? = null, val cancelReason: String? = null, val stars: Int? = null,
    val createdAt: String? = null,
) {
    val active get() = status in ACTIVE
    val label get() = when (status) {
        "REQUESTED" -> "Recherche d'un chauffeur"
        "ACCEPTED" -> "Votre chauffeur arrive"
        "ARRIVED" -> "Votre chauffeur est là"
        "ONGOING" -> "En route"
        "COMPLETED" -> "Trajet terminé"
        "NO_DRIVER" -> "Aucun chauffeur disponible"
        else -> if (cancelledBy == "DRIVER") "Annulé par le chauffeur" else "Annulé"
    }

    companion object {
        val ACTIVE = setOf("REQUESTED", "ACCEPTED", "ARRIVED", "ONGOING")
    }
}

@Serializable
data class RatingBody(val stars: Int, val comment: String? = null)

fun categoryName(category: String) = if (category == "MOTO") "Moto" else "Voiture"

// ---- Location ----

enum class RentalUnit(val one: String, val many: String, val max: Int) {
    HOUR("heure", "heures", 72), DAY("jour", "jours", 90), MONTH("mois", "mois", 12);

    fun duration(n: Int) = "$n ${if (n > 1) many else one}"
}

private val DOUALA_TIME: ZoneId = ZoneId.of("Africa/Douala")

/** Quand et pour combien de temps : choisi une fois, gardé du catalogue jusqu'à la demande. */
data class RentalPeriod(val unit: RentalUnit = RentalUnit.DAY, val quantity: Int = 1, val date: LocalDate = LocalDate.now().plusDays(1), val hour: Int = 8) {
    val startAt: Instant get() = date.atTime(hour, 0).atZone(DOUALA_TIME).toInstant()
    val past get() = startAt.isBefore(Instant.now().minus(Duration.ofMinutes(50)))
}

/** driverOption : OPTIONAL (au choix du client), REQUIRED (toujours avec chauffeur), NEVER (sans chauffeur). */
@Serializable
data class RentalCar(
    val id: String, val name: String, val description: String? = null, val city: String, val seats: Int? = null, val category: String? = null,
    val year: Int? = null, val transmission: String? = null, val airConditioning: Boolean? = null, val driverOption: String = "OPTIONAL",
    val hourPriceXaf: Long? = null, val dayPriceXaf: Long? = null, val monthPriceXaf: Long? = null,
    val driverHourXaf: Long? = null, val driverDayXaf: Long? = null, val driverMonthXaf: Long? = null,
    val availableFrom: String? = null, val availableTo: String? = null, val hasPhoto: Boolean = false,
) {
    fun price(unit: RentalUnit) = when (unit) { RentalUnit.HOUR -> hourPriceXaf; RentalUnit.DAY -> dayPriceXaf; RentalUnit.MONTH -> monthPriceXaf }
    fun driverPrice(unit: RentalUnit) = when (unit) { RentalUnit.HOUR -> driverHourXaf; RentalUnit.DAY -> driverDayXaf; RentalUnit.MONTH -> driverMonthXaf }

    /** Estimation ; null = sur devis (un prix manque). Izimboa confirme toujours le prix avant l'accord du client. */
    fun estimate(unit: RentalUnit, quantity: Int, withDriver: Boolean): Long? {
        val car = price(unit) ?: return null
        val driver = if (withDriver) driverPrice(unit) ?: return null else 0
        return (car + driver) * quantity
    }

    /** « Berline · 5 places · Automatique · Climatisée ». */
    val features get() = listOfNotNull(
        CarTypes.categories[category], seats?.let { "$it places" }, CarTypes.transmissions[transmission],
        if (airConditioning == true) "Climatisée" else null, year?.toString(),
    ).joinToString(" · ")
}

object CarTypes {
    val categories = linkedMapOf("citadine" to "Citadine", "berline" to "Berline", "suv" to "SUV / 4x4", "pickup" to "Pick-up", "van" to "Van / minibus")
    val transmissions = linkedMapOf("manual" to "Manuelle", "automatic" to "Automatique")
    val driverOptions = linkedMapOf("OPTIONAL" to "Au choix", "REQUIRED" to "Avec chauffeur", "NEVER" to "Sans chauffeur")
    val cities = listOf("Douala", "Yaoundé")
}

@Serializable
data class NewRental(
    val vehicleId: String? = null, val unit: String, val quantity: Int, val startAt: String, val withDriver: Boolean,
    val driverName: String? = null, val driverPermit: String? = null, val pickupAddress: String, val note: String? = null,
    val name: String? = null, val phone: String? = null,
)

@Serializable
data class DrivenBy(val name: String, val permit: String? = null, val phone: String? = null)

@Serializable
data class Rental(
    val id: String, val reference: String, val vehicleId: String? = null, val vehicleName: String? = null, val unit: String, val quantity: Int,
    val startAt: String, val endAt: String, val withDriver: Boolean = false, val drivenBy: DrivenBy? = null, val pickupAddress: String? = null,
    val note: String? = null, val estimateXaf: Long? = null, val status: String, val priceXaf: Long? = null, val depositXaf: Long? = null,
    val conditions: String? = null, val reason: String? = null, val createdAt: String? = null,
) {
    val label get() = when (status) {
        "REQUESTED" -> "Demande envoyée"
        "PROPOSED" -> "Offre à accepter"
        "ACCEPTED" -> "Location confirmée"
        "COMPLETED" -> "Terminée"
        "DECLINED" -> "Refusée"
        else -> "Annulée"
    }
    val duration get() = RentalUnit.entries.firstOrNull { it.name == unit }?.duration(quantity) ?: "$quantity"
}

// ---- Proposer sa voiture ----

@Serializable
data class CarBody(
    val name: String, val description: String? = null, val city: String, val seats: Int? = null, val category: String? = null, val year: Int? = null,
    val transmission: String? = null, val airConditioning: Boolean? = null, val plate: String, val driverOption: String,
    val hourPriceXaf: Long? = null, val dayPriceXaf: Long? = null, val monthPriceXaf: Long? = null,
    val driverHourXaf: Long? = null, val driverDayXaf: Long? = null, val driverMonthXaf: Long? = null,
    val availableFrom: String, val availableTo: String, val active: Boolean = true, val ownerName: String? = null, val ownerPhone: String? = null,
)

/** status : DRAFT (photos à ajouter), PENDING (vérification), APPROVED (dans le catalogue), REFUSED (à corriger). */
@Serializable
data class OwnedCar(
    val id: String, val name: String, val description: String? = null, val city: String, val seats: Int? = null, val category: String? = null,
    val year: Int? = null, val transmission: String? = null, val airConditioning: Boolean? = null, val plate: String? = null,
    val driverOption: String = "OPTIONAL", val hourPriceXaf: Long? = null, val dayPriceXaf: Long? = null, val monthPriceXaf: Long? = null,
    val driverHourXaf: Long? = null, val driverDayXaf: Long? = null, val driverMonthXaf: Long? = null,
    val availableFrom: String? = null, val availableTo: String? = null, val status: String, val reason: String? = null, val active: Boolean = true,
    val photos: List<String> = emptyList(), val missingPhotos: List<String> = emptyList(), val ownerName: String? = null, val ownerPhone: String? = null,
) {
    val label get() = when {
        status == "DRAFT" -> "À compléter"
        status == "PENDING" -> "En vérification"
        status == "REFUSED" -> "À corriger"
        !active -> "En pause"
        else -> "En ligne"
    }
}
