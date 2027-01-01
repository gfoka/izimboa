import SwiftUI

/// Accueil : les services d'Izimboa et les derniers envois.
struct HomeView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(greeting).font(Typo.headline).foregroundStyle(Brand.navy).padding(.top, 20).accessibilityAddTraits(.isHeader)
                Text("Que voulez-vous faire aujourd'hui ?").font(Typo.body).foregroundStyle(Brand.slate).padding(.bottom, 20)

                if let ride = model.rides.first(where: { $0.active }) {
                    Button { model.homePath = [.ride(ride.id)] } label: {
                        Card(color: ServiceColor.ride) {
                            HStack(spacing: 14) {
                                IconTile(icon: categoryIcon(ride.category), tint: .white, background: .white.opacity(0.2))
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(ride.label).font(Typo.titleSmall).multilineTextAlignment(.leading)
                                    Text("Vers \(ride.dropoff.address)").font(Typo.bodySmall).lineLimit(1)
                                }
                                Spacer(minLength: 0)
                                Image(systemName: "chevron.right").font(.system(size: 16, weight: .semibold))
                            }
                            .foregroundStyle(.white)
                        }
                    }
                    .padding(.bottom, 12)
                }

                HStack(spacing: 12) {
                    ServiceCard(title: "Colis", sub: "Livré en ville dès 1\u{00A0}000\u{00A0}F", icon: "shippingbox.fill", color: ServiceColor.parcel,
                                background: ServiceColor.parcelSoft, open: true) { model.startParcel() }
                    ServiceCard(title: "Course", sub: rideSub, icon: "car.fill", color: ServiceColor.ride, background: ServiceColor.rideSoft,
                                open: model.course?.open == true) { model.openCourse() }
                }
                .fixedSize(horizontal: false, vertical: true)

                Button { model.homePath = [.soon("Manger")] } label: {
                    Card {
                        HStack(spacing: 14) {
                            IconTile(icon: "fork.knife", tint: ServiceColor.eat, background: ServiceColor.eatSoft)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Manger").font(Typo.titleSmall).foregroundStyle(Brand.navy)
                                Text("Les restaurants de votre quartier").font(Typo.bodySmall).foregroundStyle(Brand.slate).multilineTextAlignment(.leading)
                            }
                            Spacer(minLength: 0)
                            Pill(text: "Bientôt", background: Brand.cloud, foreground: Brand.slate)
                        }
                    }
                }
                .padding(.top, 12)

                HStack {
                    Text("Mes derniers envois").font(Typo.title).foregroundStyle(Brand.navy).accessibilityAddTraits(.isHeader)
                    Spacer()
                    if let r = model.recent, !r.isEmpty {
                        Button { model.tab = .deliveries } label: {
                            Text("Tout voir").font(Typo.titleTiny).foregroundStyle(Brand.sunText).frame(minHeight: 44).contentShape(Rectangle())
                        }
                    }
                }
                .frame(minHeight: 44).padding(.top, 24).padding(.bottom, 4)

                if let recent = model.recent, !recent.isEmpty {
                    VStack(spacing: 10) {
                        ForEach(recent.prefix(3)) { d in
                            Button { model.homePath = [.delivery(id: d.id, justCreated: false)] } label: { DeliveryRow(d: d) }
                        }
                    }
                } else {
                    Card(color: Brand.navy, spacing: 14) {
                        Text(model.recent == nil ? "Envoyez un colis dans votre ville" : "Aucun envoi pour l'instant").font(Typo.title).foregroundStyle(.white)
                        Text("Douala et Yaoundé. Le prix s'affiche avant de commander, et votre destinataire suit le livreur en direct.")
                            .font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
                        BigButton(title: "Envoyer un colis") { model.startParcel() }
                    }
                }
            }
            .padding(.horizontal, 16).padding(.bottom, 24)
        }
        .background(Brand.cloud)
        .toolbar(.hidden, for: .navigationBar)
        .refreshable { await model.refreshRecent(); await model.refreshCourse() }
        .onAppear { Task { await model.refreshCourse() } }
    }

    private var rideSub: String {
        if model.course?.ridesOpen == true { return "Moto, voiture et location" }
        return model.course?.rentalsOpen == true ? "Location de voiture" : "Moto et voiture"
    }

    private var greeting: String {
        if let n = auth.session?.name, !n.isEmpty { return "Bonjour \(n)" }
        return "Bonjour"
    }
}

private struct ServiceCard: View {
    var title: String
    var sub: String
    var icon: String
    var color: Color
    var background: Color
    var open: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 4) {
                    IconTile(icon: icon, tint: .white, background: color, size: 56)
                    Spacer(minLength: 0)
                    if open {
                        Image(systemName: "arrow.right").font(.system(size: 18, weight: .semibold)).foregroundStyle(Brand.navy)
                    } else {
                        Pill(text: "Bientôt", background: .white, foreground: Brand.slate)
                    }
                }
                Spacer(minLength: 28)
                Text(title).font(Typo.screenTitle).foregroundStyle(Brand.navy)
                Text(sub).font(Typo.bodySmall).foregroundStyle(Brand.ink).multilineTextAlignment(.leading)
            }
            .padding(18).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(background, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
        }
        .accessibilityLabel(open ? "\(title), \(sub)" : "\(title), bientôt")
    }
}

/// Une ligne de la liste des envois.
struct DeliveryRow: View {
    var d: DeliverySummary

    var body: some View {
        Card {
            HStack(spacing: 14) {
                IconTile(icon: "shippingbox.fill", tint: ServiceColor.parcel, background: Brand.sunSoft, size: 46)
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 8) {
                        Text(d.recipientName.map { "Pour \($0)" } ?? d.reference).font(Typo.titleSmall).foregroundStyle(Brand.navy).lineLimit(1)
                        Spacer(minLength: 0)
                        StatusPill(status: d.status)
                    }
                    if let a = d.dropoffAddress, !a.isEmpty { Text(a).font(Typo.bodySmall).foregroundStyle(Brand.ink).lineLimit(1) }
                    Text(formatDateTime(d.createdAt)).font(Typo.note).foregroundStyle(Brand.slate).lineLimit(1)
                }
            }
        }
    }
}
