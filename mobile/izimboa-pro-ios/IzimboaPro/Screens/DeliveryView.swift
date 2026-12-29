import SwiftUI

private enum Mode { case main, code, problem }

/// Livraison en cours, une action principale à la fois.
struct DeliveryView: View {
    var delivery: Delivery
    @ObservedObject var courier: Courier
    @State private var mode = Mode.main

    private var d: Delivery { delivery }
    private var s: Courier.State { courier.state }

    var body: some View {
        Group {
            switch (d.status, mode) {
            case (.delivered, _):
                DoneScreen(ok: true, title: "Livraison réussie !", detail: d.pricing.codAmount > 0
                    ? "Vous avez encaissé \(fcfa(d.pricing.codAmount)).\nGardez-le pour le reversement du soir." : nil) { courier.closeFinishedDelivery() }
            case (.returned, _):
                DoneScreen(ok: false, title: "Colis rapporté au vendeur", detail: nil) { courier.closeFinishedDelivery() }
            case (.cancelled, _), (.created, _):
                DoneScreen(ok: false, title: "Course annulée", detail: nil) { courier.closeFinishedDelivery() }
            case (_, .code):
                CodeView(hint: d.pricing.codAmount > 0 ? "Encaissez \(fcfa(d.pricing.codAmount)), puis demandez le code reçu sur WhatsApp."
                                                       : "Demandez au client le code reçu sur WhatsApp.",
                         button: "VALIDER LA LIVRAISON", busy: s.busy, message: s.message,
                         onSubmit: { code in await courier.deliver(code) }, onBack: { mode = .main; courier.clearMessage() })
            case (_, .problem):
                ProblemPage(onBack: { mode = .main }) {
                    Text("Votre position est enregistrée avec le signalement.").font(Typo.body).foregroundStyle(Brand.slate)
                    ForEach(failureReasons, id: \.self) { r in
                        SecondaryButton(title: r, color: Brand.stop, enabled: !s.busy) { mode = .main; Task { await courier.fail(r) } }
                    }
                }
            default: step
            }
        }
        .onChange(of: d.status) { _ in mode = .main }
    }

    private var step: some View {
        let toPickup = d.status.headingToPickup
        let stop = toPickup ? d.pickup : d.dropoff
        let phone = toPickup ? d.pickupPhone : d.recipientPhone
        return StepPage(reference: d.reference, badge: d.express ? "EXPRESS" : nil, first: "Ramassage", second: "Livraison", onSecond: !toPickup) {
            Card {
                Text(toPickup ? "ALLEZ RAMASSER LE COLIS" : "ALLEZ LIVRER").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                Text(stop.address).font(Typo.headline2).foregroundStyle(Brand.navy)
                if let l = stop.landmark { Text(l).font(Typo.titleSmall).foregroundStyle(Brand.ink) }
                Text(toPickup ? "Vendeur" : d.recipientName).font(Typo.body).foregroundStyle(Brand.slate)
                ContactRow(phone: phone, lat: stop.lat, lng: stop.lng)
            }
            if d.pricing.codAmount > 0, !toPickup { CashBox(label: "À ENCAISSER", amount: d.pricing.codAmount) }
            if let p = d.packageDescription { Label(p, systemImage: "shippingbox.fill").font(Typo.body).foregroundStyle(Brand.slate).padding(.horizontal, 4) }
            if d.status == .failed { Banner(text: "Échec signalé. Faites une nouvelle tentative ou rapportez le colis au vendeur.") }
            if let m = s.message { Banner(text: m, onClose: { courier.clearMessage() }) }
            else if let i = s.info { Banner(text: i, error: false, onClose: { courier.clearMessage() }) }
            else if s.pendingActions > 0 {
                Label("\(s.pendingActions) action(s) en attente de réseau, envoi automatique.", systemImage: "clock.arrow.circlepath")
                    .font(Typo.bodySmall).foregroundStyle(Brand.slate).padding(.horizontal, 4)
            }
        } bottom: {
            let label = d.status.nextAction.rawValue
            switch d.status.nextAction {
            case .pickUp: BigButton(title: label, icon: "shippingbox.fill", loading: s.busy) { Task { await courier.pickUp() } }
            case .depart: BigButton(title: label, icon: "arrow.right", loading: s.busy) { Task { await courier.depart() } }
            case .enterCode:
                BigButton(title: label, icon: "checkmark.circle.fill", color: Brand.go, textColor: .white, enabled: !s.busy) { mode = .code }
                ProblemLink { mode = .problem }
            case .afterFailure:
                if d.attempts < 2 { BigButton(title: label, icon: "arrow.clockwise", loading: s.busy) { Task { await courier.retry() } } }
                BigButton(title: "RAPPORTER AU VENDEUR", icon: "arrow.uturn.backward", color: Brand.navy, textColor: .white, enabled: !s.busy) {
                    Task { await courier.returnToSender() }
                }
            case .none: EmptyView()
            }
        }
    }
}

/// Appeler, WhatsApp, Itinéraire.
struct ContactRow: View {
    var phone: String?
    var lat: Double
    var lng: Double

    var body: some View {
        HStack {
            if let phone {
                RoundAction(icon: "phone.fill", label: "Appeler", color: Brand.navy) { Phone.call(phone) }
                RoundAction(icon: "message.fill", label: "WhatsApp", color: Brand.whatsApp) { Phone.whatsApp(phone) }
            }
            RoundAction(icon: "location.north.fill", label: "Itinéraire", color: Brand.sun) { Phone.navigate(lat, lng) }
        }
        .padding(.top, 6)
    }
}

/// Étape en cours : référence et progression en haut, contenu, grande action en bas.
struct StepPage<Content: View, Bottom: View>: View {
    var reference: String
    var badge: String?
    var first: String
    var second: String
    var onSecond: Bool
    @ViewBuilder var content: Content
    @ViewBuilder var bottom: Bottom

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                HStack {
                    Text(reference).font(Typo.titleSmall).foregroundStyle(.white.opacity(0.85))
                    Spacer()
                    if let badge { Pill(text: badge) }
                }
                HStack(spacing: 8) {
                    dot("1", first, active: !onSecond, done: onSecond)
                    Rectangle().fill(onSecond ? Brand.sun : .white.opacity(0.25)).frame(height: 3)
                    dot("2", second, active: onSecond, done: false)
                }
            }
            .padding(.horizontal, 20).padding(.vertical, 14)
            .background(Brand.navy.ignoresSafeArea(edges: .top))
            ScrollView { VStack(alignment: .leading, spacing: 14) { content }.padding(16) }
            VStack(spacing: 10) { bottom }.padding(.horizontal, 16).padding(.vertical, 12)
        }
        .background(Brand.cloud.ignoresSafeArea())
    }

    private func dot(_ n: String, _ label: String, active: Bool, done: Bool) -> some View {
        HStack(spacing: 8) {
            Text(done ? "✓" : n).font(Typo.titleSmall).foregroundStyle(active || done ? Brand.navy : .white)
                .frame(width: 32, height: 32).background(active || done ? Brand.sun : .white.opacity(0.2), in: Circle())
            Text(label).font(Typo.titleSmall).foregroundStyle(.white.opacity(active ? 1 : 0.7)).fixedSize()
        }
        .accessibilityElement(children: .combine)
    }
}

/// Code du client (remise d'un colis, départ d'un passager) : 4 grandes cases et un pavé numérique géant.
struct CodeView: View {
    var hint: String
    var button: String
    var busy: Bool
    var message: String?
    var onSubmit: (String) async -> Void
    var onBack: () -> Void
    @State private var code = ""

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            BackLink(action: onBack)
            Text("Code du client").font(Typo.headline).foregroundStyle(Brand.navy)
            Text(hint).font(Typo.body).foregroundStyle(Brand.slate).fixedSize(horizontal: false, vertical: true)
            HStack(spacing: 12) {
                ForEach(0..<4, id: \.self) { i in
                    Text(i < code.count ? String(Array(code)[i]) : " ").font(.system(size: 42, weight: .black)).foregroundStyle(Brand.navy)
                        .frame(maxWidth: .infinity).frame(height: 84)
                        .background(Color.white, in: RoundedRectangle(cornerRadius: 18))
                        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(i == code.count ? Brand.sun : Brand.line, lineWidth: 3))
                }
            }
            .padding(.top, 6)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Code saisi : \(code.isEmpty ? "vide" : code)")
            if let message { Banner(text: message) }
            Spacer(minLength: 4)
            VStack(spacing: 10) {
                ForEach(["123", "456", "789", " 0<"], id: \.self) { row in
                    HStack(spacing: 10) { ForEach(Array(row), id: \.self) { key($0) } }
                }
            }
            .disabled(busy)
            BigButton(title: button, color: Brand.go, textColor: .white, enabled: code.count == 4, loading: busy) {
                Task {
                    await onSubmit(code)
                    code = "" // refusé : on recommence sans avoir à effacer
                }
            }
        }
        .padding(16)
        .background(Brand.cloud.ignoresSafeArea())
    }

    @ViewBuilder private func key(_ k: Character) -> some View {
        if k == " " { Color.clear.frame(maxWidth: .infinity).frame(height: 64) } else {
            Button {
                if k == "<" { code = String(code.dropLast()) } else if code.count < 4 { code.append(k) }
            } label: {
                Group { if k == "<" { Image(systemName: "delete.left.fill") } else { Text(String(k)) } }
                    .font(.system(size: 28, weight: .heavy)).foregroundStyle(Brand.navy)
                    .frame(maxWidth: .infinity).frame(height: 64)
                    .background(k == "<" ? Brand.line : .white, in: RoundedRectangle(cornerRadius: 16))
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(k == "<" ? "Effacer" : String(k))
        }
    }
}
