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
                    WelcomeView(session: session, message: file.message, onRetry: { Task { await file.refresh(silent: false) } }, onLogout: signOut)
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
                HomeView(model: model, courier: courier, session: session, file: file.file, driver: driver.profile, onLogout: signOut)
            }
        } else {
            LoginView(message: loginMessage) {
                loginMessage = nil
                do { try await auth.login() } catch let e as ApiError where e.code == "cancelled" {} catch { loginMessage = error.localizedDescription }
            }
        }
    }

    private func signOut() { Task { await model.signOut() } }
}

private struct ResumeKey: Equatable { var session: Session?; var active: Bool }
