import SwiftUI

private enum RideMode { case main, code, problem }

/// Trajet d'un passager (décision 83) : une action principale à la fois, comme pour une livraison.
struct RideView: View {
    var ride: Ride
    @ObservedObject var courier: Courier
    @State private var mode = RideMode.main

    private var busy: Bool { courier.state.busy }

    var body: some View {
        Group {
            if !ride.active {
                let ok = ride.status == "COMPLETED"
                ResultScreen(ok: ok, title: ok ? "Trajet terminé !" : "Trajet annulé",
                             lines: ok ? [("Encaissez auprès du client", ride.priceXaf), ("Votre gain", ride.driverEarningXaf)] : []) {
                    courier.closeFinishedRide()
                }
            } else if mode == .code {
                CodeView(hint: "Demandez au client le code à 4 chiffres affiché dans son application Izimboa.", button: "Démarrer le trajet",
                         busy: busy, message: courier.state.message, onSubmit: { code in await courier.startRide(code) },
                         onBack: { mode = .main; courier.clearMessage() })
            } else if mode == .problem {
                problem
            } else {
                step
            }
        }
        .onChange(of: ride.status) { _ in mode = .main }
    }

    private var step: some View {
        let toClient = ride.status != "ONGOING"
        let place = toClient ? ride.pickup : ride.dropoff
        return StepPage(reference: ride.reference, badge: nil, first: "Client", second: "Arrivée", onSecond: !toClient) {
            DestinationCard(icon: toClient ? "person.fill" : "flag.fill",
                            action: ride.status == "ACCEPTED" ? "Allez chercher le client" : ride.status == "ARRIVED" ? "Attendez le client" : "Conduisez le client",
                            who: ride.clientName ?? "Client", address: place.address, landmark: toClient ? ride.note : nil, phone: ride.clientPhone,
                            lat: place.lat, lng: place.lng)
            CashCard(label: "À encaisser à l'arrivée", amount: ride.priceXaf, detail: "dont \(fcfa(ride.driverEarningXaf)) pour vous")
            if toClient { InfoCard(icon: "flag.fill", label: "Ensuite, arrivée à", text: ride.dropoff.address) }
            if let m = courier.state.message { Banner(text: m, onClose: { courier.clearMessage() }) }
        } bottom: {
            switch ride.status {
            case "ACCEPTED": BigButton(title: "Je suis arrivé", icon: "mappin.circle.fill", loading: busy) { Task { await courier.rideArrived() } }
            case "ARRIVED": BigButton(title: "Saisir le code du client", icon: "circle.grid.3x3.fill", enabled: !busy) { mode = .code }
            default:
                BigButton(title: "Trajet terminé", icon: "checkmark.circle.fill", color: Brand.go, textColor: .white, loading: busy) {
                    Task { await courier.completeRide() }
                }
            }
            if toClient { ProblemLink { mode = .problem } }
        }
    }

    private var problem: some View {
        ProblemPage(onBack: { mode = .main }) {
            if ride.status == "ARRIVED" {
                Text("Appelez d'abord le client. S'il ne vient pas, le trajet est annulé.").font(Typo.body).foregroundStyle(Brand.slate)
                ReasonRow(icon: "person.fill.xmark", text: "Le client est absent", enabled: !busy) { cancel(clientAbsent: true) }
            }
            Text("Si vous ne pouvez pas faire ce trajet, un autre chauffeur est cherché tout de suite.").font(Typo.body).foregroundStyle(Brand.slate)
            ReasonRow(icon: "nosign", text: "Je ne peux pas faire ce trajet", enabled: !busy) { cancel(clientAbsent: false) }
        }
    }

    private func cancel(clientAbsent: Bool) {
        Task {
            await courier.cancelRide(clientAbsent: clientAbsent)
            mode = .main // en cas d'échec, l'étape montre le message
        }
    }
}
