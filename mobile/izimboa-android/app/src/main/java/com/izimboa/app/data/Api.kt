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
import okhttp3.OkHttpClient
import okhttp3.Request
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

    private suspend inline fun <reified T> call(
        method: String, path: String, body: String? = null, auth: Boolean = true, headers: Map<String, String> = emptyMap(),
    ): T? {
        val req = Request.Builder()
            .url(BuildConfig.API_URL + path)
            .header("Accept", "application/json")
            .header("Accept-Language", "fr")
            .apply { if (auth) token()?.let { header("Authorization", "Bearer $it") } }
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .method(method, body?.toRequestBody(jsonType))
            .build()
        val response = try {
            http.newCall(req).executeAsync()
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
