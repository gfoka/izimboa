import SwiftUI

/// Entrée de Manger : où livrer, restaurants qui y livrent, commandes passées.
struct FoodView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var picking = false
    @State private var rows: [Restaurant]?
    @State private var error: String?

    var body: some View {
        if picking {
            PlacePickerView(title: "Où livrer ?", initial: model.mealPlace, pinColor: ServiceColor.eat,
                            onDone: { model.mealPlace = $0; picking = false }, onBack: { picking = false })
        } else {
            VStack(spacing: 0) {
                ScreenHeader(title: "Manger", onBack: { dismiss() })
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        if model.food?.testing == true { Banner(text: "Service en essai : seule l'équipe Izimboa le voit.", error: false) }
                        ForEach(model.meals.filter(\.active)) { mealRow($0) }
                        Card {
                            SectionTitle("Livrer à", icon: "mappin.and.ellipse", tint: ServiceColor.eat)
                            PlaceButton(value: model.mealPlace, empty: "Choisissez votre adresse", color: ServiceColor.eat) { picking = true }
                        }
                        restaurants
                        let past = model.meals.filter { !$0.active }.prefix(10)
                        if !past.isEmpty {
                            SectionTitle("Mes commandes").padding(.top, 10)
                            ForEach(past) { mealRow($0) }
                        }
                    }
                    .padding(16)
                }
                .refreshable { await load(); await model.refreshFood() }
            }
            .background(Brand.cloud)
            .task(id: model.mealPlace) {
                rows = nil
                // Relu chaque minute : un restaurant ouvre ou ferme à tout moment.
                while !Task.isCancelled {
                    await load()
                    try? await Task.sleep(nanoseconds: rows == nil ? 5_000_000_000 : 60_000_000_000)
                }
            }
            .task { await model.refreshFood() }
        }
    }

    private func load() async {
        guard let at = model.mealPlace?.at else { return }
        do { rows = try await model.service.restaurants(near: at); error = nil } catch let e as ApiError { if rows == nil && !Task.isCancelled { error = e.message } } catch {}
    }

    private func mealRow(_ o: FoodOrder) -> some View {
        Button { model.homePath.append(.meal(o.id)) } label: {
            HistoryRow(icon: "fork.knife", title: o.restaurant.name, sub: "\(formatDateTime(o.createdAt)) · \(fcfa(o.totalXaf))", status: o.label, live: o.active,
                       tint: ServiceColor.eat, background: ServiceColor.eatSoft)
        }
    }

    @ViewBuilder private var restaurants: some View {
        if model.mealPlace == nil {
            Text("Nous montrons les restaurants qui livrent chez vous, avec le prix de la livraison.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        } else if let error {
            Banner(text: error)
        } else if let rows {
            if rows.isEmpty {
                EmptyState(icon: "fork.knife", title: "Pas encore de restaurant ici", text: "Aucun restaurant ne livre à cette adresse pour l'instant.",
                           tint: ServiceColor.eat, background: ServiceColor.eatSoft) { EmptyView() }
            }
            ForEach(rows) { r in
                Button { model.homePath.append(.menu(r.id)) } label: {
                    Card {
                        if let photo = r.photo { FoodPhoto(path: photo, height: 130) }
                        HStack(spacing: 10) {
                            Text(r.name).font(Typo.title).foregroundStyle(Brand.navy).multilineTextAlignment(.leading)
                            Spacer(minLength: 0)
                            OpenPill(open: r.open)
                        }
                        if !r.about.isEmpty { Text(r.about).font(Typo.bodySmall).foregroundStyle(Brand.slate).multilineTextAlignment(.leading) }
                        Text(r.delivery).font(Typo.bodySmall).foregroundStyle(Brand.ink).multilineTextAlignment(.leading)
                    }
                }
            }
        } else {
            Loading(text: "Recherche des restaurants…")
        }
    }
}

private struct OpenPill: View {
    var open: Bool
    var body: some View {
        Pill(text: open ? "Ouvert" : "Fermé", background: open ? Brand.goSoft : Brand.cloud, foreground: open ? Brand.go : Brand.slate, dot: open)
    }
}

/// Photo d'un restaurant ou d'un plat, ou un dessin en attendant.
private struct FoodPhoto: View {
    var path: String
    var width: CGFloat? = nil
    var height: CGFloat

    var body: some View {
        ServiceColor.eatSoft
            .overlay {
                AsyncImage(url: Api.photoURL(path)) { phase in
                    if let image = phase.image { image.resizable().scaledToFill() } else {
                        Image(systemName: "fork.knife").font(.system(size: height * 0.35)).foregroundStyle(ServiceColor.eat.opacity(0.55))
                    }
                }
            }
            .frame(width: width, height: height)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .accessibilityHidden(true)
    }
}

/// Carte d'un restaurant : on ajoute les plats au panier.
struct MenuView: View {
    var restaurantId: String
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var error: String?

    var body: some View {
        let basket = model.baskets[restaurantId]
        VStack(spacing: 0) {
            ScreenHeader(title: basket?.menu.restaurant.name ?? "Carte", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    if let error { Banner(text: error) { self.error = nil } }
                    if let basket { content(basket) } else if error == nil { Loading() }
                }
                .padding(16)
            }
            if let basket, basket.count > 0, canOrder(basket) {
                BottomBar {
                    BigButton(title: "Panier (\(basket.count)) · \(fcfa(basket.mealsXaf))") {
                        model.openSigned(.basket(restaurantId), reason: "Pour commander, connectez-vous une seule fois.")
                    }
                }
            }
        }
        .background(Brand.cloud)
        .task {
            // Carte relue à chaque passage : prix, plats épuisés et livraison à jour, panier gardé.
            do { try await model.loadMenu(restaurantId) } catch let e as ApiError { error = e.message } catch {}
        }
    }

    private func canOrder(_ b: Basket) -> Bool { b.menu.restaurant.open && b.menu.restaurant.deliveryFeeXaf != nil }

    @ViewBuilder private func content(_ basket: Basket) -> some View {
        let r = basket.menu.restaurant
        Card {
            if let photo = r.photo { FoodPhoto(path: photo, height: 150) }
            HStack(spacing: 10) {
                Text(r.about.isEmpty ? r.address : r.about).font(Typo.titleSmall).foregroundStyle(Brand.navy)
                Spacer(minLength: 0)
                OpenPill(open: r.open)
            }
            if let d = r.description { Text(d).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
            Text(r.delivery).font(Typo.bodySmall).foregroundStyle(Brand.ink)
        }
        if !r.open {
            Banner(text: "Ce restaurant est fermé pour l'instant. Vous pouvez regarder sa carte.")
        } else if r.deliveryFeeXaf == nil {
            Banner(text: "Ce restaurant est trop loin de votre adresse.")
        }
        ForEach(basket.menu.sections, id: \.self) { section in
            Card(spacing: 16) {
                SectionTitle(section)
                ForEach(basket.menu.dishes.filter { $0.section == section }) { d in dish(d, basket) }
            }
        }
    }

    private func dish(_ d: Dish, _ basket: Basket) -> some View {
        HStack(spacing: 12) {
            if let photo = d.photo { FoodPhoto(path: photo, width: 72, height: 72) }
            VStack(alignment: .leading, spacing: 2) {
                Text(d.name).font(Typo.titleSmall).foregroundStyle(d.available ? Brand.ink : Brand.slate)
                if let text = d.description { Text(text).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                Text(d.available ? fcfa(d.priceXaf) : "Épuisé").font(Typo.titleTiny).foregroundStyle(d.available ? Brand.navy : Brand.slate)
            }
            Spacer(minLength: 0)
            if d.available && canOrder(basket) {
                QuantityStepper(name: d.name, quantity: basket.quantities[d.id] ?? 0) { model.baskets[restaurantId]?.set(d.id, $0) }
            }
        }
    }
}

/// Moins, quantité, plus. À zéro, seul le plus est montré.
private struct QuantityStepper: View {
    var name: String
    var quantity: Int
    var onChange: (Int) -> Void

    var body: some View {
        HStack(spacing: 4) {
            if quantity > 0 {
                button("minus", "Retirer un \(name)", ServiceColor.eatSoft, ServiceColor.eat) { onChange(quantity - 1) }
                Text("\(quantity)").font(Typo.titleSmall).foregroundStyle(Brand.navy).frame(minWidth: 28).accessibilityLabel("\(quantity) \(name) dans le panier")
            }
            button("plus", "Ajouter un \(name)", ServiceColor.eat, .white) { onChange(quantity + 1) }.disabled(quantity >= 20)
        }
    }

    private func button(_ icon: String, _ label: String, _ background: Color, _ tint: Color, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: 18, weight: .bold)).foregroundStyle(tint).frame(width: 46, height: 46).background(background, in: Circle())
        }
        .accessibilityLabel(label)
    }
}

/// Panier : quantités, précisions, adresse, total, et commande.
struct BasketView: View {
    var restaurantId: String
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth
    @Environment(\.dismiss) private var dismiss
    @State private var note = ""
    @State private var landmark = ""
    @State private var phone = ""
    @State private var error: String?
    @State private var busy = false

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Votre panier", onBack: { dismiss() })
            if let basket = model.baskets[restaurantId], let place = model.mealPlace {
                ScrollView {
                    VStack(spacing: 14) {
                        meals(basket)
                        Card {
                            SectionTitle("Livrer à", icon: "mappin.and.ellipse", tint: ServiceColor.eat)
                            Text(place.label).font(Typo.titleSmall).foregroundStyle(Brand.ink)
                            Field(label: "Repère (facultatif)", text: $landmark, placeholder: "Portail bleu, 2e étage…")
                            if auth.session?.phone == nil {
                                Field(label: "Votre téléphone", text: $phone, placeholder: "6 99 12 34 56", keyboard: .phonePad,
                                      hint: "Le livreur vous appelle s'il ne vous trouve pas.")
                            }
                        }
                        Card {
                            PriceLine(label: "Repas", value: fcfa(basket.mealsXaf))
                            if let fee = basket.menu.restaurant.deliveryFeeXaf { PriceLine(label: "Livraison", value: fcfa(fee)) }
                            if let total = basket.totalXaf { PriceLine(label: "Total", value: fcfa(total), strong: true) }
                            Text("Vous payez en espèces au livreur, à la réception.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                        }
                        if let error { Banner(text: error) { self.error = nil } }
                    }
                    .padding(16)
                }
                .scrollDismissesKeyboard(.interactively)
                BottomBar {
                    BigButton(title: basket.count > 0 ? basket.totalXaf.map { "Commander · \(fcfa($0))" } ?? "Commander" : "Commander", loading: busy,
                              enabled: basket.count > 0 && basket.totalXaf != nil) { Task { await order(basket, place) } }
                }
            } else {
                Spacer()
            }
        }
        .background(Brand.cloud)
        .onAppear { if phone.isEmpty { phone = formatPhone(auth.session?.phone) } }
    }

    private func meals(_ basket: Basket) -> some View {
        Card(spacing: 14) {
            SectionTitle(basket.menu.restaurant.name, icon: "fork.knife", tint: ServiceColor.eat)
            ForEach(basket.lines) { line in
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(line.dish.name).font(Typo.titleSmall).foregroundStyle(Brand.ink)
                        Text(fcfa(line.dish.priceXaf * Int64(line.quantity))).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                    }
                    Spacer(minLength: 0)
                    QuantityStepper(name: line.dish.name, quantity: line.quantity) { model.baskets[restaurantId]?.set(line.dish.id, $0) }
                }
            }
            if basket.count == 0 { Text("Votre panier est vide.").font(Typo.bodySmall).foregroundStyle(Brand.slate) }
            Field(label: "Message au restaurant (facultatif)", text: $note, placeholder: "Sans piment, couverts…")
        }
    }

    private func order(_ basket: Basket, _ place: Picked) async {
        guard isCameroonPhone(phone) else { error = "Indiquez un numéro camerounais à 9 chiffres."; return }
        guard let total = basket.totalXaf else { return }
        busy = true; error = nil
        defer { busy = false }
        do {
            let order = try await model.service.createOrder(
                NewFoodOrder(restaurantId: restaurantId, items: basket.lines.map { OrderItem(dishId: $0.dish.id, quantity: $0.quantity) },
                             dropoff: place.at, dropoffAddress: place.label, dropoffLandmark: text(landmark), note: text(note),
                             name: auth.session?.name, phone: phone, expectedTotalXaf: total),
                idempotencyKey: basket.key)
            model.ordered(order, from: restaurantId)
        } catch let e as ApiError {
            error = e.message
            // Prix, plat ou ouverture changés : on relit la carte, le client revoit le vrai total.
            if e.status == 409 { try? await model.loadMenu(restaurantId) }
        } catch {
            self.error = "Commande impossible. Réessayez."
        }
    }

    private func text(_ raw: String) -> String? {
        let t = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        return t.isEmpty ? nil : String(t.prefix(300))
    }
}

/// Suivi d'une commande en direct : l'écran change dès que le restaurant ou le livreur avance.
struct MealView: View {
    var id: String
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var order: FoodOrder?
    @State private var rider: LivePosition?
    @State private var error: String?
    @State private var confirmCancel = false
    @State private var busy = false

    private var moving: Bool { order?.status == "ON_THE_WAY" }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: order?.reference ?? "Commande", onBack: { dismiss() })
            if let o = order {
                ScrollView {
                    if moving { TrackingMap(pins: pins(o)).frame(height: 230) }
                    VStack(spacing: 14) {
                        if let error { Banner(text: error) { self.error = nil } }
                        status(o)
                        if let code = o.handoverCode, !code.isEmpty, o.active {
                            CodeCard(title: "Code de remise", code: code, text: "Donnez-le au livreur quand vous avez votre repas en main.")
                        }
                        if let c = o.courier, !o.failed { courier(c) }
                        if o.status == "DELIVERED" { rating(o) }
                        detail(o)
                        if o.canCancel { cancelButtons(o) }
                    }
                    .padding(16)
                }
            } else {
                VStack {
                    if let error { Banner(text: error) } else { Loading() }
                    Spacer()
                }
                .padding(16)
            }
        }
        .background(Brand.cloud)
        .task(id: id) { await follow() }
        .task(id: moving) {
            while moving && !Task.isCancelled {
                rider = (try? await model.service.mealPosition(id)) ?? nil
                try? await Task.sleep(nanoseconds: 5_000_000_000)
            }
        }
    }

    /// Le serveur répond dès que la commande avance : pas d'attente entre deux demandes.
    private func follow() async {
        while !Task.isCancelled && order?.active != false {
            do {
                let fresh = try await model.service.foodOrder(id, known: order?.version)
                // Une réponse partie avant une annulation ne doit pas revenir en arrière.
                if fresh.version >= order?.version ?? 0 { order = fresh }
                error = nil
                if model.demo { return }
            } catch {
                if Task.isCancelled { return }
                if order == nil { self.error = (error as? ApiError)?.message }
                try? await Task.sleep(nanoseconds: 3_000_000_000)
            }
        }
    }

    private func act(_ action: @escaping () async throws -> FoodOrder) {
        Task {
            busy = true; error = nil
            do { order = try await action() } catch let e as ApiError { error = e.message } catch {}
            busy = false
        }
    }

    private func pins(_ o: FoodOrder) -> [MapPin] {
        var pins = [MapPin(id: "p", at: LatLng(lat: o.restaurant.lat, lng: o.restaurant.lng), color: ServiceColor.eat, label: o.restaurant.name),
                    MapPin(id: "d", at: LatLng(lat: o.dropoff.lat, lng: o.dropoff.lng), color: Brand.navy, label: "Chez vous")]
        if let r = rider { pins.append(MapPin(id: "c", at: LatLng(lat: r.lat, lng: r.lng), color: Brand.go, label: "Livreur")) }
        return pins
    }

    private func status(_ o: FoodOrder) -> some View {
        Card {
            HStack {
                Text(o.label).font(Typo.title).foregroundStyle(Brand.navy)
                Spacer()
                if o.active { Pill(text: "En direct", background: Brand.goSoft, foreground: Brand.go, dot: true) }
            }
            if !o.failed { OrderProgress(status: o.status) }
            if let text = o.explanation { Text(text).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
            if o.failed && o.endedBy != "CLIENT" { BigButton(title: "Choisir un autre restaurant") { model.homePath = [.food] } }
        }
    }

    private func courier(_ c: OrderCourier) -> some View {
        Card {
            HStack(spacing: 14) {
                Avatar(name: c.name)
                VStack(alignment: .leading, spacing: 2) {
                    Text(c.name ?? "Votre livreur").font(Typo.title).foregroundStyle(Brand.navy)
                    Text("Il apporte votre repas").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                }
                Spacer(minLength: 0)
                if let phone = c.phone { CallButton(phone: phone, color: ServiceColor.eat) }
            }
        }
    }

    private func rating(_ o: FoodOrder) -> some View {
        Card {
            SectionTitle(o.stars == nil ? "Comment était votre repas ?" : "Merci pour votre note")
            StarRow(stars: o.stars, enabled: !busy) { n in act { try await model.service.rateOrder(o.id, RatingBody(stars: n)) } }
        }
    }

    private func detail(_ o: FoodOrder) -> some View {
        Card {
            SectionTitle(o.restaurant.name, icon: "fork.knife", tint: ServiceColor.eat)
            ForEach(Array(o.lines.enumerated()), id: \.offset) { _, l in
                PriceLine(label: "\(l.quantity) × \(l.name)", value: fcfa(l.priceXaf * Int64(l.quantity)))
            }
            PriceLine(label: "Livraison", value: fcfa(o.deliveryFeeXaf))
            Separator()
            PriceLine(label: "Total", value: fcfa(o.totalXaf), strong: true)
            Group {
                if o.active { Text("En espèces au livreur, à la réception.") }
                if let note = o.note { Text("Message : \(note)") }
                Text("Livrer à : " + [o.dropoff.address, o.dropoff.landmark].compactMap { $0 }.joined(separator: ", "))
            }
            .font(Typo.bodySmall).foregroundStyle(Brand.slate)
            if o.active, let phone = o.restaurant.phone {
                SecondaryButton(title: "Appeler le restaurant", icon: "phone.fill") { if let url = phoneURL(phone) { openURL(url) } }
            }
        }
    }

    @ViewBuilder private func cancelButtons(_ o: FoodOrder) -> some View {
        if confirmCancel {
            Card(color: Brand.stopSoft) {
                Text("Annuler cette commande ?").font(Typo.body).foregroundStyle(Brand.stop)
                HStack(spacing: 12) {
                    SecondaryButton(title: "Garder") { confirmCancel = false }
                    BigButton(title: "Annuler", color: Brand.stop, loading: busy) { act { try await model.service.cancelOrder(o.id) } }
                }
            }
        } else {
            SecondaryButton(title: "Annuler la commande", color: Brand.stop) { confirmCancel = true }
        }
    }
}

/// Quatre étapes, remplies au fur et à mesure.
private struct OrderProgress: View {
    var status: String
    private static let steps = [("SENT", "Envoyée"), ("ACCEPTED", "Préparée"), ("ON_THE_WAY", "En route"), ("DELIVERED", "Livrée")]

    var body: some View {
        let at = Self.steps.firstIndex { $0.0 == (status == "READY" ? "ACCEPTED" : status) } ?? 0
        HStack(spacing: 6) {
            ForEach(Self.steps.indices, id: \.self) { i in
                VStack(spacing: 4) {
                    Capsule().fill(i <= at ? ServiceColor.eat : Brand.line).frame(height: 6)
                    Text(Self.steps[i].1).font(Typo.note).foregroundStyle(i <= at ? Brand.navy : Brand.slate).lineLimit(1).minimumScaleFactor(0.7)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Étape \(at + 1) sur \(Self.steps.count) : \(Self.steps[at].1)")
    }
}
