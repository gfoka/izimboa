import SwiftUI

/// Ce que montre une proposition, colis ou passager : même écran, pour décider en deux secondes.
struct OfferCard {
    var title: String
    var badge: String?
    var seconds: Int
    var earning: Int64
    var vehicle: String
    var toPickup: (value: String, label: String)
    var trip: (value: String, label: String)
    var stops: [RouteStop]
    var cash: Int64

    init(_ o: Offer) {
        let d = o.delivery
        title = "Nouvelle course"
        badge = d.express ? "Express" : nil
        seconds = o.secondsLeft
        earning = o.courierEarning
        vehicle = Icon.moto
        toPickup = (distanceText(o.distanceToPickupMeters), "jusqu'au colis")
        trip = (distanceText(d.distanceMeters), "de course")
        stops = [RouteStop(label: "Ramassage", address: d.pickupAddress, detail: d.pickupLandmark, color: Brand.sun),
                 RouteStop(label: "Livraison", address: d.dropoffAddress, detail: d.dropoffLandmark, color: .white)]
        cash = d.codAmount
    }

    init(_ o: RideOffer) {
        let moto = o.category == "MOTO"
        title = "Nouveau passager"
        badge = moto ? "Moto" : "Voiture"
        seconds = o.secondsLeft
        earning = o.driverEarningXaf
        vehicle = moto ? Icon.moto : "car.fill"
        toPickup = (distanceText(o.distanceToPickupMeters), "jusqu'au client")
        trip = (distanceText(o.distanceMeters), "de trajet")
        stops = [RouteStop(label: "Départ", address: o.pickup.address, detail: o.note, color: Brand.sun),
                 RouteStop(label: "Arrivée", address: o.dropoff.address, detail: nil, color: .white)]
        cash = 0
    }
}

/// Course proposée, en plein écran : le gain en énorme, où aller, et deux gros boutons.
struct OfferView: View {
    var offer: OfferCard
    var receivedAt: Date
    var busy: Bool
    var onAccept: () -> Void
    var onDecline: () -> Void
    var onExpired: () -> Void
    @State private var left = 1

    var body: some View {
        // Petit iPhone : tout est resserré pour que le gain et les deux adresses se lisent sans défiler.
        GeometryReader { g in layout(small: g.size.height < 720) }
            .background(Brand.navy.ignoresSafeArea())
            .statusBar(onDark: true)
            .task {
                while !Task.isCancelled {
                    left = remaining(offer.seconds, since: receivedAt)
                    if left == 0 { onExpired() }
                    try? await Task.sleep(nanoseconds: 500_000_000)
                }
            }
    }

    private func layout(small: Bool) -> some View {
        VStack(spacing: 0) {
            HStack {
                VStack(alignment: .leading, spacing: 8) {
                    Text(offer.title).font(Typo.headline2).foregroundStyle(.white)
                    if let badge = offer.badge { Pill(text: badge) }
                }
                Spacer()
                countdown
            }
            .padding(.horizontal, 4)
            ScrollView {
                VStack(alignment: .leading, spacing: small ? 8 : 12) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Vous gagnez").font(Typo.body).foregroundStyle(.white.opacity(0.8))
                        // Le montant tient toujours sur une ligne, même à cinq chiffres sur un petit iPhone.
                        Text(fcfa(offer.earning)).font(small ? .custom("Outfit-ExtraBold", size: 42) : Typo.displayLarge).foregroundStyle(Brand.sun)
                            .lineLimit(1).minimumScaleFactor(0.55)
                    }
                    .padding(.horizontal, 4).padding(.top, small ? 2 : 14).padding(.bottom, small ? 0 : 4)
                    .accessibilityElement(children: .combine)
                    HStack(spacing: 12) {
                        metric(offer.vehicle, offer.toPickup, small)
                        metric("point.topleft.down.curvedto.point.bottomright.up", offer.trip, small)
                    }
                    RouteLine(stops: offer.stops).padding(small ? 14 : 20).background(Brand.navy2, in: RoundedRectangle(cornerRadius: 24))
                    if offer.cash > 0 { CashCard(label: "À encaisser à la livraison", amount: offer.cash) }
                }
            }
            Group {
                if small {
                    HStack(spacing: 10) {
                        decline(72).frame(maxWidth: 120)
                        accept
                    }
                } else {
                    VStack(spacing: 10) { accept; decline(60) }
                }
            }
            .padding(.top, small ? 10 : 14)
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
    }

    private var accept: some View {
        BigButton(title: "Accepter", icon: "checkmark", color: Brand.goOnDark, textColor: .white, loading: busy, action: onAccept)
    }

    private func decline(_ height: CGFloat) -> some View {
        SecondaryButton(title: "Refuser", color: .white, minHeight: height, enabled: !busy, action: onDecline)
    }

    private func metric(_ icon: String, _ m: (value: String, label: String), _ small: Bool) -> some View {
        let layout = small ? AnyLayout(HStackLayout(spacing: 10)) : AnyLayout(VStackLayout(alignment: .leading, spacing: 8))
        return layout {
            Icon(icon, small ? 20 : 23).foregroundStyle(Brand.sun).frame(height: small ? 24 : 30)
            VStack(alignment: .leading, spacing: 0) {
                Text(m.value).font(small ? Typo.titleMedium : Typo.headline2).foregroundStyle(.white)
                Text(m.label).font(small ? Typo.bodySmall : Typo.bodyMedium).foregroundStyle(.white.opacity(0.8)).lineLimit(1).minimumScaleFactor(0.8)
            }
        }
        .padding(.horizontal, small ? 12 : 18).padding(.vertical, small ? 8 : 16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Brand.navy2, in: RoundedRectangle(cornerRadius: small ? 18 : 24))
        .accessibilityElement(children: .combine)
    }

    private var countdown: some View {
        ZStack {
            Circle().stroke(Brand.navy2, lineWidth: 7)
            Circle().trim(from: 0, to: CGFloat(left) / CGFloat(max(offer.seconds, 1)))
                .stroke(left <= 10 ? Brand.stopOnDark : Brand.sun, style: StrokeStyle(lineWidth: 7, lineCap: .round)).rotationEffect(.degrees(-90))
            Text("\(left)").font(Typo.headline2).foregroundStyle(.white).monospacedDigit()
        }
        .padding(3.5)
        .frame(width: 76, height: 76)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(left) secondes pour répondre")
    }
}
