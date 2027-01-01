package com.izimboa.app.data

import com.izimboa.app.BuildConfig
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync

/** Erreur lisible par l'utilisateur (message en français venant de l'API, ou générique). */
class ApiException(val status: Int, val code: String?, message: String) : Exception(message)

/**
 * Client de l'API Izimboa (api.izimboa.com), le même que l'espace vendeur web.
 * Réseau mobile instable : délais courts ; l'écran propose de réessayer.
 */
class Api(private val token: suspend () -> String?) {

    val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    /** Photos : plus de temps sur un réseau mobile lent. */
    private val upload = http.newBuilder().writeTimeout(90, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    /** Suivi en direct : le serveur répond dès qu'il y a du nouveau, au plus tard après 25 secondes. */
    private val waiting = http.newBuilder().readTimeout(40, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    // ---- Lieux et prix (publics) ----

    suspend fun places(query: String, near: LatLng?, quick: Boolean): List<Place> {
        val q = URLEncoder.encode(query, "UTF-8")
        val nearParams = near?.let { "&lat=${it.lat}&lng=${it.lng}" } ?: ""
        return call("GET", "/v1/delivery/places?q=$q$nearParams${if (quick) "&quick=true" else ""}", auth = false) ?: emptyList()
    }

    /** Coordonnées d'une localisation collée (lien Google Maps ou WhatsApp, coordonnées). */
    suspend fun resolveLocation(text: String): LatLng = call("POST", "/v1/delivery/locations/resolve", json.encodeToString(ResolveBody(text)))!!

    suspend fun quote(body: QuoteBody): Quote = call("POST", "/v1/delivery/quotes", json.encodeToString(body), auth = false)!!

    // ---- Mes envois ----

    /** [idempotencyKey] : la même clé ne crée jamais deux livraisons (double appui, réseau qui coupe). */
    suspend fun create(body: NewDelivery, idempotencyKey: String = UUID.randomUUID().toString()): Delivery =
        call("POST", "/v1/delivery/deliveries", json.encodeToString(body), headers = mapOf("Idempotency-Key" to idempotencyKey))!!

    suspend fun mine(): List<DeliverySummary> = call("GET", "/v1/delivery/deliveries?scope=SENT") ?: emptyList()
    suspend fun delivery(id: String): Delivery = call("GET", "/v1/delivery/deliveries/$id")!!
    suspend fun courierPosition(id: String): LivePosition? = call("GET", "/v1/delivery/deliveries/$id/courier-position")
    suspend fun cancel(id: String): Delivery =
        call("POST", "/v1/delivery/deliveries/$id/cancel", json.encodeToString(ReasonBody("Annulée depuis l'application Izimboa")))!!

    /** Suppression définitive de son compte et de ses données (décision 87). */
    suspend fun deleteAccount() { call<JsonObject>("DELETE", "/v1/me") }

    // ---- Course : trajets (décision 83) ----

    /** Services ouverts, décidé par le serveur. Avec la session : l'équipe voit un service encore en essai. */
    suspend fun rideConfig(): RideConfig = call("GET", "/v1/rides/config")!!
    suspend fun rideQuote(body: RideQuoteBody): RideQuote = call("POST", "/v1/rides/quotes", json.encodeToString(body))!!
    suspend fun createRide(body: NewRide, idempotencyKey: String): Ride =
        call("POST", "/v1/rides", json.encodeToString(body), headers = mapOf("Idempotency-Key" to idempotencyKey))!!
    suspend fun rides(): List<Ride> = call("GET", "/v1/rides") ?: emptyList()
    suspend fun ride(id: String): Ride = call("GET", "/v1/rides/$id")!!
    suspend fun driverPosition(id: String): LivePosition? = call("GET", "/v1/rides/$id/driver-position")
    suspend fun cancelRide(id: String): Ride = call("POST", "/v1/rides/$id/cancel", json.encodeToString(ReasonBody("Annulé depuis l'application Izimboa")))!!
    suspend fun rateRide(id: String, body: RatingBody): Ride = call("POST", "/v1/rides/$id/rating", json.encodeToString(body))!!

    // ---- Course : location ----

    /** Véhicules libres du début à la fin de la période. */
    suspend fun cars(period: RentalPeriod, city: String?): List<RentalCar> {
        val cityParam = city?.let { "&city=" + URLEncoder.encode(it, "UTF-8") } ?: ""
        return call("GET", "/v1/rentals/vehicles?unit=${period.unit.name}&quantity=${period.quantity}&startAt=${period.startAt}$cityParam") ?: emptyList()
    }

    /** Photo publique (véhicule, restaurant, plat) ; null si elle n'a pas pu être chargée (l'écran montre un dessin). */
    suspend fun photo(path: String): ByteArray? = runCatching {
        http.newCall(Request.Builder().url(BuildConfig.API_URL + path).build()).executeAsync()
            .use { if (it.isSuccessful) it.body.bytes() else null }
    }.getOrNull()

    suspend fun createRental(body: NewRental, idempotencyKey: String): Rental =
        call("POST", "/v1/rentals", json.encodeToString(body), headers = mapOf("Idempotency-Key" to idempotencyKey))!!
    suspend fun rentals(): List<Rental> = call("GET", "/v1/rentals") ?: emptyList()
    suspend fun rental(id: String): Rental = call("GET", "/v1/rentals/$id")!!
    suspend fun acceptRental(id: String): Rental = call("POST", "/v1/rentals/$id/accept", "{}")!!
    suspend fun cancelRental(id: String): Rental = call("POST", "/v1/rentals/$id/cancel", "{}")!!

    // ---- Course : proposer sa voiture ----

    suspend fun myCars(): List<OwnedCar> = call("GET", "/v1/rentals/mine") ?: emptyList()
    suspend fun saveCar(id: String?, body: CarBody): OwnedCar =
        if (id == null) call("POST", "/v1/rentals/mine", json.encodeToString(body))!! else call("PUT", "/v1/rentals/mine/$id", json.encodeToString(body))!!
    /** [kind] : VEHICLE, REGISTRATION (carte grise) ou OWNER_ID (pièce d'identité du propriétaire). */
    suspend fun uploadCarPhoto(id: String, kind: String, jpeg: ByteArray): OwnedCar {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("photo", "photo.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())).build()
        return call("POST", "/v1/rentals/mine/$id/photos/$kind", form = form)!!
    }
    suspend fun submitCar(id: String): OwnedCar = call("POST", "/v1/rentals/mine/$id/submit", "{}")!!

    // ---- Manger (décision 89) ----

    suspend fun foodConfig(): FoodConfig = call("GET", "/v1/food/config")!!
    /** Restaurants qui livrent à cette adresse, ouverts d'abord. */
    suspend fun restaurants(at: LatLng): List<Restaurant> = call("GET", "/v1/food/restaurants?lat=${at.lat}&lng=${at.lng}") ?: emptyList()
    suspend fun menu(id: String, at: LatLng): RestaurantMenu = call("GET", "/v1/food/restaurants/$id?lat=${at.lat}&lng=${at.lng}")!!
    suspend fun createOrder(body: NewFoodOrder, idempotencyKey: String): FoodOrder =
        call("POST", "/v1/food/orders", json.encodeToString(body), headers = mapOf("Idempotency-Key" to idempotencyKey))!!
    suspend fun foodOrders(): List<FoodOrder> = call("GET", "/v1/food/orders") ?: emptyList()
    /** [known] : version déjà affichée ; la réponse attend alors que la commande avance. */
    suspend fun foodOrder(id: String, known: Long? = null): FoodOrder =
        call("GET", "/v1/food/orders/$id" + (known?.let { "?wait=25&known=$it" } ?: ""), wait = known != null)!!
    suspend fun mealPosition(id: String): LivePosition? = call("GET", "/v1/food/orders/$id/courier-position")
    suspend fun cancelOrder(id: String): FoodOrder = call("POST", "/v1/food/orders/$id/cancel", "{}")!!
    suspend fun rateOrder(id: String, body: RatingBody): FoodOrder = call("POST", "/v1/food/orders/$id/rating", json.encodeToString(body))!!

    private suspend inline fun <reified T> call(
        method: String, path: String, body: String? = null, auth: Boolean = true, headers: Map<String, String> = emptyMap(), form: RequestBody? = null,
        wait: Boolean = false,
    ): T? {
        val req = Request.Builder()
            .url(BuildConfig.API_URL + path)
            .header("Accept", "application/json")
            .header("Accept-Language", "fr")
            .apply { if (auth) token()?.let { header("Authorization", "Bearer $it") } }
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .method(method, form ?: body?.toRequestBody(jsonType))
            .build()
        val response = try {
            (if (form != null) upload else if (wait) waiting else http).newCall(req).executeAsync()
        } catch (e: IOException) {
            throw ApiException(0, "network", "Pas de réseau. Vérifiez votre connexion et réessayez.")
        }
        response.use { res ->
            val text = res.body.string()
            if (res.isSuccessful) {
                if (res.code == 204 || text.isBlank()) return null
                return json.decodeFromString<T>(text)
            }
            val problem = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull()
            val code = problem?.get("code")?.jsonPrimitive?.content
            val detail = problem?.get("detail")?.jsonPrimitive?.content
            throw ApiException(res.code, code, when {
                code != null && detail != null -> detail
                res.code == 401 -> "Session expirée : reconnectez-vous."
                res.code == 403 -> "Cette action n'est pas possible avec votre compte."
                res.code == 404 -> "Introuvable."
                res.code == 409 -> "Cette action n'est plus possible à cette étape."
                res.code in 400..499 -> "Certaines informations sont manquantes ou incorrectes."
                else -> "Le service ne répond pas. Réessayez dans un instant."
            })
        }
    }
}
