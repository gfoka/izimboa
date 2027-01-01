package com.izimboa.app.data

import kotlinx.serialization.Serializable

/** Manger (décision 89) : restaurants, carte et commandes suivies en direct. */

/** [testing] : fermé au public, ouvert à l'équipe Izimboa pour les essais. */
@Serializable
data class FoodConfig(val open: Boolean = false, val testing: Boolean = false)

@Serializable
data class Restaurant(
    val id: String, val name: String, val cuisine: String? = null, val description: String? = null, val address: String = "", val open: Boolean = false,
    val prepMinutes: Int = 20, val photo: String? = null, val rating: Double? = null, val ratingCount: Long = 0,
    val distanceMeters: Int? = null, val deliveryFeeXaf: Long? = null,
)

@Serializable
data class Dish(
    val id: String, val section: String, val name: String, val description: String? = null, val priceXaf: Long, val available: Boolean = true, val photo: String? = null,
)

@Serializable
data class RestaurantMenu(val restaurant: Restaurant, val dishes: List<Dish> = emptyList())

/** Ce que le client a choisi dans un restaurant : plat, quantité. */
data class Basket(val menu: RestaurantMenu, val quantities: Map<String, Int> = emptyMap()) {
    val lines get() = menu.dishes.mapNotNull { d -> quantities[d.id]?.takeIf { it > 0 && d.available }?.let { d to it } }
    val count get() = lines.sumOf { it.second }
    val mealsXaf get() = lines.sumOf { it.first.priceXaf * it.second }
    val totalXaf get() = menu.restaurant.deliveryFeeXaf?.let { mealsXaf + it }

    fun with(dishId: String, quantity: Int) = copy(quantities = quantities + (dishId to quantity.coerceIn(0, 20)))
}

@Serializable
data class OrderItem(val dishId: String, val quantity: Int, val note: String? = null)

@Serializable
data class NewFoodOrder(
    val restaurantId: String, val items: List<OrderItem>, val dropoff: LatLng, val dropoffAddress: String, val dropoffLandmark: String? = null,
    val note: String? = null, val name: String? = null, val phone: String? = null, val expectedTotalXaf: Long,
)

@Serializable
data class OrderPlace(val name: String, val phone: String? = null, val lat: Double, val lng: Double, val address: String = "")

@Serializable
data class OrderLine(val name: String, val quantity: Int, val priceXaf: Long, val note: String? = null)

@Serializable
data class OrderCourier(val name: String? = null, val phone: String? = null)

@Serializable
data class FoodOrder(
    val id: String, val reference: String, val version: Long = 0, val status: String, val restaurant: OrderPlace, val lines: List<OrderLine> = emptyList(),
    val mealsXaf: Long = 0, val deliveryFeeXaf: Long = 0, val totalXaf: Long = 0, val dropoff: Stop, val note: String? = null,
    val deliveryStep: String = "NONE", val courier: OrderCourier? = null, val handoverCode: String? = null, val canCancel: Boolean = false,
    val endedBy: String? = null, val reason: String? = null, val stars: Int? = null, val createdAt: String? = null, val readyAt: String? = null,
) {
    val active get() = status in ACTIVE
    val label get() = when (status) {
        "SENT" -> "Le restaurant va répondre"
        "ACCEPTED" -> "En préparation"
        "READY" -> "Votre repas est prêt"
        "ON_THE_WAY" -> if (deliveryStep == "FAILED") "Le livreur ne vous trouve pas" else "En route vers vous"
        "DELIVERED" -> "Livré, bon appétit"
        "REFUSED" -> "Refusée par le restaurant"
        "MISSED" -> "Le restaurant n'a pas répondu"
        "NOT_DELIVERED" -> "Non livrée"
        else -> if (endedBy == "CLIENT") "Annulée" else "Annulée par le restaurant".takeIf { endedBy == "RESTAURANT" } ?: "Annulée par Izimboa"
    }

    companion object {
        val ACTIVE = setOf("SENT", "ACCEPTED", "READY", "ON_THE_WAY")
    }
}
