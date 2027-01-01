import Combine
import Foundation

/**
 État du livreur, partagé entre l'écran et le suivi en arrière-plan.

 Hors connexion d'abord (décision 62) : chaque action (ramassé, parti, échec, retour…) est d'abord écrite sur le
 téléphone, l'écran avance tout de suite, puis l'action part au serveur dès que possible, dans l'ordre, avec son heure
 réelle. Seuls les gestes qui demandent le serveur (passer en ligne, accepter une course, valider le code du client,
 transporter un passager) exigent du réseau.
 */
@MainActor
final class Courier: ObservableObject {

    struct State {
        var online = false
        /// Une action réseau est en cours (boutons désactivés).
        var busy = false
        var offer: Offer?
        /// Horloge du téléphone, pour le compte à rebours.
        var offerReceivedAt = Date()
        var delivery: Delivery?
        /// Chauffeur autorisé : il reçoit aussi des trajets (décision 83).
        var canDrive = false
        var rideOffer: RideOffer?
        var rideOfferReceivedAt = Date()
        var ride: Ride?
        var message: String?
        /// Message positif (ex. « enregistré, envoi au retour du réseau »).
        var info: String?
        var lastFix: Fix?
        var pendingActions = 0
        // Indicateurs affichés quand le livreur est en ligne.
        var gpsAt: Date?
        var sentAt: Date?
        var sendError: String?
        /// Problème de réglage du téléphone à montrer en ligne (localisation ou notifications coupées).
        var settingsProblem: String?

        /// En mission (colis ou passager) : GPS précis et position envoyée souvent.
        var working: Bool { delivery != nil || ride?.active == true }
        var ringing: Bool { (offer != nil || rideOffer != nil) && !working }
    }

    static let needNetwork = "Pas de réseau : le code du client doit être vérifié en ligne. Activez vos données quelques secondes, puis validez."

    @Published private(set) var state = State()
    private let api: ProService
    private let store: LocalStore
    let sync: Sync
    /// Branchés par l'application : suivi en arrière-plan et alertes.
    var startTracking: () -> Void = {}
    var stopTracking: () -> Void = {}
    var offerGone: () -> Void = {}

    private var lastStoredAt = Date.distantPast
    /// Propositions déjà acceptées ou refusées : une réponse en retard du serveur ne les fait pas resonner.
    private var answered: Set<String> = []
    /// Course acceptée dont le détail n'a pas encore pu être lu.
    private var deliveryExpected = false

    init(api: ProService, store: LocalStore) {
        self.api = api
        self.store = store
        sync = Sync(store: store, api: api)
        state.online = store.get("online", Bool.self) ?? false
        state.delivery = store.get("delivery", Delivery.self)
        state.ride = store.get("ride", Ride.self)
        state.pendingActions = store.pendingActions()
        sync.onDelivery = { [weak self] in self?.onServerDelivery($0) }
        sync.onRejected = { [weak self] in self?.state.message = $0 }
        sync.onPositionsSent = { [weak self] error in
            if error == nil { self?.state.sentAt = Date() }
            self?.state.sendError = error
        }
    }

    /// Captures d'écran : affiche un état choisi, sans réseau.
    func show(_ demo: State) { state = demo }

    func clearMessage() { state.message = nil; state.info = nil }
    func say(_ message: String) { state.message = message }
    func setSettingsProblem(_ text: String?) { if state.settingsProblem != text { state.settingsProblem = text } }

    // ---- Positions ----

    /// Chaque position est d'abord gardée sur le téléphone.
    func record(_ fix: Fix) {
        store.addPosition(PointBody(fix))
        lastStoredAt = Date()
        state.lastFix = fix
        state.gpsAt = Date()
    }

    /// Livreur immobile en attente : on redonne sa dernière position pour qu'il reste visible et reçoive des courses.
    func heartbeat(every seconds: TimeInterval) {
        guard var fix = state.lastFix, Date().timeIntervalSince(lastStoredAt) >= seconds else { return }
        fix.at = Date()
        fix.speed = 0
        store.addPosition(PointBody(fix))
        lastStoredAt = Date()
    }

    // ---- En ligne / hors ligne ----

    func goOnline() async {
        await act {
            // Un « hors ligne » resté en attente doit partir avant, sinon il annulerait ce passage en ligne.
            guard await self.sendNow() else {
                throw ApiError(status: 0, code: "network", message: "Pas de réseau. Activez vos données pour passer en ligne.")
            }
            try await self.api.online(at: self.state.lastFix.map(PointBody.init))
            self.setOnline(true)
            self.startTracking()
            try? await self.refreshDelivery()
        }
    }

    /// Possible même sans réseau : le serveur sera prévenu au retour du réseau, après les positions.
    func goOffline() async {
        stopTracking()
        setOnline(false)
        clearOffers()
        store.enqueue(Sync.offline, deliveryId: nil, body: Data("{}".utf8))
        _ = await sendNow()
    }

    /// Au retour dans l'application : on envoie ce qui attend, puis on se recale sur le serveur.
    func resync() async {
        if state.online { startTracking() }
        _ = await sendNow()
        if let s = try? await api.status() {
            if store.pendingActions() == 0, s.online != state.online {
                setOnline(s.online)
                if s.online { startTracking() } else { stopTracking(); clearOffers() }
            }
            try? await refreshDelivery()
        }
        await refreshRide()
    }

    /// Déconnexion : plus rien du livreur ne reste sur le téléphone.
    func reset() {
        stopTracking()
        offerGone()
        store.clear()
        answered = []
        deliveryExpected = false
        state = State()
    }

    private func setOnline(_ online: Bool) {
        store.put("online", online)
        state.online = online
    }

    private func clearOffers() {
        state.offer = nil
        state.rideOffer = nil
        offerGone()
    }

    // ---- Propositions de colis ----

    /// Attente longue. Retourne la proposition si elle est nouvelle (pour faire sonner).
    func waitForOffer(seconds: Int) async throws -> Offer? {
        guard !state.working else { return nil }
        if deliveryExpected {
            try await refreshDelivery()
            deliveryExpected = false
            if state.delivery != nil { state.message = nil; return nil }
        }
        let offer = try await api.currentOffer(wait: seconds)
        // Pendant l'attente, le livreur a pu passer hors ligne, accepter un passager ou répondre à cette proposition.
        guard state.online, !state.working, let offer, !answered.contains(offer.offerId) else {
            if state.offer != nil { state.offer = nil; offerGone() }
            return nil
        }
        guard state.offer?.offerId != offer.offerId else { return nil }
        state.offer = offer
        state.offerReceivedAt = Date()
        return offer
    }

    func accept() async {
        await act {
            guard let offer = self.state.offer else { return }
            let accepted: Accepted
            do { accepted = try await self.api.accept(offer.offerId) } catch let e as ApiError where !e.retryable {
                self.closeOffer(offer.offerId) // déjà prise ou expirée : inutile de continuer à sonner
                throw e
            }
            self.closeOffer(offer.offerId)
            do { self.setDelivery(try await self.api.delivery(accepted.deliveryId)) } catch {
                self.deliveryExpected = true // relue par l'attente des courses dès que le réseau répond
                throw ApiError(status: 0, code: "network", message: "Course acceptée. Elle s'affiche dès que le réseau revient.")
            }
        }
    }

    func decline() async {
        await act {
            guard let offer = self.state.offer else { return }
            self.closeOffer(offer.offerId)
            try await self.api.decline(offer.offerId)
        }
    }

    /// Le délai est passé : la course part chez un autre livreur.
    func offerExpired() {
        guard let offer = state.offer, !state.busy else { return }
        closeOffer(offer.offerId)
        state.message = "Course partie chez un autre livreur."
    }

    private func closeOffer(_ id: String) {
        answered.insert(id)
        if state.offer?.offerId == id { state.offer = nil }
        if state.rideOffer?.offerId == id { state.rideOffer = nil }
        offerGone()
    }

    // ---- Passagers (décision 83) : chaque étape demande le serveur, le client la suit en direct ----

    func onDriverStatus(_ canDrive: Bool) { if state.canDrive != canDrive { state.canDrive = canDrive } }

    func waitForRide(seconds: Int) async throws -> RideOffer? {
        guard !state.working else { return nil }
        let offer = try await api.currentRideOffer(wait: seconds)
        guard state.online, !state.working, let offer, !answered.contains(offer.offerId) else {
            if state.rideOffer != nil { state.rideOffer = nil; offerGone() }
            return nil
        }
        guard state.rideOffer?.offerId != offer.offerId else { return nil }
        state.rideOffer = offer
        state.rideOfferReceivedAt = Date()
        return offer
    }

    func acceptRide() async {
        await act {
            guard let offer = self.state.rideOffer else { return }
            do {
                let ride = try await self.api.acceptRide(offer.offerId)
                self.closeOffer(offer.offerId)
                self.setRide(ride)
            } catch let e as ApiError where !e.retryable {
                self.closeOffer(offer.offerId)
                throw e
            }
        }
    }

    func declineRide() async {
        await act {
            guard let offer = self.state.rideOffer else { return }
            self.closeOffer(offer.offerId)
            try await self.api.declineRide(offer.offerId)
        }
    }

    func rideOfferExpired() {
        guard let offer = state.rideOffer, !state.busy else { return }
        closeOffer(offer.offerId)
        state.message = "Trajet parti chez un autre chauffeur."
    }

    func rideArrived() async { await rideStep { self.setRide(try await self.api.rideArrived($0.id)) } }
    func startRide(_ code: String) async { await rideStep { self.setRide(try await self.api.startRide($0.id, code: code)) } }
    func completeRide() async { await rideStep { self.setRide(try await self.api.completeRide($0.id)) } }

    /// Client absent : trajet annulé. Sinon un autre chauffeur est cherché.
    func cancelRide(clientAbsent: Bool) async {
        await rideStep {
            try await self.api.cancelRide($0.id, clientAbsent: clientAbsent)
            self.setRide(nil)
            self.state.info = clientAbsent ? "Trajet annulé : client absent." : "Trajet rendu : un autre chauffeur est cherché."
        }
    }

    private func rideStep(_ step: @escaping (Ride) async throws -> Void) async {
        await act {
            guard let ride = self.state.ride else { return }
            do { try await step(ride) } catch let e as ApiError {
                if e.status == 404 || e.code == "ride-invalid-step" { await self.refreshRide(force: true) }
                throw e
            }
        }
    }

    /// Se recale sur le serveur : le client ou l'équipe a pu annuler. Un trajet terminé reste affiché jusqu'à sa fermeture.
    func refreshRide(force: Bool = false) async {
        let local = state.ride
        if let local, !local.active { return }
        let fresh: Ride?
        do { fresh = try await api.currentRide() } catch { return }
        // Une action du livreur pendant la lecture est plus récente que cette réponse.
        guard state.ride == local, force || !state.busy else { return }
        if let fresh { setRide(fresh) }
        else if var gone = local { gone.status = "CANCELLED"; setRide(gone) }
    }

    func closeFinishedRide() { setRide(nil) }

    private func setRide(_ r: Ride?) {
        store.put("ride", r)
        state.ride = r
    }

    // ---- Colis en cours : actions enregistrées sur le téléphone puis envoyées ----

    func pickUp() async { await queue("pickup", .pickedUp) }
    func depart() async { await queue("depart", .inTransit) }
    func retry() async { await queue("retry", .inTransit) }
    func returnToSender() async { await queue("return", .returned) }
    func fail(_ reason: String) async { await queue("fail", .failed, reason: reason) }

    private func queue(_ kind: String, _ next: Status, reason: String? = nil) async {
        guard var d = state.delivery, d.status != next else { return }
        store.enqueue(kind, deliveryId: d.id, body: stepBody(reason: reason))
        d.status = next
        if kind == "depart" || kind == "retry" { d.deliveryAttempts = d.attempts + 1 }
        setDelivery(d)
        state.message = nil
        if await !sendNow() { state.info = "Pas de réseau : c'est enregistré sur le téléphone et partira tout seul." }
    }

    private func stepBody(code: String? = nil, reason: String? = nil) -> Data {
        let body = StepBody(code: code, reason: reason, lat: state.lastFix?.lat, lng: state.lastFix?.lng, occurredAt: isoInstant(Date()))
        return (try? JSONEncoder().encode(body)) ?? Data("{}".utf8)
    }

    /**
     Remise : le code du client est vérifié par le serveur (protection contre la fraude), donc il faut du réseau,
     quelques secondes suffisent. Les actions en attente partent d'abord.
     */
    func deliver(_ code: String) async {
        await act {
            guard let d = self.state.delivery else { return }
            let offline = ApiError(status: 0, code: "network", message: Self.needNetwork)
            guard await self.sendNow() else { throw offline }
            do { self.setDelivery(try await self.api.step(d.id, "deliver", body: self.stepBody(code: code))) } catch let e as ApiError {
                throw e.status == 0 ? offline : e
            }
        }
    }

    func refreshDelivery() async throws {
        guard store.pendingActions() == 0 else { return } // le téléphone est en avance sur le serveur : on garde son état
        let before = state.delivery
        // Une course qui vient de se terminer reste affichée (écran « bravo ») jusqu'à ce que le livreur la ferme.
        if let before, !before.status.isActive { return }
        let active = try await api.assigned().first { $0.status.isActive }
        var fresh: Delivery?
        if let active { fresh = try await api.delivery(active.id) }
        // Une action du livreur pendant la lecture est plus récente que cette réponse.
        guard store.pendingActions() == 0, state.delivery == before else { return }
        if fresh != before { setDelivery(fresh) }
    }

    func closeFinishedDelivery() { setDelivery(nil) }

    /// Réponse à une action envoyée depuis la file : l'état du serveur fait foi s'il ne reste rien d'autre à envoyer.
    private func onServerDelivery(_ d: Delivery) {
        if store.pendingActions() <= 1, state.delivery?.id == d.id { setDelivery(d) }
    }

    private func setDelivery(_ d: Delivery?) {
        store.put("delivery", d)
        state.delivery = d
        state.pendingActions = store.pendingActions()
        state.info = nil
    }

    /// Envoie ce qui attend ; vrai si tout est parti.
    @discardableResult
    func sendNow() async -> Bool {
        let ok = await sync.flush()
        let pending = store.pendingActions()
        if state.pendingActions != pending { state.pendingActions = pending }
        return ok
    }

    /// Action qui exige le serveur : boutons bloqués pendant l'appel, message clair en cas d'échec.
    private func act(_ block: @escaping () async throws -> Void) async {
        guard !state.busy else { return }
        state.busy = true
        state.message = nil
        state.info = nil
        do { try await block() } catch {
            let e = error as? ApiError ?? .offline
            state.message = e.message
            if e.code == "invalid-transition" || e.status == 404 { try? await refreshDelivery() }
        }
        state.busy = false
    }
}
