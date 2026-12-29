import SwiftUI

/// Ce que montre une proposition, colis ou passager.
struct OfferCard {
    var title: String
    var pill: String?
    var seconds: Int
    var earning: Int64
    var approach: String
    var approachIcon: String
    var length: String
    var from: (label: String, address: String, note: String?)
    var to: (label: String, address: String, note: String?)
    var cash: Int64

    init(_ o: Offer) {
        let d = o.delivery
        title = "NOUVELLE COURSE"
        pill = d.express ? "EXPRESS" : nil
        seconds = o.secondsLeft
        earning = o.courierEarning
        approach = "\(distanceText(o.distanceToPickupMeters)) jusqu'au colis"
        approachIcon = "shippingbox.fill"
        length = "Course de \(distanceText(d.distanceMeters))"
        from = ("RAMASSAGE", d.pickupAddress, d.pickupLandmark)
        to = ("LIVRAISON", d.dropoffAddress, d.dropoffLandmark)
        cash = d.codAmount
    }

    init(_ o: RideOffer) {
        title = "NOUVEAU PASSAGER"
        pill = o.category == "MOTO" ? "MOTO" : "VOITURE"
        seconds = o.secondsLeft
        earning = o.driverEarningXaf
        approach = "\(distanceText(o.distanceToPickupMeters)) jusqu'au client"
        approachIcon = o.category == "MOTO" ? "bicycle" : "car.fill"
        length = "Trajet de \(distanceText(o.distanceMeters))"
        from = ("DÉPART", o.pickup.address, o.note)
        to = ("ARRIVÉE", o.dropoff.address, nil)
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
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                VStack(alignment: .leading, spacing: 6) {
                    Text(offer.title).font(Typo.titleSmall).foregroundStyle(Brand.sun)
                    if let pill = offer.pill { Pill(text: pill) }
                }
                Spacer()
                countdown
            }
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Vous gagnez").font(Typo.body).foregroundStyle(.white.opacity(0.85))
                        Text(fcfa(offer.earning)).font(Typo.displayLarge).lineLimit(1).minimumScaleFactor(0.6)
                    }
                    fact(offer.approachIcon, offer.approach)
                    fact("point.topleft.down.curvedto.point.bottomright.up", offer.length)
                    stop(offer.from, Brand.sun)
                    stop(offer.to, .white)
                    if offer.cash > 0 {
                        Label("À encaisser : \(fcfa(offer.cash))", systemImage: "banknote.fill").font(Typo.title).foregroundStyle(Brand.navy)
                            .padding(14).frame(maxWidth: .infinity, alignment: .leading).background(Brand.sunSoft, in: RoundedRectangle(cornerRadius: 16))
                    }
                }
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            VStack(spacing: 10) {
                BigButton(title: "ACCEPTER", icon: "checkmark", color: Brand.go, textColor: .white, loading: busy, action: onAccept)
                SecondaryButton(title: "Refuser", color: .white, enabled: !busy, action: onDecline)
            }
            .padding(.top, 12)
        }
        .foregroundStyle(.white)
        .padding(20)
        .background(Brand.navy.ignoresSafeArea())
        .task {
            while !Task.isCancelled {
                left = remaining(offer.seconds, since: receivedAt)
                if left == 0 { onExpired() }
                try? await Task.sleep(nanoseconds: 500_000_000)
            }
        }
    }

    private var countdown: some View {
        ZStack {
            Circle().stroke(.white.opacity(0.15), lineWidth: 7)
            Circle().trim(from: 0, to: CGFloat(left) / CGFloat(max(offer.seconds, 1)))
                .stroke(left <= 10 ? Color(hex: 0xFF6B5E) : Brand.sun, style: StrokeStyle(lineWidth: 7, lineCap: .round)).rotationEffect(.degrees(-90))
            Text("\(left)").font(Typo.headline2).monospacedDigit()
        }
        .frame(width: 72, height: 72)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(left) secondes pour répondre")
    }

    private func fact(_ icon: String, _ text: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon).font(.system(size: 20)).foregroundStyle(Brand.sun).frame(width: 28).accessibilityHidden(true)
            Text(text).font(Typo.titleSmall)
        }
    }

    private func stop(_ s: (label: String, address: String, note: String?), _ dot: Color) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Circle().fill(dot).frame(width: 14, height: 14).padding(.top, 5)
            VStack(alignment: .leading, spacing: 2) {
                Text(s.label).font(Typo.bodySmall).foregroundStyle(.white.opacity(0.7))
                Text(s.address).font(Typo.title)
                if let note = s.note { Text(note).font(Typo.body).foregroundStyle(.white.opacity(0.88)) }
            }
        }
    }
}
