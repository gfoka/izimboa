import Combine
import Foundation

/**
 Dossier du livreur (décision 74) : identité, documents photographiés, décision de l'équipe Izimboa.
 Une fois le dossier validé (ou suspendu), le jeton est renouvelé pour obtenir ou perdre le rôle « livreur ».
 */
@MainActor
final class CourierFile: ObservableObject {
    @Published var file: MyFile?
    @Published private(set) var busy = false
    @Published var message: String?

    private let api: ProService
    private let isCourier: () -> Bool
    private let reloadRoles: () async -> Void

    init(api: ProService, isCourier: @escaping () -> Bool, reloadRoles: @escaping () async -> Void) {
        self.api = api
        self.isCourier = isCourier
        self.reloadRoles = reloadRoles
    }

    /// Bouton « Actualiser » : visible. Au retour dans l'application : silencieux.
    @discardableResult
    func refresh(silent: Bool = true) async -> Bool { await run(silent: silent) { try await self.api.myFile() } }

    func saveProfile(_ first: String, _ last: String, _ email: String, country: String?) async -> Bool {
        await run { try await self.api.saveProfile(ProfileBody(firstName: first.trimmed, lastName: last.trimmed, email: email.isBlank ? nil : email.trimmed, country: country)) }
    }

    func upload(_ doc: DocUpload) async -> Bool { await run { try await self.api.uploadDocument(doc) } }
    func submit() async -> Bool { await run { try await self.api.submitFile() } }

    func reset() { file = nil; message = nil }

    private func run(silent: Bool = false, _ action: @escaping () async throws -> MyFile) async -> Bool {
        if !silent {
            guard !busy else { return false }
            busy = true
        }
        defer { if !silent { busy = false } }
        message = nil
        do {
            let fresh = try await action()
            file = fresh
            if (fresh.status == "ACTIVE") != isCourier() { await reloadRoles() }
            return true
        } catch {
            // En silence, on ne dérange pas un livreur qui a déjà son dossier à l'écran.
            if !silent || file == nil { message = error.localizedDescription }
            return false
        }
    }
}

/**
 Dossier de chauffeur (décision 83) : le livreur ajoute son véhicule, son permis, la carte grise, l'assurance et les
 photos, puis l'équipe l'autorise à transporter des passagers.
 */
@MainActor
final class DriverFile: ObservableObject {
    @Published var profile: DriverProfile?
    @Published var documents: [DocRequirement] = []
    @Published private(set) var busy = false
    @Published var message: String?

    private let api: ProService
    private let onStatus: (Bool) -> Void

    init(api: ProService, onStatus: @escaping (Bool) -> Void) {
        self.api = api
        self.onStatus = onStatus
    }

    /// Sans bruit : pas de réseau ou service absent, l'application reste celle des colis.
    func refresh() async { try? await load() }

    func upload(_ doc: DocUpload) async -> Bool { await run { _ = try await self.api.uploadDocument(doc) } }
    func submit(_ body: DriverBody) async -> Bool { await run { try await self.api.submitDriver(body) } }

    func reset() {
        profile = nil
        documents = []
        message = nil
        onStatus(false)
    }

    private func load() async throws {
        let p = try await api.driverProfile()
        let docs = p.available ? try await api.driverDocuments().documents : []
        if profile != p { profile = p }
        if documents != docs { documents = docs }
        onStatus(p.canDrive)
    }

    private func run(_ action: @escaping () async throws -> Void) async -> Bool {
        guard !busy else { return false }
        busy = true
        defer { busy = false }
        message = nil
        do { try await action() } catch {
            message = error.localizedDescription
            return false
        }
        try? await load() // l'envoi a réussi ; une relecture manquée se rattrape au prochain retour dans l'application
        return true
    }
}
