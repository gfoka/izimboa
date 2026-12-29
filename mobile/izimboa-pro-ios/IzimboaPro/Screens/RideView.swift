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
                DoneScreen(ok: ride.status == "COMPLETED", title: ride.status == "COMPLETED" ? "Trajet terminé !" : "Trajet annulé",
                           detail: ride.status == "COMPLETED" ? "Encaissez \(fcfa(ride.priceXaf)) auprès du client.\nVotre gain : \(fcfa(ride.driverEarningXaf))." : nil) {
                    courier.closeFinishedRide()
                }
            } else if mode == .code {
                CodeView(hint: "Demandez au client le code à 4 chiffres affiché dans son application Izimboa.", button: "DÉMARRER LE TRAJET",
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
            Card {
                Text(ride.status == "ACCEPTED" ? "ALLEZ CHERCHER LE CLIENT" : ride.status == "ARRIVED" ? "ATTENDEZ LE CLIENT" : "CONDUISEZ LE CLIENT")
                    .font(Typo.bodySmall).foregroundStyle(Brand.slate)
                Text(place.address).font(Typo.headline2).foregroundStyle(Brand.navy)
                if toClient, let note = ride.note { Text(note).font(Typo.titleSmall).foregroundStyle(Brand.ink) }
                Text(ride.clientName ?? "Client").font(Typo.body).foregroundStyle(Brand.slate)
                ContactRow(phone: ride.clientPhone, lat: place.lat, lng: place.lng)
            }
            CashBox(label: "À ENCAISSER À L'ARRIVÉE", amount: ride.priceXaf, detail: "dont \(fcfa(ride.driverEarningXaf)) pour vous")
            if let m = courier.state.message { Banner(text: m, onClose: { courier.clearMessage() }) }
        } bottom: {
            switch ride.status {
            case "ACCEPTED": BigButton(title: "JE SUIS ARRIVÉ", icon: "mappin.circle.fill", loading: busy) { Task { await courier.rideArrived() } }
            case "ARRIVED": BigButton(title: "CODE DU CLIENT", icon: "person.fill", enabled: !busy) { mode = .code }
            default:
                BigButton(title: "TRAJET TERMINÉ", icon: "checkmark.circle.fill", color: Brand.go, textColor: .white, loading: busy) {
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
                SecondaryButton(title: "Le client est absent", color: Brand.stop, enabled: !busy) { cancel(clientAbsent: true) }
            }
            Text("Si vous ne pouvez pas faire ce trajet, un autre chauffeur est cherché tout de suite.").font(Typo.body).foregroundStyle(Brand.slate)
            SecondaryButton(title: "Je ne peux pas faire ce trajet", color: Brand.stop, enabled: !busy) { cancel(clientAbsent: false) }
        }
    }

    private func cancel(clientAbsent: Bool) {
        Task {
            await courier.cancelRide(clientAbsent: clientAbsent)
            mode = .main // en cas d'échec, l'étape montre le message
        }
    }
}
