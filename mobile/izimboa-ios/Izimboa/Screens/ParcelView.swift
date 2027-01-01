import SwiftUI

private enum Picking { case none, pickup, dropoff }

/**
 Envoyer un colis dans sa ville, comme sur l'espace vendeur web : ramassage, livraison, destinataire,
 montant éventuel à encaisser, prix affiché avant de commander.
 */
struct ParcelView: View {
    var onCreated: (Delivery) -> Void
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var auth: Auth
    @Environment(\.dismiss) private var dismiss

    @State private var picking = Picking.none
    @State private var pickup: Picked?
    @State private var dropoff: Picked?
    @State private var pickupDetails = ""
    @State private var pickupPhone = ""
    @State private var dropoffDetails = ""
    @State private var recipientName = ""
    @State private var recipientPhone = ""
    @State private var description = ""
    @State private var express = false
    @State private var collect = false
    @State private var amount = ""
    @State private var quote: Quote?
    @State private var quoteError: String?
    @State private var error: String?
    @State private var busy = false
    @State private var showErrors = false
    /// Une seule livraison même si l'on appuie deux fois ou si le réseau coupe pendant l'envoi.
    @State private var idempotencyKey = UUID().uuidString

    private var cod: Int64 { collect ? Int64(amount.filter(\.isNumber)) ?? 0 : 0 }

    private struct QuoteKey: Equatable { var pickup: Picked?; var dropoff: Picked?; var express: Bool; var cod: Int64 }

    var body: some View {
        switch picking {
        case .pickup:
            PlacePickerView(title: "Lieu de ramassage", initial: pickup, pinColor: Brand.navy,
                            onDone: { pickup = $0; picking = .none }, onBack: { picking = .none })
        case .dropoff:
            PlacePickerView(title: "Lieu de livraison", initial: dropoff ?? pickup.map { Picked(at: $0.at, label: "") }, pinColor: ServiceColor.parcel,
                            onDone: { dropoff = $0; picking = .none }, onBack: { picking = .none })
        case .none:
            form
        }
    }

    private var problems: [(String, String)] {
        var p: [(String, String)] = []
        if pickup == nil { p.append(("pickup", "Choisissez le lieu de ramassage.")) }
        if !isCameroonPhone(pickupPhone) { p.append(("pickupPhone", "Numéro camerounais à 9 chiffres (ex. 6 99 12 34 56).")) }
        if dropoff == nil { p.append(("dropoff", "Choisissez le lieu de livraison.")) }
        if recipientName.trimmingCharacters(in: .whitespaces).isEmpty { p.append(("recipientName", "Indiquez le nom du destinataire.")) }
        if !isCameroonPhone(recipientPhone) { p.append(("recipientPhone", "Numéro camerounais à 9 chiffres : le destinataire reçoit le suivi sur WhatsApp.")) }
        if collect && cod <= 0 { p.append(("amount", "Indiquez le montant à encaisser, ou désactivez l'encaissement.")) }
        return p
    }

    private func err(_ key: String) -> String? { showErrors ? problems.first { $0.0 == key }?.1 : nil }

    private var form: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Envoyer un colis", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    Card {
                        SectionTitle("Ramassage", icon: "storefront.fill")
                        PlaceButton(value: pickup, empty: "Où le livreur récupère-t-il le colis ?", color: Brand.navy, error: err("pickup")) { picking = .pickup }
                        Field(label: "Précisions (facultatif)", text: $pickupDetails, placeholder: "Immeuble, étage, repère…")
                        Field(label: "Téléphone au ramassage", text: $pickupPhone, placeholder: "6 99 12 34 56", keyboard: .phonePad,
                              error: err("pickupPhone"), hint: "Le livreur appelle ce numéro en arrivant.")
                    }
                    Card {
                        SectionTitle("Livraison", icon: "house.fill", tint: ServiceColor.parcel)
                        PlaceButton(value: dropoff, empty: "Où faut-il livrer ?", color: ServiceColor.parcel, error: err("dropoff")) { picking = .dropoff }
                        Field(label: "Repère (facultatif)", text: $dropoffDetails, placeholder: "Face à la pharmacie, portail bleu…")
                        Field(label: "Nom du destinataire", text: $recipientName, error: err("recipientName"))
                        Field(label: "Téléphone du destinataire", text: $recipientPhone, placeholder: "6 77 12 34 56", keyboard: .phonePad,
                              error: err("recipientPhone"), hint: "Il reçoit le lien de suivi et son code de remise sur WhatsApp.")
                        Field(label: "Contenu du colis (facultatif)", text: $description, placeholder: "Ex. chaussures, documents")
                    }
                    Card {
                        ToggleRow(title: "Course express", sub: "+ 500 FCFA", isOn: $express)
                        ToggleRow(title: "Encaisser à la livraison", sub: "Le livreur récupère l'argent auprès du destinataire", isOn: $collect)
                        if collect {
                            Field(label: "Montant à encaisser (FCFA)", text: $amount, keyboard: .numberPad, error: err("amount"))
                                .onChange(of: amount) { v in let d = String(v.filter(\.isNumber).prefix(9)); if d != v { amount = d } }
                        }
                    }
                    Card {
                        SectionTitle("Prix", icon: "banknote.fill")
                        priceContent
                    }
                    if let error { Banner(text: error) { self.error = nil } }
                }
                .padding(16)
            }
            .scrollDismissesKeyboard(.interactively)
            BottomBar {
                BigButton(title: orderTitle, loading: busy, enabled: quote?.onRequest != true) { Task { await order() } }
            }
        }
        .background(Brand.cloud)
        .onAppear {
            if pickupPhone.isEmpty { pickupPhone = formatPhone(auth.session?.phone) }
            if model.demo && pickup == nil { fillDemo() }
        }
        .task(id: QuoteKey(pickup: pickup, dropoff: dropoff, express: express, cod: cod)) { await refreshQuote() }
    }

    @ViewBuilder private var priceContent: some View {
        if pickup == nil || dropoff == nil {
            Text("Le prix s'affiche dès que les deux lieux sont choisis.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
        } else if let quoteError {
            Text(quoteError).font(Typo.bodySmall).foregroundStyle(Brand.stop)
        } else if let q = quote {
            if q.onRequest == true {
                Text("Trajet de \(km(q.distanceKm)) km : au-delà de notre zone de prix fixes. Écrivez-nous à \(Config.supportEmail).")
                    .font(Typo.bodySmall).foregroundStyle(Brand.stop)
            } else {
                PriceLine(label: "Course (\(km(q.distanceKm)) km)", value: fcfa(q.basePrice))
                if (q.expressSurcharge ?? 0) > 0 { PriceLine(label: "Express", value: fcfa(q.expressSurcharge)) }
                if (q.codCommission ?? 0) > 0 { PriceLine(label: "Commission sur l'encaissement (1,5 %)", value: fcfa(q.codCommission)) }
                PriceLine(label: "Total", value: fcfa(q.total), strong: true)
                Text(cod >= (q.total ?? 0) && cod > 0 ? "Rien à avancer : les frais sont retenus sur l'argent encaissé."
                     : "Frais à régler à Izimboa. Paiement Mobile Money bientôt dans l'application.")
                    .font(Typo.bodySmall).foregroundStyle(Brand.slate)
            }
        } else {
            Loading(text: "Calcul du prix…")
        }
    }

    /// Formulaire rempli pour la capture d'écran de démonstration.
    private func fillDemo() {
        pickup = Picked(at: LatLng(lat: 4.0511, lng: 9.7679), label: "Akwa, Douala")
        dropoff = Picked(at: LatLng(lat: 4.0735, lng: 9.7438), label: "Bonamoussadi, Douala")
        pickupDetails = "Immeuble Kassap, 2e étage"
        dropoffDetails = "Derrière la boulangerie"
        recipientName = "Paul Ndjock"
        recipientPhone = "6 77 12 34 56"
        description = "Paire de chaussures"
    }

    private var orderTitle: String {
        if let q = quote, q.onRequest != true { return "Commander · \(fcfa(q.total))" }
        return "Commander la livraison"
    }

    private func refreshQuote() async {
        guard let from = pickup, let to = dropoff else { quote = nil; return }
        try? await Task.sleep(nanoseconds: 300_000_000)
        if Task.isCancelled { return }
        quoteError = nil
        do { quote = try await model.service.quote(QuoteBody(pickup: from.at, dropoff: to.at, express: express, codAmount: cod)) }
        catch let e as ApiError { quote = nil; quoteError = e.message } catch {}
    }

    private func order() async {
        showErrors = true
        if let first = problems.first { error = first.1; return }
        guard let from = pickup, let to = dropoff else { return }
        func clean(_ s: String) -> String? { let t = s.trimmingCharacters(in: .whitespacesAndNewlines); return t.isEmpty ? nil : t }
        busy = true; error = nil
        defer { busy = false }
        do {
            let created = try await model.service.create(NewDelivery(
                pickup: from.at, pickupAddress: from.label, pickupLandmark: clean(pickupDetails), pickupPhone: pickupPhone.trimmingCharacters(in: .whitespaces),
                dropoff: to.at, dropoffAddress: to.label, dropoffLandmark: clean(dropoffDetails),
                recipientName: recipientName.trimmingCharacters(in: .whitespaces), recipientPhone: recipientPhone.trimmingCharacters(in: .whitespaces),
                packageDescription: clean(description), express: express, codAmount: cod), idempotencyKey: idempotencyKey)
            onCreated(created)
        } catch let e as ApiError {
            error = e.message
        } catch {
            self.error = "Commande impossible. Réessayez."
        }
    }
}

struct PlaceButton: View {
    var value: Picked?
    var empty: String
    var color: Color
    var error: String?
    var action: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Button(action: action) {
                HStack(spacing: 12) {
                    IconTile(icon: "mappin.and.ellipse", tint: color, background: color.opacity(0.12), size: 40)
                    Text(value?.label ?? empty).font(value == nil ? Typo.body : Typo.bodyStrong).foregroundStyle(value == nil ? Brand.slate : Brand.ink)
                        .multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                    Image(systemName: "chevron.right").font(.system(size: 15, weight: .semibold)).foregroundStyle(Brand.slate)
                }
                .padding(14)
                .background(value == nil ? Brand.cloud : .white, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(error != nil ? Brand.stop : Brand.line, lineWidth: error != nil ? 2 : 1))
            }
            if let error { Text(error).font(Typo.bodySmall).foregroundStyle(Brand.stop) }
        }
    }
}

struct ToggleRow: View {
    var title: String
    var sub: String
    @Binding var isOn: Bool
    var color: Color = ServiceColor.parcel
    var body: some View {
        Toggle(isOn: $isOn) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(Typo.titleSmall).foregroundStyle(Brand.ink)
                Text(sub).font(Typo.bodySmall).foregroundStyle(Brand.slate)
            }
        }
        .tint(color)
    }
}
