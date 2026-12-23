import SwiftUI

/// Mes envois, du plus récent au plus ancien.
struct DeliveriesView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth
    @State private var list: [DeliverySummary]?
    @State private var error: String?

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Mes envois", onBack: nil)
            if auth.session == nil {
                empty(title: "Connectez-vous", text: "Retrouvez ici vos envois et suivez vos livreurs.", button: "Se connecter") {
                    model.deliveriesPath = [.login(reason: "Pour voir vos envois, connectez-vous.", then: .none)]
                }
            } else {
                List {
                    if let error { Banner(text: error) { self.error = nil }.listRowSeparator(.hidden) }
                    if let l = list {
                        if l.isEmpty {
                            empty(title: "Aucun envoi pour l'instant", text: "Votre premier colis part en quelques minutes.", button: "Envoyer un colis") { model.startParcel() }
                                .listRowSeparator(.hidden).listRowBackground(Color.clear)
                        } else {
                            ForEach(l) { d in
                                Button { model.deliveriesPath.append(.delivery(id: d.id, justCreated: false)) } label: { DeliveryRow(d: d) }
                                    .listRowBackground(Color.white)
                            }
                        }
                    } else {
                        Text("Chargement…").font(Typo.body).foregroundStyle(Brand.slate).listRowBackground(Color.clear)
                    }
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
                .refreshable { await load() }
            }
        }
        .background(Brand.cloud)
        .toolbar(.hidden, for: .navigationBar)
        .task(id: auth.session) { if auth.session != nil { await load() } }
    }

    private func load() async {
        do { list = try await model.service.mine(); error = nil }
        catch let e as ApiError { error = e.message; if list == nil { list = [] } } catch {}
    }

    private func empty(title: String, text: String, button: String, action: @escaping () -> Void) -> some View {
        VStack(spacing: 8) {
            Text(title).font(Typo.title).foregroundStyle(Brand.navy)
            Text(text).font(Typo.body).foregroundStyle(Brand.slate).multilineTextAlignment(.center)
            BigButton(title: button, action: action).padding(.top, 12)
        }
        .padding(.vertical, 32).padding(.horizontal, 16).frame(maxWidth: .infinity)
    }
}

/// Suivi d'un envoi : étapes, livreur en direct sur la carte, code de remise, prix, annulation.
struct DeliveryView: View {
    var id: String
    var justCreated: Bool
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var d: Delivery?
    @State private var courier: LivePosition?
    @State private var error: String?
    @State private var confirmCancel = false
    @State private var busy = false

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: d?.reference ?? "Envoi", onBack: { dismiss() })
            if let x = d {
                ScrollView { content(x) }
            } else {
                VStack {
                    if let error { Banner(text: error) } else { Text("Chargement…").font(Typo.body).foregroundStyle(Brand.slate) }
                    Spacer()
                }
                .padding(16)
            }
        }
        .background(Brand.cloud)
        .task(id: id) { await poll() }
    }

    /// Actualisation toutes les 10 s tant que la livraison est en cours (position du livreur comprise).
    private func poll() async {
        while !Task.isCancelled {
            do {
                let fresh = try await model.service.delivery(id)
                d = fresh; error = nil
                courier = Statuses.moving.contains(fresh.status) ? (try? await model.service.courierPosition(id)) ?? nil : nil
                if Statuses.final.contains(fresh.status) { return }
            } catch let e as ApiError {
                if d == nil { error = e.message }
            } catch {}
            try? await Task.sleep(nanoseconds: 10_000_000_000)
        }
    }

    private func pins(_ x: Delivery) -> [MapPin] {
        var pins = [MapPin(id: "p", at: LatLng(lat: x.pickup.lat, lng: x.pickup.lng), color: Brand.navy, label: "Ramassage"),
                    MapPin(id: "d", at: LatLng(lat: x.dropoff.lat, lng: x.dropoff.lng), color: ServiceColor.parcel, label: "Livraison")]
        if let c = courier { pins.append(MapPin(id: "c", at: LatLng(lat: c.lat, lng: c.lng), color: Brand.go, label: "Livreur")) }
        return pins
    }

    @ViewBuilder private func content(_ x: Delivery) -> some View {
        VStack(spacing: 0) {
            TrackingMap(pins: pins(x)).frame(height: 230)
            VStack(spacing: 14) {
                if justCreated {
                    Banner(text: "Livraison commandée. Nous cherchons le livreur le plus proche, et votre destinataire reçoit le suivi sur WhatsApp.", error: false)
                }
                if let error { Banner(text: error) { self.error = nil } }
                Card {
                    HStack {
                        Text(Statuses.of(x.status)).font(Typo.title).foregroundStyle(Brand.navy)
                        Spacer()
                        if courier != nil { Pill(text: "Livreur en direct", background: Brand.goSoft, foreground: Brand.go) }
                    }
                    StepBar(status: x.status)
                    if let last = x.timeline?.last { Text("Mis à jour à \(formatTime(last.at))").font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                }
                if let code = x.handoverCode, !code.isEmpty, !Statuses.final.contains(x.status) {
                    Card(color: Brand.navy) {
                        Text("Code de remise").font(Typo.titleSmall).foregroundStyle(.white)
                        Text(code.map(String.init).joined(separator: " ")).font(.system(size: 38, weight: .black)).foregroundStyle(.white)
                        Text("Le destinataire le donne au livreur à la remise. Il l'a reçu sur WhatsApp ; ne le donnez qu'à lui.")
                            .font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
                    }
                }
                Card {
                    StopLine(label: "Ramassage", address: x.pickup.address, landmark: x.pickup.landmark, color: Brand.navy)
                    StopLine(label: "Livraison", address: x.dropoff.address, landmark: x.dropoff.landmark, color: ServiceColor.parcel)
                    Text([x.recipientName, formatPhone(x.recipientPhone)].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "))
                        .font(Typo.body).foregroundStyle(Brand.ink)
                    if let p = x.packageDescription { Text(p).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                    HStack(spacing: 16) {
                        if let phone = x.recipientPhone, let url = URL(string: "tel:" + phone.filter { $0.isNumber || $0 == "+" }) {
                            Button { openURL(url) } label: { Label("Appeler", systemImage: "phone.fill").font(.system(size: 16, weight: .semibold)) }
                        }
                        if let t = x.trackingUrl, let url = URL(string: t) {
                            ShareLink(item: url, message: Text("Votre colis Izimboa \(x.reference) est en route. Suivez le livreur ici :")) {
                                Label("Envoyer le suivi", systemImage: "square.and.arrow.up").font(.system(size: 16, weight: .semibold))
                            }
                        }
                    }
                    .foregroundStyle(Brand.navy)
                }
                Card {
                    SectionTitle("Prix")
                    PriceLine(label: "Course", value: fcfa(x.price.basePrice))
                    if (x.price.expressSurcharge ?? 0) > 0 { PriceLine(label: "Express", value: fcfa(x.price.expressSurcharge)) }
                    if (x.price.codCommission ?? 0) > 0 { PriceLine(label: "Commission sur l'encaissement", value: fcfa(x.price.codCommission)) }
                    PriceLine(label: "Frais Izimboa", value: fcfa(x.price.totalFee), strong: true)
                    if (x.price.codAmount ?? 0) > 0 { PriceLine(label: "À encaisser auprès du destinataire", value: fcfa(x.price.codAmount)) }
                }
                if Statuses.cancellable.contains(x.status) {
                    if confirmCancel {
                        Card(color: Brand.stopSoft) {
                            Text("Annuler cette livraison ? C'est gratuit tant que le colis n'est pas ramassé.").font(Typo.body).foregroundStyle(Brand.stop)
                            HStack(spacing: 12) {
                                SecondaryButton(title: "Garder") { confirmCancel = false }
                                BigButton(title: "Annuler", color: Brand.stop, loading: busy) {
                                    Task {
                                        busy = true
                                        do { d = try await model.service.cancel(x.id); confirmCancel = false; await model.refreshRecent() }
                                        catch let e as ApiError { error = e.message } catch {}
                                        busy = false
                                    }
                                }
                            }
                        }
                    } else {
                        SecondaryButton(title: "Annuler la livraison", color: Brand.stop) { confirmCancel = true }
                    }
                }
            }
            .padding(16)
        }
    }
}

private struct StepBar: View {
    var status: String
    var body: some View {
        let i = Statuses.progress.firstIndex(of: status) ?? -1
        HStack(spacing: 6) {
            ForEach(Statuses.progress.indices, id: \.self) { k in
                RoundedRectangle(cornerRadius: 3).fill(i >= k ? ServiceColor.parcel : Brand.line).frame(height: 6)
            }
        }
        .padding(.vertical, 4)
        .accessibilityLabel(Statuses.of(status))
    }
}

private struct StopLine: View {
    var label: String
    var address: String?
    var landmark: String?
    var color: Color
    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Circle().fill(color).frame(width: 12, height: 12).padding(.top, 6)
            VStack(alignment: .leading, spacing: 2) {
                Text(label).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                Text(address ?? "").font(Typo.body).foregroundStyle(Brand.ink)
                if let landmark { Text(landmark).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
            }
        }
    }
}
