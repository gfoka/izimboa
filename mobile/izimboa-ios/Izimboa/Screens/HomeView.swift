import SwiftUI

/// Accueil : les services d'Izimboa et les derniers envois.
struct HomeView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(greeting).font(Typo.headline).foregroundStyle(Brand.navy).padding(.top, 16)
                Text("Que voulez-vous faire aujourd'hui ?").font(Typo.body).foregroundStyle(Brand.slate)
                HStack(spacing: 12) {
                    ServiceCard(title: "Colis", sub: "Dès 1 000 F", icon: "shippingbox.fill", color: ServiceColor.parcel, open: true) { model.startParcel() }
                    ServiceCard(title: "Course", sub: rideSub, icon: "car.fill", color: ServiceColor.ride,
                                open: model.course?.open == true) { model.openCourse() }
                    ServiceCard(title: "Manger", sub: "Bientôt", icon: "fork.knife", color: ServiceColor.eat, open: false) { model.homePath = [.soon("Manger")] }
                }
                .padding(.top, 20)

                if let ride = model.rides.first(where: { $0.active }) {
                    Button { model.homePath = [.ride(ride.id)] } label: {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(ride.label).font(Typo.titleSmall)
                            Text("Vers \(ride.dropoff.address). Toucher pour suivre.").font(Typo.bodySmall).multilineTextAlignment(.leading)
                        }
                        .foregroundStyle(.white).padding(18).frame(maxWidth: .infinity, alignment: .leading)
                        .background(ServiceColor.ride, in: RoundedRectangle(cornerRadius: 20))
                    }
                    .padding(.top, 16)
                }

                Button { model.startParcel() } label: {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Envoyez un colis dans votre ville").font(Typo.titleSmall).foregroundStyle(.white)
                        Text("Douala et Yaoundé. Le prix s'affiche avant de commander, et votre destinataire suit le livreur en direct.")
                            .font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85)).multilineTextAlignment(.leading)
                    }
                    .padding(18).frame(maxWidth: .infinity, alignment: .leading)
                    .background(Brand.navy, in: RoundedRectangle(cornerRadius: 20))
                }
                .padding(.top, 20)

                HStack {
                    SectionTitle("Mes derniers envois")
                    Spacer()
                    if let r = model.recent, !r.isEmpty {
                        Button("Tout voir") { model.tab = .deliveries }.font(Typo.bodySmall).foregroundStyle(ServiceColor.parcel)
                    }
                }
                .padding(.top, 24)

                if let recent = model.recent {
                    if recent.isEmpty {
                        Text("Aucun envoi pour l'instant. Touchez « Colis » pour commencer.").font(Typo.bodySmall).foregroundStyle(Brand.slate).padding(.vertical, 8)
                    } else {
                        ForEach(recent.prefix(3)) { d in
                            Button { model.homePath = [.delivery(id: d.id, justCreated: false)] } label: { DeliveryRow(d: d) }
                        }
                    }
                } else {
                    Text("Connectez-vous pour retrouver vos envois.").font(Typo.bodySmall).foregroundStyle(Brand.slate).padding(.vertical, 8)
                }
            }
            .padding(.horizontal, 20).padding(.bottom, 24)
        }
        .background(Brand.cloud)
        .toolbar(.hidden, for: .navigationBar)
        .refreshable { await model.refreshRecent(); await model.refreshCourse() }
        .onAppear { Task { await model.refreshCourse() } }
    }

    private var rideSub: String {
        if model.course?.ridesOpen == true { return "Trajet, location" }
        return model.course?.rentalsOpen == true ? "Location" : "Bientôt"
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
    var open: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 0) {
                Image(systemName: icon).font(.system(size: 22, weight: .semibold)).foregroundStyle(.white)
                    .frame(width: 42, height: 42).background(.white.opacity(0.22), in: RoundedRectangle(cornerRadius: 12))
                Spacer(minLength: 22)
                Text(title).font(Typo.titleSmall).foregroundStyle(.white)
                Text(sub).font(.system(size: 14)).foregroundStyle(.white.opacity(0.9)).lineLimit(2)
            }
            .padding(14).frame(maxWidth: .infinity, minHeight: 128, alignment: .leading)
            .background(open ? color : color.opacity(0.55), in: RoundedRectangle(cornerRadius: 20))
        }
        .accessibilityLabel("\(title), \(sub)")
    }
}

/// Une ligne de la liste des envois.
struct DeliveryRow: View {
    var d: DeliverySummary

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "shippingbox.fill").foregroundStyle(ServiceColor.parcel)
                .frame(width: 44, height: 44).background(Brand.sunSoft, in: RoundedRectangle(cornerRadius: 12))
            VStack(alignment: .leading, spacing: 2) {
                Text(d.recipientName.map { "Pour \($0)" } ?? d.reference).font(Typo.titleSmall).foregroundStyle(Brand.ink).lineLimit(1)
                Text([d.dropoffAddress, formatDateTime(d.createdAt)].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "))
                    .font(Typo.bodySmall).foregroundStyle(Brand.slate).lineLimit(1)
            }
            Spacer(minLength: 4)
            StatusPill(status: d.status)
        }
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }
}
