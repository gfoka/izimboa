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
                let cash = d.pricing.codAmount
                ResultScreen(ok: true, title: "Livraison réussie !", lines: cash > 0 ? [("Vous avez encaissé", cash)] : [],
                             note: cash > 0 ? "Gardez cet argent pour le reversement du soir." : nil) { courier.closeFinishedDelivery() }
            case (.returned, _):
                ResultScreen(ok: false, title: "Colis rapporté au vendeur") { courier.closeFinishedDelivery() }
            case (.cancelled, _), (.created, _):
                ResultScreen(ok: false, title: "Course annulée") { courier.closeFinishedDelivery() }
            case (_, .code):
                CodeView(hint: d.pricing.codAmount > 0 ? "Encaissez \(fcfa(d.pricing.codAmount)), puis demandez le code reçu sur WhatsApp."
                                                       : "Demandez au client le code reçu sur WhatsApp.",
                         button: "Valider la livraison", busy: s.busy, message: s.message,
                         onSubmit: { code in await courier.deliver(code) }, onBack: { mode = .main; courier.clearMessage() })
            case (_, .problem):
                ProblemPage(onBack: { mode = .main }) {
                    Text("Touchez le motif. Votre position est enregistrée avec le signalement.").font(Typo.body).foregroundStyle(Brand.slate)
                    ForEach(failureReasons, id: \.self) { r in
                        ReasonRow(icon: reasonIcon(r), text: r, enabled: !s.busy) { mode = .main; Task { await courier.fail(r) } }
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
        return StepPage(reference: d.reference, badge: d.express ? "Express" : nil, first: "Ramassage", second: "Livraison", onSecond: !toPickup) {
            DestinationCard(icon: toPickup ? "bag.fill" : "house.fill", action: toPickup ? "Allez ramasser le colis" : "Allez livrer",
                            who: toPickup ? "Vendeur" : d.recipientName, address: stop.address, landmark: stop.landmark, phone: phone, lat: stop.lat, lng: stop.lng)
            if d.pricing.codAmount > 0, !toPickup { CashCard(label: "À encaisser", amount: d.pricing.codAmount) }
            if let p = d.packageDescription { InfoCard(icon: "shippingbox.fill", label: "Le colis", text: p) }
            if toPickup { InfoCard(icon: "house.fill", label: "Ensuite, livraison à", text: d.dropoff.address) }
            if d.status == .failed { Banner(text: "Échec signalé. Faites une nouvelle tentative ou rapportez le colis au vendeur.") }
            if let m = s.message { Banner(text: m, onClose: { courier.clearMessage() }) }
            else if let i = s.info { Banner(text: i, error: false, onClose: { courier.clearMessage() }) }
            else if s.pendingActions > 0 {
                InfoCard(icon: "wifi.slash", label: s.pendingActions > 1 ? "\(s.pendingActions) actions en attente de réseau" : "1 action en attente de réseau",
                         text: "Envoi automatique dès que le réseau revient.")
            }
        } bottom: {
            let label = d.status.nextAction.rawValue
            switch d.status.nextAction {
            case .pickUp: BigButton(title: label, icon: "shippingbox.fill", loading: s.busy) { Task { await courier.pickUp() } }
            case .depart: BigButton(title: label, icon: Icon.moto, loading: s.busy) { Task { await courier.depart() } }
            case .enterCode:
                BigButton(title: label, icon: "checkmark.circle.fill", color: Brand.go, textColor: .white, enabled: !s.busy) { mode = .code }
                ProblemLink { mode = .problem }
            case .afterFailure:
                if d.attempts < 2 { BigButton(title: label, icon: Icon.moto, loading: s.busy) { Task { await courier.retry() } } }
                BigButton(title: "Rapporter au vendeur", icon: "arrow.uturn.backward", color: Brand.navy, textColor: .white, enabled: !s.busy) {
                    Task { await courier.returnToSender() }
                }
            case .none: EmptyView()
            }
        }
    }
}

private func reasonIcon(_ reason: String) -> String {
    switch reason {
    case "Destinataire absent": return "person.fill.xmark"
    case "Destinataire injoignable": return "phone.down.fill"
    case "Refuse le colis": return "nosign"
    case "Adresse introuvable": return "mappin.slash"
    case "Pas l'argent pour payer": return "banknote.fill"
    default: return "exclamationmark.triangle.fill"
    }
}

/// Où aller maintenant : la seule information à lire en roulant, puis trois gros boutons.
struct DestinationCard: View {
    var icon: String
    var action: String
    var who: String
    var address: String
    var landmark: String?
    var phone: String?
    var lat: Double
    var lng: Double

    var body: some View {
        Card(spacing: 0) {
            HStack(spacing: 12) {
                IconTile(icon: icon, tint: Brand.sunText, background: Brand.sunSoft, size: 44)
                VStack(alignment: .leading, spacing: 2) {
                    Text(action).font(Typo.label).foregroundStyle(Brand.sunText)
                    Text(who).font(Typo.bodyMedium).foregroundStyle(Brand.slate)
                }
            }
            Text(address).font(Typo.headline2).foregroundStyle(Brand.navy).padding(.top, 14)
            if let landmark { Text(landmark).font(Typo.body).foregroundStyle(Brand.ink).padding(.top, 6) }
            Rectangle().fill(Brand.line).frame(height: 1).padding(.vertical, 18)
            HStack(spacing: 0) {
                if let phone {
                    RoundAction(icon: "phone.fill", label: "Appeler", color: Brand.navy) { Phone.call(phone) }
                    RoundAction(icon: "message.fill", label: "WhatsApp", color: Brand.whatsApp) { Phone.whatsApp(phone) }
                }
                RoundAction(icon: "location.north.fill", label: "Itinéraire", color: Brand.sun, iconColor: Brand.navy) { Phone.navigate(lat, lng) }
            }
        }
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
                    Text(reference).font(Typo.label).foregroundStyle(.white.opacity(0.8))
                    Spacer()
                    if let badge { Pill(text: badge) }
                }
                .frame(minHeight: 32)
                HStack(spacing: 12) {
                    dot("1", first, active: !onSecond, done: onSecond)
                    Capsule().fill(onSecond ? Brand.sun : Brand.navy2).frame(height: 4)
                    dot("2", second, active: onSecond, done: false)
                }
            }
            .padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 20)
            .background(UnevenRoundedRectangle(bottomLeadingRadius: 28, bottomTrailingRadius: 28).fill(Brand.navy).ignoresSafeArea(edges: .top))
            ScrollView { VStack(alignment: .leading, spacing: 12) { content }.padding(16) }
            BottomBar { bottom }
        }
        .background(Brand.cloud.ignoresSafeArea())
        .statusBar(onDark: true)
    }

    private func dot(_ n: String, _ label: String, active: Bool, done: Bool) -> some View {
        HStack(spacing: 10) {
            Group { if done { Icon("checkmark", 16) } else { Text(n).font(Typo.titleMedium) } }
                .foregroundStyle(active || done ? Brand.navy : .white.opacity(0.75))
                .frame(width: 34, height: 34).background(active || done ? Brand.sun : Brand.navy2, in: Circle())
            Text(label).font(Typo.titleMedium).foregroundStyle(.white.opacity(active ? 1 : 0.75)).fixedSize()
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label)\(done ? ", fait" : active ? ", en cours" : "")")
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
        // Petit iPhone : cases et touches un peu moins hautes, pour que tout tienne sans défiler.
        GeometryReader { g in layout(small: g.size.height < 720) }
            .background(Brand.cloud.ignoresSafeArea())
            .statusBar(onDark: false)
    }

    private func layout(small: Bool) -> some View {
        VStack(spacing: 0) {
            BackTitle(title: "Code du client", onBack: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(hint).font(Typo.body).foregroundStyle(Brand.slate).fixedSize(horizontal: false, vertical: true)
                    HStack(spacing: 12) { ForEach(0..<4, id: \.self) { box($0, height: small ? 68 : 92) } }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel("Code saisi : \(code.isEmpty ? "vide" : code)")
                    if let message { Banner(text: message) }
                }
                .padding(.horizontal, 16)
            }
            VStack(spacing: 8) {
                ForEach(["123", "456", "789", " 0<"], id: \.self) { row in
                    HStack(spacing: 8) { ForEach(Array(row), id: \.self) { key($0, height: small ? 54 : 68) } }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .disabled(busy)
            BottomBar {
                BigButton(title: button, color: Brand.go, textColor: .white, enabled: code.count == 4, loading: busy) {
                    Task {
                        await onSubmit(code)
                        code = "" // refusé : on recommence sans avoir à effacer
                    }
                }
            }
        }
    }

    private func box(_ i: Int, height: CGFloat) -> some View {
        let digit = i < code.count ? String(Array(code)[i]) : " "
        let next = i == code.count
        let color = message != nil && code.isEmpty ? Brand.stop : next ? Brand.sun : i < code.count ? Brand.navy : Brand.line
        return Text(digit).font(Typo.display).foregroundStyle(Brand.navy)
            .frame(maxWidth: .infinity).frame(height: height)
            .background(Color.white, in: RoundedRectangle(cornerRadius: 20))
            .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(color, lineWidth: next ? 3 : 2))
    }

    @ViewBuilder private func key(_ k: Character, height: CGFloat) -> some View {
        if k == " " { Color.clear.frame(maxWidth: .infinity).frame(height: height) } else {
            let shape = RoundedRectangle(cornerRadius: 18)
            Button {
                if k == "<" { code = String(code.dropLast()) } else if code.count < 4 { code.append(k) }
            } label: {
                Group { if k == "<" { Icon("delete.left.fill", 24) } else { Text(String(k)).font(Typo.headline) } }
                    .foregroundStyle(Brand.navy)
                    .frame(maxWidth: .infinity).frame(height: height)
                    .background(k == "<" ? Brand.line : Color.white, in: shape)
                    .overlay(shape.strokeBorder(Brand.line, lineWidth: 1))
            }
            .buttonStyle(PressStyle())
            .accessibilityLabel(k == "<" ? "Effacer" : String(k))
        }
    }
}
