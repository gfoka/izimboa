import Foundation

struct Outgoing: Equatable { var id: Int64; var kind: String; var deliveryId: String?; var body: Data }
struct StoredPoint: Equatable { var id: Int64; var point: PointBody }

/// Ce que la synchronisation attend de la base du téléphone (LocalStore, simulée dans les tests).
@MainActor
protocol SyncQueue: AnyObject {
    func trimPositions(max: Int)
    func oldestPositions(_ limit: Int) -> [StoredPoint]
    func deletePositions(upTo id: Int64)
    func pendingPositions() -> Int
    func nextOutgoing() -> Outgoing?
    func done(_ id: Int64)
    func pendingActions() -> Int
}

/// Ce que la synchronisation attend du serveur (Api, simulé dans les tests).
@MainActor
protocol SyncRemote: AnyObject {
    func positions(_ points: [PointBody]) async throws
    func goOffline() async throws
    func step(_ id: String, _ action: String, body: Data) async throws -> Delivery
}

/**
 Envoie ce qui attend sur le téléphone, dans l'ordre : d'abord les positions, puis les actions.
 Sans réseau, tout reste dans la base ; l'envoi reprend dès que le réseau revient.
 */
@MainActor
final class Sync {
    static let offline = "offline"

    private let store: SyncQueue
    private let api: SyncRemote
    var onDelivery: (Delivery) -> Void = { _ in }
    var onRejected: (String) -> Void = { _ in }
    /// Résultat du dernier envoi de positions : nil = réussi, sinon le message (affiché à l'écran).
    var onPositionsSent: (String?) -> Void = { _ in }
    private var running: Task<Bool, Never>?

    init(store: SyncQueue, api: SyncRemote) {
        self.store = store
        self.api = api
    }

    var pending: Int { store.pendingPositions() + store.pendingActions() }

    /// Retourne vrai si tout est parti. Un seul envoi à la fois : l'ordre des actions est garanti.
    func flush() async -> Bool {
        while let other = running { _ = await other.value }
        let task = Task { () -> Bool in
            // Libéré ici, avant de réveiller ceux qui attendent : sinon ils retrouvent un envoi déjà fini et tournent sans fin.
            defer { self.running = nil }
            guard await self.sendPositions() else { return false }
            return await self.sendActions()
        }
        running = task
        return await task.value
    }

    private func sendPositions() async -> Bool {
        store.trimPositions(max: 30_000)
        while true {
            let batch = store.oldestPositions(200)
            guard let last = batch.last else { return true }
            do {
                try await api.positions(batch.map(\.point))
                onPositionsSent(nil)
            } catch {
                let e = error as? ApiError ?? .offline
                onPositionsSent(e.status == 0 ? "Pas de réseau : positions gardées sur le téléphone." : "Positions refusées (\(e.status)) : \(e.message)")
                if e.retryable { return false }
                // Refus définitif (ex. livreur hors ligne côté serveur) : ces points ne seront jamais acceptés.
            }
            store.deletePositions(upTo: last.id)
        }
    }

    private func sendActions() async -> Bool {
        while let next = store.nextOutgoing() {
            do {
                if next.kind == Self.offline { try await api.goOffline() }
                else if let id = next.deliveryId { onDelivery(try await api.step(id, next.kind, body: next.body)) }
                store.done(next.id)
            } catch {
                let e = error as? ApiError ?? .offline
                if e.retryable { return false }
                // Refusée par le serveur (déjà faite, course annulée…) : on la retire et on prévient.
                // « decode » : le serveur l'a acceptée, seule sa réponse n'a pas été comprise.
                store.done(next.id)
                if e.code != "invalid-transition" && e.code != "decode" { onRejected(e.message) }
            }
        }
        return true
    }
}
