import SwiftUI

/// Unité, durée, jour et heure de départ.
struct PeriodPicker: View {
    @Binding var period: RentalPeriod

    var body: some View {
        Picker("Unité", selection: $period.unit) {
            ForEach(RentalUnit.allCases, id: \.self) { Text($0.title).tag($0) }
        }
        .pickerStyle(.segmented)
        .onChange(of: period.unit) { u in period.quantity = min(period.quantity, u.max) }
        Stepper(value: $period.quantity, in: 1...period.unit.max) {
            HStack {
                Text("Durée").font(Typo.body).foregroundStyle(Brand.slate)
                Spacer()
                Text(period.unit.duration(period.quantity)).font(Typo.titleSmall).foregroundStyle(Brand.navy)
            }
        }
        DatePicker(selection: $period.start, in: Date()..., displayedComponents: [.date, .hourAndMinute]) {
            Text("Début").font(Typo.body).foregroundStyle(Brand.slate)
        }
        .environment(\.timeZone, doualaZone)
        .environment(\.locale, Locale(identifier: "fr_FR"))
    }
}

/// Choix à toucher, sur une ligne qui défile.
struct Chips: View {
    var options: [Choice]
    @Binding var selected: String?

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(options) { o in
                    let on = o.value == selected
                    Button { selected = o.value } label: {
                        Text(o.title).font(Typo.label).foregroundStyle(on ? Color.white : Brand.ink)
                            .padding(.horizontal, 16).frame(minHeight: 44)
                            .background(on ? Brand.navy : Color.white, in: Capsule())
                            .overlay(Capsule().strokeBorder(on ? Color.clear : Brand.line, lineWidth: 1))
                    }
                    .accessibilityAddTraits(on ? .isSelected : [])
                }
            }
        }
    }
}

/// Photo d'une voiture du catalogue, ou un dessin en attendant.
struct CarPhoto: View {
    var car: RentalCar
    var height: CGFloat

    var body: some View {
        ZStack {
            ServiceColor.rideSoft
            if car.hasPhoto {
                AsyncImage(url: Api.carPhotoURL(car.id)) { phase in
                    if let image = phase.image { image.resizable().scaledToFill() } else { placeholder }
                }
            } else {
                placeholder
            }
        }
        .frame(maxWidth: .infinity).frame(height: height).clipped()
        .accessibilityLabel(car.name)
    }

    private var placeholder: some View { Image(systemName: "car.fill").font(.system(size: 60)).foregroundStyle(ServiceColor.ride.opacity(0.55)) }
}

/// Catalogue : la période et la ville d'abord, puis les voitures libres, avec photo et prix pour cette durée.
struct CatalogView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var cars: [RentalCar]?
    @State private var error: String?

    private struct SearchKey: Equatable { var period: RentalPeriod; var city: String? }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Louer une voiture", onBack: { dismiss() })
            ScrollView {
                LazyVStack(spacing: 14) {
                    Card {
                        PeriodPicker(period: $model.period)
                        Chips(options: [Choice(value: nil, title: "Toutes les villes")] + CarTypes.cities, selected: $model.city)
                    }
                    if let error { Banner(text: error) }
                    results
                    Card(color: Brand.sunSoft) {
                        Text("Vous ne trouvez pas ?").font(Typo.titleSmall).foregroundStyle(Brand.navy)
                        Text("Dites-nous la voiture qu'il vous faut : nous la cherchons et vous proposons un prix.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                        SecondaryButton(title: "Décrire mon besoin") {
                            model.openSigned(.rentCar(nil), reason: "Pour envoyer votre demande, connectez-vous une seule fois.")
                        }
                    }
                }
                .padding(16)
            }
        }
        .background(Brand.cloud)
        .task(id: SearchKey(period: model.period, city: model.city)) { await load() }
    }

    @ViewBuilder private var results: some View {
        if let cars {
            if cars.isEmpty && error == nil {
                Text("Aucune voiture libre sur cette période. Changez les dates, ou décrivez-nous votre besoin.").font(Typo.body).foregroundStyle(Brand.slate)
            }
            ForEach(cars) { car in
                Button { model.homePath.append(.car(car)) } label: { CarCard(car: car, period: model.period) }
            }
        } else {
            Loading(text: "Recherche des voitures libres…")
        }
    }

    private func load() async {
        try? await Task.sleep(nanoseconds: 250_000_000)
        if Task.isCancelled { return }
        do {
            let found = try await model.service.cars(model.period, city: model.city)
            if !Task.isCancelled { cars = found; error = nil }
        } catch let e as ApiError {
            if !Task.isCancelled { error = e.message; cars = [] }
        } catch {}
    }
}

private struct CarCard: View {
    var car: RentalCar
    var period: RentalPeriod

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            CarPhoto(car: car, height: 180)
                .overlay(alignment: .topLeading) { Pill(text: driver, background: .white, foreground: Brand.navy).padding(12) }
            VStack(alignment: .leading, spacing: 4) {
                Text(car.name).font(Typo.title).foregroundStyle(Brand.navy).lineLimit(1)
                Text([car.city, car.features].filter { !$0.isEmpty }.joined(separator: " · ")).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                    .multilineTextAlignment(.leading)
                HStack {
                    VStack(alignment: .leading, spacing: 0) {
                        Text(total.map { fcfa($0) } ?? "Prix sur demande").font(Typo.screenTitle).foregroundStyle(Brand.navy)
                        if total != nil { Text("pour \(period.unit.duration(period.quantity))").font(Typo.note).foregroundStyle(Brand.slate) }
                    }
                    Spacer()
                    IconTile(icon: "arrow.right", tint: .white, background: ServiceColor.ride, size: 44)
                }
                .padding(.top, 6)
            }
            .padding(18)
        }
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(Brand.line, lineWidth: 1))
    }

    private var driver: String { car.driverOption == "OPTIONAL" ? "Chauffeur au choix" : CarTypes.name(car.driverOption, in: CarTypes.driverOptions) ?? "" }
    private var total: Int64? { car.estimate(period.unit, period.quantity, withDriver: car.driverOption == "REQUIRED") }
}

/// Fiche d'une voiture : photo, équipement, prix à l'heure, au jour, au mois.
struct CarView: View {
    var car: RentalCar
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: car.name, onBack: { dismiss() })
            ScrollView {
                CarPhoto(car: car, height: 250)
                VStack(spacing: 14) {
                    Card {
                        Text(car.city).font(Typo.titleSmall).foregroundStyle(Brand.navy)
                        if !car.features.isEmpty { Text(car.features).font(Typo.body).foregroundStyle(Brand.ink) }
                        Text(driverText).font(Typo.body).foregroundStyle(Brand.ink)
                        if let d = car.description { Text(d).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                        if car.availableTo != nil { Text(available).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                    }
                    Card {
                        SectionTitle("Prix", icon: "banknote.fill")
                        prices
                    }
                }
                .padding(16)
            }
            BottomBar {
                BigButton(title: "Louer cette voiture") {
                    model.openSigned(.rentCar(car), reason: "Pour louer cette voiture, connectez-vous une seule fois.")
                }
            }
        }
        .background(Brand.cloud)
    }

    private var driverText: String {
        switch car.driverOption {
        case "REQUIRED": return "Louée avec chauffeur."
        case "NEVER": return "Louée sans chauffeur : la personne qui conduit doit avoir son permis."
        default: return "Avec ou sans chauffeur, au choix."
        }
    }

    private var available: String {
        let from = car.availableFrom.map { "du \(formatDay($0)) " } ?? ""
        return "Disponible \(from)au \(formatDay(car.availableTo))"
    }

    @ViewBuilder private var prices: some View {
        ForEach(RentalUnit.allCases, id: \.self) { u in
            if let p = car.price(u) { PriceLine(label: "Par \(u.one)", value: fcfa(p)) }
        }
        if RentalUnit.allCases.allSatisfy({ car.price($0) == nil }) {
            Text("Sur demande : nous vous répondons avec un prix.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        }
        if car.driverOption != "NEVER" {
            ForEach(RentalUnit.allCases, id: \.self) { u in
                if let p = car.driverPrice(u), p > 0 { PriceLine(label: "Chauffeur, par \(u.one)", value: "+ \(fcfa(p))") }
            }
        }
        if let total = car.estimate(model.period.unit, model.period.quantity, withDriver: car.driverOption == "REQUIRED") {
            PriceLine(label: "Pour \(model.period.unit.duration(model.period.quantity))", value: fcfa(total), strong: true)
        }
    }
}

/// Demande de location, pour une voiture choisie ou pour un besoin à décrire (sans voiture).
struct RentalRequestView: View {
    var car: RentalCar?
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth
    @Environment(\.dismiss) private var dismiss
    @State private var withDriver: Bool
    @State private var driverName = ""
    @State private var driverPermit = ""
    @State private var pickup = ""
    @State private var note = ""
    @State private var phone = ""
    @State private var error: String?
    @State private var busy = false
    @State private var idempotencyKey = UUID().uuidString

    init(car: RentalCar?) {
        self.car = car
        _withDriver = State(initialValue: car?.driverOption != "NEVER")
    }

    private func clean(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }

    private var problem: String? {
        if model.period.past { return "La date de début est passée." }
        if car == nil && clean(note).isEmpty { return "Décrivez la voiture dont vous avez besoin." }
        if clean(pickup).isEmpty { return "Indiquez où vous voulez récupérer la voiture." }
        if !withDriver && clean(driverName).isEmpty { return "Indiquez le nom de la personne qui conduira." }
        if !withDriver && clean(driverPermit).isEmpty { return "Indiquez le numéro de son permis de conduire." }
        if !isCameroonPhone(phone) { return "Indiquez un numéro camerounais à 9 chiffres." }
        return nil
    }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: car?.name ?? "Décrire mon besoin", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    if car == nil {
                        Card {
                            SectionTitle("Votre besoin")
                            Field(label: "Quelle voiture, pour quoi faire ?", text: $note, placeholder: "Ex. 4x4 pour 5 personnes, Kribi")
                        }
                    }
                    Card {
                        SectionTitle("Période", icon: "calendar")
                        PeriodPicker(period: $model.period)
                    }
                    Card {
                        SectionTitle("Qui conduit ?", icon: "person.fill")
                        driver
                    }
                    Card {
                        Field(label: "Où récupérer la voiture ?", text: $pickup, placeholder: "Quartier, hôtel, aéroport…")
                        if car != nil { Field(label: "Message (facultatif)", text: $note) }
                        if auth.session?.phone == nil { Field(label: "Votre téléphone", text: $phone, placeholder: "6 99 12 34 56", keyboard: .phonePad) }
                    }
                    Card {
                        PriceLine(label: "Estimation", value: estimate, strong: true)
                        Text("Izimboa vérifie la voiture et vous envoie une offre avec le prix, la caution et les conditions. Rien n'est conclu avant votre accord.")
                            .font(Typo.bodySmall).foregroundStyle(Brand.slate)
                    }
                    if let error { Banner(text: error) { self.error = nil } }
                }
                .padding(16)
            }
            .scrollDismissesKeyboard(.interactively)
            BottomBar { BigButton(title: "Envoyer ma demande", loading: busy) { Task { await send() } } }
        }
        .background(Brand.cloud)
        .onAppear { if phone.isEmpty { phone = formatPhone(auth.session?.phone) } }
    }

    private var estimate: String {
        guard let total = car?.estimate(model.period.unit, model.period.quantity, withDriver: withDriver) else { return "Sur devis" }
        return fcfa(total)
    }

    @ViewBuilder private var driver: some View {
        if car?.driverOption == "REQUIRED" {
            Text("Le chauffeur vient avec la voiture. Son nom vous est donné avec l'offre.").font(Typo.body).foregroundStyle(Brand.ink)
        } else if car?.driverOption == "NEVER" {
            Text("Cette voiture se loue sans chauffeur.").font(Typo.body).foregroundStyle(Brand.ink)
        } else {
            ToggleRow(title: "Avec chauffeur", sub: withDriver ? "Son nom vous est donné avec l'offre" : "Vous conduisez, ou une personne que vous indiquez",
                      isOn: $withDriver, color: ServiceColor.ride)
        }
        if !withDriver {
            Field(label: "Nom de la personne qui conduit", text: $driverName)
            Field(label: "Numéro de son permis de conduire", text: $driverPermit, hint: "Le permis est vérifié à la remise des clés.")
        }
    }

    private func send() async {
        error = problem
        if error != nil { return }
        busy = true
        defer { busy = false }
        let text = String(clean(note).prefix(500))
        let body = NewRental(vehicleId: car?.id, unit: model.period.unit.rawValue, quantity: model.period.quantity, startAt: model.period.startAt,
                             withDriver: withDriver, driverName: withDriver ? nil : clean(driverName), driverPermit: withDriver ? nil : clean(driverPermit),
                             pickupAddress: String(clean(pickup).prefix(300)), note: text.isEmpty ? nil : text, name: auth.session?.name, phone: phone)
        do { model.rented(try await model.service.createRental(body, idempotencyKey: idempotencyKey)) }
        catch let e as ApiError { error = e.message } catch { self.error = "Envoi impossible. Réessayez." }
    }
}

/// Une location : la demande, puis l'offre d'Izimboa à accepter.
struct RentalView: View {
    var id: String
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var rental: Rental?
    @State private var error: String?
    @State private var busy = false
    @State private var confirmCancel = false

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: rental?.reference ?? "Location", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    if let error { Banner(text: error) }
                    if let r = rental {
                        status(r)
                        details(r)
                        driver(r)
                        price(r)
                        buttons(r)
                    } else if error == nil {
                        Loading()
                    }
                }
                .padding(16)
            }
            .refreshable { await run { try await model.service.rental(id) } }
        }
        .background(Brand.cloud)
        .task(id: id) { await run { try await model.service.rental(id) } }
    }

    private func run(_ action: () async throws -> Rental) async {
        busy = true; error = nil
        do { rental = try await action() } catch let e as ApiError { error = e.message } catch {}
        busy = false
    }

    private func status(_ r: Rental) -> some View {
        Card(color: r.status == "PROPOSED" ? Brand.sunSoft : r.status == "ACCEPTED" ? Brand.goSoft : .white) {
            Text(r.label).font(Typo.screenTitle).foregroundStyle(Brand.navy)
            Text(explanation(r)).font(Typo.body).foregroundStyle(Brand.ink)
        }
    }

    private func explanation(_ r: Rental) -> String {
        switch r.status {
        case "REQUESTED": return "Izimboa vérifie la voiture et prépare votre offre. Revenez ici pour la voir."
        case "PROPOSED": return "Lisez le prix et les conditions, puis acceptez pour réserver."
        case "ACCEPTED": return "Tout est réservé. Izimboa vous contacte pour la remise de la voiture."
        case "DECLINED": return r.reason ?? "Cette demande n'a pas pu aboutir."
        case "COMPLETED": return "Merci d'avoir loué avec Izimboa."
        default: return "Vous avez annulé cette demande."
        }
    }

    private func details(_ r: Rental) -> some View {
        Card {
            Text(r.vehicleName ?? "Véhicule à trouver").font(Typo.title).foregroundStyle(Brand.navy)
            PriceLine(label: "Début", value: formatDateTime(r.startAt))
            PriceLine(label: "Fin", value: formatDateTime(r.endAt))
            PriceLine(label: "Durée", value: r.duration)
            if let p = r.pickupAddress { StopLine(label: "Remise de la voiture", address: p, landmark: r.note, color: ServiceColor.ride) }
        }
    }

    private func driver(_ r: Rental) -> some View {
        Card {
            SectionTitle("Qui conduit", icon: "person.fill")
            Text(r.drivenBy?.name ?? (r.withDriver ? "Chauffeur donné avec l'offre" : "Vous")).font(Typo.body).foregroundStyle(Brand.ink)
            if let p = r.drivenBy?.permit { Text("Permis n° \(p)").font(Typo.bodySmall).foregroundStyle(Brand.slate) }
            if let p = r.drivenBy?.phone { CallButton(phone: p) }
        }
    }

    private func price(_ r: Rental) -> some View {
        Card {
            SectionTitle("Prix", icon: "banknote.fill")
            if let p = r.priceXaf {
                PriceLine(label: "Location", value: fcfa(p), strong: true)
                if let d = r.depositXaf, d > 0 { PriceLine(label: "Caution, rendue au retour", value: fcfa(d)) }
            } else {
                PriceLine(label: "Estimation", value: r.estimateXaf.map { fcfa($0) } ?? "Sur devis")
            }
            if let c = r.conditions { Text(c).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
        }
    }

    @ViewBuilder private func buttons(_ r: Rental) -> some View {
        if r.status == "PROPOSED" {
            BigButton(title: "Accepter · \(fcfa(r.priceXaf))", color: Brand.go, loading: busy) {
                Task { await run { try await model.service.acceptRental(r.id) } }
            }
        }
        if r.status == "PROPOSED" || r.status == "REQUESTED" {
            if confirmCancel {
                SecondaryButton(title: "Confirmer l'annulation", color: Brand.stop) { Task { await run { try await model.service.cancelRental(r.id) } } }
                    .disabled(busy)
            } else {
                SecondaryButton(title: r.status == "PROPOSED" ? "Refuser l'offre" : "Annuler ma demande", color: Brand.stop) { confirmCancel = true }
            }
        }
    }
}
