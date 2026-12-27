import SwiftUI

/// Entrée du service Course : trajet tout de suite, location, proposer sa voiture, et ce qui est en cours.
struct CourseView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Course", onBack: { dismiss() })
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    entries
                    history
                }
                .padding(16)
            }
            .refreshable { await model.refreshCourse() }
        }
        .background(Brand.cloud)
        .onAppear { Task { await model.refreshCourse() } }
    }

    @ViewBuilder private var entries: some View {
        let rides = model.course?.ridesOpen == true
        if model.course?.testing == true { Banner(text: "Service en essai : seule l'équipe Izimboa le voit.", error: false) }
        if rides {
            CourseEntry(icon: "car.fill", title: "Commander un trajet", text: "Moto ou voiture, tout de suite. Le prix est affiché avant de commander.", strong: true) {
                model.openSigned(.newRide, reason: "Pour commander un trajet, connectez-vous une seule fois.")
            }
        }
        if model.course?.rentalsOpen == true {
            CourseEntry(icon: "calendar", title: "Louer une voiture", text: "À l'heure, au jour ou au mois, avec ou sans chauffeur. Choisissez dans le catalogue.", strong: !rides) {
                model.homePath.append(.catalog)
            }
            CourseEntry(icon: "key.fill", title: "Proposer ma voiture", text: "Vous la prêtez pour une période, aux prix que vous fixez.", strong: false) {
                model.openSigned(.myCars, reason: "Pour proposer votre voiture, connectez-vous une seule fois.")
            }
            if !rides {
                Text("Les trajets immédiats, en moto et en voiture, arrivent bientôt.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
            }
        }
    }

    @ViewBuilder private var history: some View {
        if !model.rides.isEmpty {
            SectionTitle("Mes trajets")
            ForEach(model.rides.prefix(10)) { r in
                Button { model.homePath.append(.ride(r.id)) } label: {
                    HistoryRow(icon: categoryIcon(r.category), title: "Vers \(r.dropoff.address)", sub: "\(formatDateTime(r.createdAt)) · \(fcfa(r.priceXaf))",
                               status: r.label, live: r.active)
                }
            }
        }
        if !model.rentals.isEmpty {
            SectionTitle("Mes locations")
            ForEach(model.rentals.prefix(10)) { r in
                Button { model.homePath.append(.rental(r.id)) } label: {
                    HistoryRow(icon: "calendar", title: r.vehicleName ?? "Véhicule à trouver", sub: "\(formatDateTime(r.startAt)) · \(r.duration)",
                               status: r.label, live: r.status == "PROPOSED" || r.status == "ACCEPTED")
                }
            }
        }
        if !model.signedIn {
            Text("Connectez-vous pour retrouver vos trajets et vos locations.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        }
    }
}

private struct CourseEntry: View {
    var icon: String
    var title: String
    var text: String
    var strong: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon).font(.system(size: 28)).frame(width: 38)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(Typo.title)
                    Text(text).font(Typo.bodySmall).opacity(0.85).multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
            }
            .foregroundStyle(strong ? Color.white : Brand.navy)
            .padding(18).frame(maxWidth: .infinity, alignment: .leading)
            .background(strong ? ServiceColor.ride : Color.white, in: RoundedRectangle(cornerRadius: 20))
        }
    }
}

private struct HistoryRow: View {
    var icon: String
    var title: String
    var sub: String
    var status: String
    var live: Bool

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: icon).font(.system(size: 22)).foregroundStyle(ServiceColor.ride).frame(width: 32)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(Typo.titleSmall).foregroundStyle(Brand.ink).lineLimit(1)
                Text(sub).font(Typo.bodySmall).foregroundStyle(Brand.slate).lineLimit(1)
                Text(status).font(.system(size: 16, weight: .bold)).foregroundStyle(live ? Brand.go : Brand.slate)
            }
            Spacer(minLength: 0)
        }
        .padding(14).background(Color.white, in: RoundedRectangle(cornerRadius: 16))
    }
}

private enum RidePicking { case none, pickup, dropoff }

/// Commander un trajet : départ, arrivée, moto ou voiture au prix affiché.
struct NewRideView: View {
    var onCreated: (Ride) -> Void
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth
    @Environment(\.dismiss) private var dismiss

    @State private var picking = RidePicking.none
    @State private var pickup: Picked?
    @State private var dropoff: Picked?
    @State private var note = ""
    @State private var phone = ""
    @State private var quote: RideQuote?
    @State private var category: String?
    @State private var quoteError: String?
    @State private var error: String?
    @State private var busy = false
    @State private var refresh = 0
    /// Un seul trajet même si l'on appuie deux fois ou si le réseau coupe pendant l'envoi.
    @State private var idempotencyKey = UUID().uuidString

    private struct QuoteKey: Equatable { var pickup: Picked?; var dropoff: Picked?; var refresh: Int }
    private var chosen: RideOption? { quote?.options.first { $0.category == category } }

    var body: some View {
        switch picking {
        case .pickup:
            PlacePickerView(title: "Où êtes-vous ?", initial: pickup, pinColor: Brand.navy,
                            onDone: { pickup = $0; picking = .none }, onBack: { picking = .none })
        case .dropoff:
            PlacePickerView(title: "Où allez-vous ?", initial: dropoff ?? pickup.map { Picked(at: $0.at, label: "") }, pinColor: ServiceColor.ride,
                            onDone: { dropoff = $0; picking = .none }, onBack: { picking = .none })
        case .none:
            form
        }
    }

    private var form: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Commander un trajet", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    Card {
                        SectionTitle("Départ")
                        PlaceButton(value: pickup, empty: "Où le chauffeur vous retrouve-t-il ?", color: Brand.navy) { picking = .pickup }
                        SectionTitle("Arrivée")
                        PlaceButton(value: dropoff, empty: "Où allez-vous ?", color: ServiceColor.ride) { picking = .dropoff }
                        Field(label: "Repère au départ (facultatif)", text: $note, placeholder: "Portail bleu, devant la pharmacie…")
                        if auth.session?.phone == nil {
                            Field(label: "Votre téléphone", text: $phone, placeholder: "6 99 12 34 56", keyboard: .phonePad,
                                  hint: "Le chauffeur vous appelle s'il ne vous trouve pas.")
                        }
                    }
                    Card {
                        SectionTitle("Moto ou voiture")
                        options
                    }
                    if let error { Banner(text: error) { self.error = nil } }
                }
                .padding(16)
            }
            .scrollDismissesKeyboard(.interactively)
            VStack {
                BigButton(title: chosen.map { "Commander · \(fcfa($0.priceXaf))" } ?? "Commander", loading: busy,
                          enabled: chosen != nil || pickup == nil || dropoff == nil) { Task { await order() } }
            }
            .padding(16).background(Color.white)
        }
        .background(Brand.cloud)
        .onAppear {
            if phone.isEmpty { phone = formatPhone(auth.session?.phone) }
            if model.demo && pickup == nil {
                pickup = Picked(at: LatLng(lat: 4.0511, lng: 9.7679), label: "Akwa, Douala")
                dropoff = Picked(at: LatLng(lat: 4.0735, lng: 9.7438), label: "Bonamoussadi, Douala")
            }
        }
        .task(id: QuoteKey(pickup: pickup, dropoff: dropoff, refresh: refresh)) { await loadQuote() }
    }

    @ViewBuilder private var options: some View {
        if pickup == nil || dropoff == nil {
            Text("Le prix s'affiche dès que le départ et l'arrivée sont choisis.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        } else if let quoteError {
            Text(quoteError).font(Typo.bodySmall).foregroundStyle(Brand.stop)
        } else if let q = quote {
            Text("Trajet de \(distanceText(q.distanceMeters))").font(Typo.bodySmall).foregroundStyle(Brand.slate)
            ForEach(q.options, id: \.category) { o in
                OptionRow(option: o, selected: o.category == category) { category = o.category }
            }
            Text("Vous payez en espèces au chauffeur, à l'arrivée.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        } else {
            Text("Calcul du prix…").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        }
    }

    private func loadQuote() async {
        guard let from = pickup, let to = dropoff else { return }
        quote = nil; quoteError = nil
        do {
            let q = try await model.service.rideQuote(RideQuoteBody(pickup: from.at, dropoff: to.at))
            quote = q
            if !q.options.contains(where: { $0.category == category }) { category = q.options.first?.category }
        } catch let e as ApiError { quoteError = e.message } catch {}
    }

    private func order() async {
        guard let from = pickup else { error = "Choisissez le lieu de départ."; return }
        guard let to = dropoff else { error = "Choisissez où vous allez."; return }
        guard isCameroonPhone(phone) else { error = "Indiquez un numéro camerounais à 9 chiffres."; return }
        guard let chosen else { return }
        let text = note.trimmingCharacters(in: .whitespacesAndNewlines)
        busy = true; error = nil
        defer { busy = false }
        do {
            onCreated(try await model.service.createRide(
                NewRide(category: chosen.category, pickup: from.at, pickupAddress: from.label, dropoff: to.at, dropoffAddress: to.label,
                        note: text.isEmpty ? nil : String(text.prefix(300)), name: auth.session?.name, phone: phone, expectedPriceXaf: chosen.priceXaf),
                idempotencyKey: idempotencyKey))
        } catch let e as ApiError {
            error = e.message
            if e.code == "ride-price-changed" { refresh += 1 }
            if e.code == "ride-already-active" { dismiss() }
        } catch {
            self.error = "Commande impossible. Réessayez."
        }
    }
}

private struct OptionRow: View {
    var option: RideOption
    var selected: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: categoryIcon(option.category)).font(.system(size: 26)).foregroundStyle(ServiceColor.ride).frame(width: 36)
                Text(categoryName(option.category)).font(Typo.title)
                Spacer()
                Text(fcfa(option.priceXaf)).font(Typo.title)
            }
            .foregroundStyle(Brand.navy).padding(16)
            .background(selected ? ServiceColor.ride.opacity(0.10) : Color.white, in: RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(selected ? ServiceColor.ride : Brand.line, lineWidth: 2))
        }
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Suivi d'un trajet : actualisé toutes les 5 s tant qu'il est en cours, chauffeur sur la carte.
struct RideView: View {
    var id: String
    var onAgain: () -> Void
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var ride: Ride?
    @State private var driver: LivePosition?
    @State private var error: String?
    @State private var confirmCancel = false
    @State private var busy = false

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: ride?.reference ?? "Trajet", onBack: { dismiss() })
            if let r = ride {
                ScrollView {
                    TrackingMap(pins: pins(r)).frame(height: 230)
                    VStack(spacing: 14) {
                        if let error { Banner(text: error) { self.error = nil } }
                        status(r)
                        if let d = r.driver, r.status != "CANCELLED" { driverCard(r, d) }
                        code(r)
                        if r.status == "COMPLETED" { rating(r) }
                        trip(r)
                        if r.canCancel == true { cancelButtons(r) }
                    }
                    .padding(16)
                }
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

    private func poll() async {
        while !Task.isCancelled {
            do {
                let fresh = try await model.service.ride(id)
                ride = fresh; error = nil
                driver = fresh.active && fresh.status != "REQUESTED" ? (try? await model.service.driverPosition(id)) ?? nil : nil
                if !fresh.active { return }
            } catch let e as ApiError {
                if ride == nil { error = e.message }
            } catch {}
            try? await Task.sleep(nanoseconds: 5_000_000_000)
        }
    }

    private func act(_ action: @escaping () async throws -> Ride) {
        Task {
            busy = true; error = nil
            do { ride = try await action() } catch let e as ApiError { error = e.message } catch {}
            busy = false
        }
    }

    private func pins(_ r: Ride) -> [MapPin] {
        var pins = [MapPin(id: "p", at: r.pickup.at, color: Brand.navy, label: "Départ"),
                    MapPin(id: "d", at: r.dropoff.at, color: ServiceColor.ride, label: "Arrivée")]
        if let c = driver { pins.append(MapPin(id: "c", at: LatLng(lat: c.lat, lng: c.lng), color: Brand.go, label: "Chauffeur")) }
        return pins
    }

    private func status(_ r: Ride) -> some View {
        Card {
            HStack {
                Text(r.label).font(Typo.title).foregroundStyle(Brand.navy)
                Spacer()
                if driver != nil { Pill(text: "En direct", background: Brand.goSoft, foreground: Brand.go) }
            }
            if r.status == "REQUESTED" {
                Text("Nous proposons votre trajet aux chauffeurs les plus proches. Gardez l'application ouverte.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
            } else if r.status == "NO_DRIVER" {
                Text("Personne n'est libre près de vous pour l'instant. Rien n'est à payer.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                BigButton(title: "Commander à nouveau", action: onAgain)
            } else if r.status == "CANCELLED", let reason = r.cancelReason {
                Text(reason).font(Typo.bodySmall).foregroundStyle(Brand.slate)
            }
        }
    }

    private func driverCard(_ r: Ride, _ d: RideDriver) -> some View {
        Card {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(d.name ?? "Votre chauffeur").font(Typo.title).foregroundStyle(Brand.navy)
                    if let n = d.rating { Text("★ \(km(n))").font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                    Text([d.vehicle, d.color].compactMap { $0 }.joined(separator: " · ")).font(Typo.body).foregroundStyle(Brand.ink)
                    if let p = d.plate { Pill(text: p, background: Brand.sunSoft, foreground: Brand.navy) }
                }
                Spacer()
                if r.active, let phone = d.phone { CallButton(phone: phone) }
            }
            if r.active { Text("Vérifiez la plaque avant de monter.").font(Typo.bodySmall).foregroundStyle(Brand.slate) }
        }
    }

    @ViewBuilder private func code(_ r: Ride) -> some View {
        if let code = r.startCode, !code.isEmpty, r.active, r.status != "REQUESTED" {
            Card(color: Brand.navy) {
                Text("Code de départ").font(Typo.titleSmall).foregroundStyle(.white)
                Text(code.map(String.init).joined(separator: " ")).font(.system(size: 38, weight: .black)).foregroundStyle(.white)
                Text("Donnez-le au chauffeur quand vous êtes à bord, pour démarrer le trajet.").font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
            }
        }
    }

    private func rating(_ r: Ride) -> some View {
        Card {
            SectionTitle(r.stars == nil ? "Comment s'est passé le trajet ?" : "Merci pour votre note")
            HStack {
                ForEach(1...5, id: \.self) { n in
                    Button { act { try await model.service.rateRide(r.id, RatingBody(stars: n)) } } label: {
                        Image(systemName: n <= (r.stars ?? 0) ? "star.fill" : "star").font(.system(size: 32)).foregroundStyle(Brand.sun)
                            .frame(maxWidth: .infinity, minHeight: 48)
                    }
                    .disabled(busy || r.stars != nil)
                    .accessibilityLabel("\(n) sur 5")
                }
            }
        }
    }

    private func trip(_ r: Ride) -> some View {
        Card {
            StopLine(label: "Départ", address: r.pickup.address, landmark: r.note, color: Brand.navy)
            StopLine(label: "Arrivée", address: r.dropoff.address, color: ServiceColor.ride)
            PriceLine(label: "\(categoryName(r.category)) · \(distanceText(r.distanceMeters))", value: fcfa(r.priceXaf), strong: true)
            Text("En espèces au chauffeur, à l'arrivée.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        }
    }

    @ViewBuilder private func cancelButtons(_ r: Ride) -> some View {
        if confirmCancel {
            Card(color: Brand.stopSoft) {
                Text("Annuler ce trajet ?").font(Typo.body).foregroundStyle(Brand.stop)
                HStack(spacing: 12) {
                    SecondaryButton(title: "Garder") { confirmCancel = false }
                    BigButton(title: "Annuler", color: Brand.stop, loading: busy) { act { try await model.service.cancelRide(r.id) } }
                }
            }
        } else {
            SecondaryButton(title: "Annuler le trajet", color: Brand.stop) { confirmCancel = true }
        }
    }
}

struct CallButton: View {
    var phone: String
    @Environment(\.openURL) private var openURL

    var body: some View {
        Button {
            if let url = URL(string: "tel:" + phone.filter { $0.isNumber || $0 == "+" }) { openURL(url) }
        } label: {
            Label("Appeler", systemImage: "phone.fill").font(.system(size: 16, weight: .bold)).foregroundStyle(.white)
                .padding(.horizontal, 16).frame(minHeight: 48).background(ServiceColor.ride, in: Capsule())
        }
    }
}
