import SwiftUI

/// Un seul écran à la fois, qui découle de l'état (connecté ? dossier validé ? course proposée ? en cours ?).
struct RootView: View {
    @ObservedObject var model: AppModel
    @ObservedObject var auth: Auth
    @ObservedObject var courier: Courier
    @ObservedObject var file: CourierFile
    @ObservedObject var driver: DriverFile
    @Environment(\.scenePhase) private var phase
    @State private var loginMessage: String?
    @State private var ringer = Ringer()

    private var ringing: Bool { model.isCourier && courier.state.ringing && phase == .active && !model.demo }

    var body: some View {
        screen
            .confirmationDialog(accountTitle, isPresented: $model.showAccount, titleVisibility: .visible) {
                Button("Confidentialité") { UIApplication.shared.open(Config.privacyURL) }
                if !courier.state.online {
                    Button("Se déconnecter") { Task { await model.signOut() } }
                    Button("Supprimer mon compte et mes données", role: .destructive) { model.confirmDelete = true }
                }
                Button("Annuler", role: .cancel) {}
            } message: {
                Text(courier.state.online ? "Passez hors ligne pour vous déconnecter ou supprimer votre compte." : "Izimboa Pro \(Config.version)")
            }
            .alert("Supprimer votre compte ?", isPresented: $model.confirmDelete) {
                Button("Supprimer définitivement", role: .destructive) { Task { await model.deleteAccount() } }
                Button("Annuler", role: .cancel) {}
            } message: {
                Text("Votre nom, votre numéro, vos documents, vos photos et vos positions sont effacés tout de suite. C'est définitif. Seuls les montants et les dates des courses passées sont gardés pour la comptabilité, sans votre nom.")
            }
            .alert("Votre compte", isPresented: Binding(get: { model.accountNotice != nil }, set: { if !$0 { model.accountNotice = nil } })) {
                Button("D'accord") {}
            } message: { Text(model.accountNotice ?? "") }
            .task(id: ResumeKey(session: auth.session, active: phase == .active)) {
                if phase == .active { await model.resume() }
            }
            .onChange(of: ringing) { ring in
                UIApplication.shared.isIdleTimerDisabled = ring
                if ring { Alerts.cancelOffer(); ringer.start() } else { ringer.stop() }
            }
            .onChange(of: auth.session == nil) { signedOut in
                // Session refusée par le serveur : le suivi s'arrête, le livreur se reconnecte.
                if signedOut, courier.state.online { model.tracker.stop() }
            }
    }

    @ViewBuilder private var screen: some View {
        let s = courier.state
        if let session = auth.session {
            if !model.isCourier {
                // Pas encore livreur : son dossier (identité, documents), puis l'attente de la validation (décision 74).
                if let f = file.file {
                    CourierFileView(model: model, state: file, file: f, onClose: nil)
                } else {
                    WelcomeView(session: session, message: file.message, onRetry: { Task { await file.refresh(silent: false) } }, onAccount: openAccount)
                }
            } else if let ride = s.ride {
                RideView(ride: ride, courier: courier).id(ride.id)
            } else if let d = s.delivery {
                DeliveryView(delivery: d, courier: courier).id(d.id)
            } else if let o = s.rideOffer {
                OfferView(offer: .init(o), receivedAt: s.rideOfferReceivedAt, busy: s.busy,
                          onAccept: { Task { await courier.acceptRide() } }, onDecline: { Task { await courier.declineRide() } },
                          onExpired: { courier.rideOfferExpired() }).id(o.offerId)
            } else if let o = s.offer {
                OfferView(offer: .init(o), receivedAt: s.offerReceivedAt, busy: s.busy,
                          onAccept: { Task { await courier.accept() } }, onDecline: { Task { await courier.decline() } },
                          onExpired: { courier.offerExpired() }).id(o.offerId)
            } else if let f = file.file, !f.canWork || model.showFile {
                // Dossier qui bloque (document expiré, délai dépassé) ou ouvert par le livreur lui-même.
                CourierFileView(model: model, state: file, file: f, onClose: f.canWork ? { model.showFile = false } : nil)
            } else if model.showDriver, let p = driver.profile {
                DriverFileView(model: model, state: driver, profile: p, fileComplete: file.file?.complete == true)
            } else {
                HomeView(model: model, courier: courier, session: session, file: file.file, driver: driver.profile, onAccount: openAccount)
            }
        } else {
            LoginView(message: loginMessage) {
                loginMessage = nil
                do { try await auth.login() } catch let e as ApiError where e.code == "cancelled" {} catch { loginMessage = error.localizedDescription }
            }
        }
    }

    private func openAccount() { model.showAccount = true }

    private var accountTitle: String {
        let s = auth.session
        return [s?.name, s?.phone.map(formatPhone)].compactMap { $0 }.joined(separator: " · ")
    }
}

private struct ResumeKey: Equatable { var session: Session?; var active: Bool }
