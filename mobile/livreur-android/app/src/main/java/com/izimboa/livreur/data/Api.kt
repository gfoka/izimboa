package com.izimboa.livreur.data

import com.izimboa.livreur.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync

/** Erreur lisible par le livreur (message en français venant de l'API, ou générique). */
class ApiException(val status: Int, val code: String?, message: String) : Exception(message)

/**
 * Client de l'API Izimboa. Chaque appel demande un jeton frais (renouvelé automatiquement).
 * Réseau mobile instable : délais courts, l'appelant réessaie au tour suivant.
 */
class Api(private val token: suspend () -> String?) : com.izimboa.livreur.offline.Sync.Remote {

    val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    /** Attente longue des courses : la connexion reste ouverte jusqu'à 25 s côté serveur. */
    private val longPoll = http.newBuilder().readTimeout(40, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    /** Rapport technique (démarrage, plantage) : voir diagnostics.Reports. */
    suspend fun report(r: com.izimboa.livreur.diagnostics.Reports.Report) {
        call<Unit>("POST", "/v1/mobile/reports", json.encodeToString(r), parse = false)
    }

    /** Jeton Firebase du téléphone : le serveur s'en sert pour annoncer les nouvelles courses (décision 76). */
    suspend fun registerPushToken(token: String) {
        val body = kotlinx.serialization.json.buildJsonObject {
            put("token", kotlinx.serialization.json.JsonPrimitive(token))
            put("appVersion", kotlinx.serialization.json.JsonPrimitive(BuildConfig.VERSION_NAME))
        }
        call<Unit>("PUT", "/v1/delivery/courier/push-token", body.toString(), parse = false)
    }

    /** Suppression définitive de son compte et de ses données (décision 87). */
    suspend fun deleteAccount() { call<Unit>("DELETE", "/v1/me", parse = false) }

    suspend fun status(): CourierStatus = call("GET", "/v1/delivery/courier/status")!!
    suspend fun online(at: PointBody?): CourierStatus = call("POST", "/v1/delivery/courier/online", json.encodeToString(OnlineBody(at)))!!
    suspend fun offline(): CourierStatus = call("POST", "/v1/delivery/courier/offline", "{}")!!
    override suspend fun goOffline() { offline() }
    override suspend fun positions(points: List<PointBody>) { call<Unit>("POST", "/v1/delivery/courier/positions", json.encodeToString(PositionsBody(points)), parse = false) }

    /** Attend jusqu'à [waitSeconds] qu'une course arrive (une seule requête au lieu de plusieurs : économie de batterie). */
    suspend fun currentOffer(waitSeconds: Int = 0): Offer? =
        call("GET", "/v1/delivery/courier/offers/current?wait=$waitSeconds", client = if (waitSeconds > 0) longPoll else http)
    suspend fun accept(offerId: String): Accepted = call("POST", "/v1/delivery/courier/offers/$offerId/accept", "{}")!!
    suspend fun decline(offerId: String) { call<Unit>("POST", "/v1/delivery/courier/offers/$offerId/decline", "{}", parse = false) }

    suspend fun assigned(): List<DeliverySummary> = call("GET", "/v1/delivery/deliveries?scope=ASSIGNED")!!
    suspend fun delivery(id: String): Delivery = call("GET", "/v1/delivery/deliveries/$id")!!

    suspend fun pickUp(id: String, at: LatLngBody): Delivery = step(id, "pickup", json.encodeToString(at))
    suspend fun depart(id: String, at: LatLngBody): Delivery = step(id, "depart", json.encodeToString(at))
    suspend fun deliver(id: String, body: CodeBody): Delivery = step(id, "deliver", json.encodeToString(body))
    suspend fun fail(id: String, body: ReasonBody): Delivery = step(id, "fail", json.encodeToString(body))
    suspend fun retry(id: String, at: LatLngBody): Delivery = step(id, "retry", json.encodeToString(at))
    suspend fun returnToSender(id: String, at: LatLngBody): Delivery = step(id, "return", json.encodeToString(at))

    /** Étape envoyée depuis la file d'attente locale (corps JSON déjà préparé au moment de l'action). */
    override suspend fun step(id: String, action: String, body: String): Delivery =
        call("POST", "/v1/delivery/deliveries/$id/$action", body)!!

    // ---- Dossier du livreur (identité, documents) : décision 74 ----

    suspend fun myFile(): MyFile = call("GET", "/v1/delivery/onboarding")!!
    suspend fun saveProfile(body: ProfileBody): MyFile = call("PUT", "/v1/delivery/onboarding/profile", json.encodeToString(body))!!
    suspend fun submitFile(): MyFile = call("POST", "/v1/delivery/onboarding/submit", "{}")!!

    /** Un document : toutes ses pages (JPEG réduits) avec son numéro et sa date de validité. Envoi plus long : 60 s. */
    suspend fun uploadDocument(code: String, number: String?, expiresOn: String?, pages: Map<Int, ByteArray>): MyFile {
        val form = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
        if (!number.isNullOrBlank()) form.addFormDataPart("number", number)
        if (!expiresOn.isNullOrBlank()) form.addFormDataPart("expiresOn", expiresOn)
        val jpeg = "image/jpeg".toMediaType()
        pages.forEach { (id, bytes) -> form.addFormDataPart("page-$id", "page-$id.jpg", bytes.toRequestBody(jpeg)) }
        val slow = http.newBuilder().writeTimeout(60, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        return call("POST", "/v1/delivery/onboarding/documents/$code", client = slow, raw = form.build())!!
    }

    // ---- Course : transporter des passagers (décision 83) ----

    suspend fun driverProfile(): DriverProfile = call("GET", "/v1/rides/driver/profile")!!
    suspend fun driverDocuments(): DriverDocuments = call("GET", "/v1/delivery/onboarding/ride")!!
    suspend fun submitDriver(body: DriverBody): DriverProfile = call("PUT", "/v1/rides/driver/profile", json.encodeToString(body))!!

    suspend fun currentRideOffer(waitSeconds: Int = 0): RideOffer? =
        call("GET", "/v1/rides/driver/offers/current?wait=$waitSeconds", client = if (waitSeconds > 0) longPoll else http)
    suspend fun acceptRide(offerId: String): Ride = call("POST", "/v1/rides/driver/offers/$offerId/accept", "{}")!!
    suspend fun declineRide(offerId: String) { call<Unit>("POST", "/v1/rides/driver/offers/$offerId/decline", "{}", parse = false) }
    suspend fun currentRide(): Ride? = call("GET", "/v1/rides/driver/current")
    suspend fun rideArrived(id: String): Ride = call("POST", "/v1/rides/driver/rides/$id/arrived", "{}")!!
    suspend fun startRide(id: String, code: String): Ride = call("POST", "/v1/rides/driver/rides/$id/start", json.encodeToString(RideStartBody(code)))!!
    suspend fun completeRide(id: String): Ride = call("POST", "/v1/rides/driver/rides/$id/complete", "{}")!!
    suspend fun cancelRide(id: String, clientAbsent: Boolean) {
        call<Unit>("POST", "/v1/rides/driver/rides/$id/cancel", json.encodeToString(RideCancelBody(clientAbsent)), parse = false)
    }

    /** Retourne null pour une réponse 204 (rien à montrer). */
    private suspend inline fun <reified T> call(
        method: String, path: String, body: String? = null, parse: Boolean = true, client: OkHttpClient = http,
        raw: okhttp3.RequestBody? = null,
    ): T? {
        val req = Request.Builder()
            .url(BuildConfig.API_URL + path)
            .header("Accept", "application/json")
            .apply { token()?.let { header("Authorization", "Bearer $it") } }
            .method(method, raw ?: body?.toRequestBody(jsonType))
            .build()
        val response = try {
            client.newCall(req).executeAsync()
        } catch (e: IOException) {
            throw ApiException(0, "network", "Pas de réseau. Réessayez dans un instant.")
        }
        response.use { res ->
            val text = res.body.string()
            if (res.isSuccessful) {
                if (res.code == 204 || !parse || text.isBlank()) return null
                return json.decodeFromString<T>(text)
            }
            val problem = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull()
            val code = problem?.get("code")?.jsonPrimitive?.content
            val detail = problem?.get("detail")?.jsonPrimitive?.content
            throw ApiException(res.code, code, when {
                code != null && detail != null -> detail
                res.code == 401 -> "Session expirée : reconnectez-vous."
                res.code == 403 -> "Votre compte n'est pas encore activé comme livreur."
                res.code == 404 -> "Course introuvable."
                res.code == 409 -> "Action déjà faite ou plus possible. Actualisez."
                else -> "Le service ne répond pas. Réessayez."
            })
        }
    }
}
