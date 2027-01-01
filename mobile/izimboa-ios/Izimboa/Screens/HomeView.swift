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
                    ActiveCard(icon: categoryIcon(ride.category), color: ServiceColor.ride, title: ride.label, text: "Vers \(ride.dropoff.address)") {
                        model.homePath = [.ride(ride.id)]
                    }
                }
                if let meal = model.meals.first(where: { $0.active }) {
                    ActiveCard(icon: "fork.knife", color: ServiceColor.eat, title: meal.label, text: meal.restaurant.name) { model.homePath = [.food, .meal(meal.id)] }
                }

                HStack(spacing: 12) {
                    ServiceCard(title: "Colis", sub: "Livré en ville dès 1\u{00A0}000\u{00A0}F", icon: "shippingbox.fill", color: ServiceColor.parcel,
                                background: ServiceColor.parcelSoft) { model.startParcel() }
                    // Un service fermé par l'administration n'apparaît pas.
                    if model.course?.open == true {
                        ServiceCard(title: "Course", sub: rideSub, icon: "car.fill", color: ServiceColor.ride, background: ServiceColor.rideSoft) { model.openCourse() }
                    }
                }
                .fixedSize(horizontal: false, vertical: true)

                let eatOpen = model.food?.open == true
                if eatOpen || model.course?.eat == "SOON" {
                    Button { model.homePath = [eatOpen ? .food : .soon("Manger")] } label: {
                        Card {
                            HStack(spacing: 14) {
                                IconTile(icon: "fork.knife", tint: ServiceColor.eat, background: ServiceColor.eatSoft)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Manger").font(Typo.titleSmall).foregroundStyle(Brand.navy)
                                    Text(eatOpen ? "Commandez, le restaurant vous répond en direct" : "Les restaurants de votre quartier").font(Typo.bodySmall).foregroundStyle(Brand.slate).multilineTextAlignment(.leading)
                                }
                                Spacer(minLength: 0)
                                if eatOpen {
                                    Image(systemName: "chevron.right").font(.system(size: 16, weight: .semibold)).foregroundStyle(Brand.slate)
                                } else {
                                    Pill(text: "Bientôt", background: Brand.cloud, foreground: Brand.slate)
                                }
                            }
                        }
                    }
                    .padding(.top, 12)
                }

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
        .refreshable { await model.refreshRecent(); await model.refreshCourse(); await model.refreshFood() }
        .onAppear { Task { await model.refreshCourse(); await model.refreshFood() } }
    }

    private var rideSub: String {
        guard model.course?.ridesOpen == true else { return "Location de voiture" }
        return model.course?.rentalsOpen == true ? "Moto, voiture et location" : "Moto et voiture"
    }

    private var greeting: String {
        if let n = auth.session?.name, !n.isEmpty { return "Bonjour \(n)" }
        return "Bonjour"
    }
}

/// Trajet ou commande en cours, à retrouver d'un appui.
private struct ActiveCard: View {
    var icon: String
    var color: Color
    var title: String
    var text: String
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Card(color: color) {
                HStack(spacing: 14) {
                    IconTile(icon: icon, tint: .white, background: .white.opacity(0.2))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title).font(Typo.titleSmall).multilineTextAlignment(.leading)
                        Text(text).font(Typo.bodySmall).lineLimit(1)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right").font(.system(size: 16, weight: .semibold))
                }
                .foregroundStyle(.white)
            }
        }
        .padding(.bottom, 12)
    }
}

private struct ServiceCard: View {
    var title: String
    var sub: String
    var icon: String
    var color: Color
    var background: Color
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 4) {
                    IconTile(icon: icon, tint: .white, background: color, size: 56)
                    Spacer(minLength: 0)
                    Image(systemName: "arrow.right").font(.system(size: 18, weight: .semibold)).foregroundStyle(Brand.navy)
                }
                Spacer(minLength: 28)
                Text(title).font(Typo.screenTitle).foregroundStyle(Brand.navy)
                Text(sub).font(Typo.bodySmall).foregroundStyle(Brand.ink).multilineTextAlignment(.leading)
            }
            .padding(18).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(background, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
        }
        .accessibilityLabel("\(title), \(sub)")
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
