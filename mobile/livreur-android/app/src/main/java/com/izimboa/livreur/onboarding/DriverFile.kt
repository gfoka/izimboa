package com.izimboa.livreur.onboarding

import com.izimboa.livreur.data.Api
import com.izimboa.livreur.data.ApiException
import com.izimboa.livreur.data.DocRequirement
import com.izimboa.livreur.data.DriverBody
import com.izimboa.livreur.data.DriverProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Dossier de chauffeur (décision 83) : le livreur ajoute son véhicule, son permis, la carte grise, l'assurance et
 * les photos, puis l'équipe l'autorise à transporter des passagers.
 */
class DriverFile(private val api: Api, private val onStatus: (canDrive: Boolean) -> Unit) {

    data class State(
        val profile: DriverProfile? = null, val documents: List<DocRequirement> = emptyList(),
        val busy: Boolean = false, val message: String? = null,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Sans bruit : pas de réseau ou service absent, l'application reste celle des colis. */
    suspend fun refresh() { runCatching { load() } }

    suspend fun upload(code: String, number: String?, expiresOn: String?, pages: Map<Int, ByteArray>) =
        run { api.uploadDocument(code, number, expiresOn, pages) }

    suspend fun submit(body: DriverBody) = run { api.submitDriver(body) }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun reset() {
        _state.value = State()
        onStatus(false)
    }

    private suspend fun load() {
        val profile = api.driverProfile()
        val documents = if (profile.available) api.driverDocuments().documents else emptyList()
        _state.update { it.copy(profile = profile, documents = documents) }
        onStatus(profile.canDrive)
    }

    /** Renvoie true si l'action a réussi. */
    private suspend fun run(action: suspend () -> Unit): Boolean {
        _state.update { it.copy(busy = true, message = null) }
        return try {
            action()
            load()
            true
        } catch (e: ApiException) {
            _state.update { it.copy(message = e.message) }
            false
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }
}
