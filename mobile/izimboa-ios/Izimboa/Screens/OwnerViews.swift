import PhotosUI
import SwiftUI

private enum OwnerStep: Equatable { case list, car(String), form(String?) }

/// Mes voitures proposées à la location : la liste, la fiche, les photos et l'envoi pour vérification.
struct MyCarsView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var cars: [OwnedCar]?
    @State private var step = OwnerStep.list
    @State private var error: String?
    @State private var busy = false

    var body: some View {
        Group {
            switch step {
            case .list:
                list
            case let .car(id):
                if let car = cars?.first(where: { $0.id == id }) {
                    OwnedCarView(car: car, busy: busy, error: $error, onBack: { go(.list) }, onEdit: { go(.form(id)) },
                                 onPhoto: { kind, jpeg in run { try await model.service.uploadCarPhoto(id, kind: kind, jpeg: jpeg) } },
                                 onSubmit: { run { try await model.service.submitCar(id) } })
                }
            case let .form(id):
                CarForm(car: cars?.first { $0.id == id }, busy: busy, serverError: error, onBack: { go(id.map { .car($0) } ?? .list) }) { body in
                    run { try await model.service.saveCar(id, body) }
                }
            }
        }
        .task {
            do { cars = try await model.service.myCars() } catch let e as ApiError { error = e.message } catch {}
        }
    }

    private func go(_ next: OwnerStep) { error = nil; step = next }

    private func run(_ action: @escaping () async throws -> OwnedCar) {
        Task {
            busy = true; error = nil
            do {
                let car = try await action()
                cars = [car] + (cars ?? []).filter { $0.id != car.id }
                step = .car(car.id)
            } catch let e as ApiError { error = e.message } catch {}
            busy = false
        }
    }

    private var list: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Proposer ma voiture", onBack: { dismiss() })
            ScrollView {
                VStack(spacing: 14) {
                    Card(color: Brand.navy) {
                        Text("Votre voiture travaille pour vous").font(Typo.title).foregroundStyle(.white)
                        Text("Dites du quand au quand vous la prêtez et à quel prix. Izimboa vérifie les papiers, puis elle apparaît dans le catalogue.")
                            .font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
                    }
                    if let error { Banner(text: error) }
                    if cars == nil && error == nil { Loading() }
                    ForEach(cars ?? []) { c in
                        Button { go(.car(c.id)) } label: {
                            Card {
                                HStack(spacing: 14) {
                                    IconTile(icon: "car.fill", tint: ServiceColor.ride, background: ServiceColor.rideSoft, size: 46)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(c.name).font(Typo.titleSmall).foregroundStyle(Brand.navy)
                                        Text([c.plate, c.city].compactMap { $0 }.joined(separator: " · ")).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                                    }
                                    .multilineTextAlignment(.leading)
                                    Spacer(minLength: 0)
                                    OwnedPill(car: c)
                                }
                            }
                        }
                    }
                }
                .padding(16)
            }
            BottomBar { BigButton(title: "Ajouter une voiture") { go(.form(nil)) } }
        }
        .background(Brand.cloud)
    }
}

private struct OwnedPill: View {
    var car: OwnedCar
    var body: some View {
        switch car.label {
        case "En ligne": Pill(text: car.label, background: Brand.goSoft, foreground: Brand.go)
        case "À corriger": Pill(text: car.label, background: Brand.stopSoft, foreground: Brand.stop)
        default: Pill(text: car.label, background: Brand.sunSoft, foreground: Brand.sunText)
        }
    }
}

/// Une voiture proposée : son état, ses trois photos, l'envoi.
private struct OwnedCarView: View {
    var car: OwnedCar
    var busy: Bool
    @Binding var error: String?
    var onBack: () -> Void
    var onEdit: () -> Void
    var onPhoto: (String, Data) -> Void
    var onSubmit: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: car.name, onBack: onBack)
            ScrollView {
                VStack(spacing: 14) {
                    Card {
                        OwnedPill(car: car)
                        Text(explanation).font(Typo.body).foregroundStyle(Brand.slate)
                        Text("Prêtée du \(formatDay(car.availableFrom)) au \(formatDay(car.availableTo))").font(Typo.bodySmall).foregroundStyle(Brand.ink)
                        SecondaryButton(title: "Modifier la fiche", action: onEdit)
                    }
                    if let error { Banner(text: error) }
                    photo("VEHICLE", "Photo de la voiture", "De l'extérieur, en entier. C'est celle que voient les clients.")
                    photo("REGISTRATION", "Carte grise", "Vue seulement par l'équipe Izimboa.")
                    photo("OWNER_ID", "Votre carte d'identité", "Vue seulement par l'équipe Izimboa.")
                }
                .padding(16)
            }
            if car.status == "DRAFT" || car.status == "REFUSED" {
                BottomBar { BigButton(title: "Envoyer pour vérification", loading: busy, enabled: car.missingPhotos.isEmpty, action: onSubmit) }
            }
        }
        .background(Brand.cloud)
    }

    private func photo(_ kind: String, _ title: String, _ text: String) -> some View {
        PhotoCard(title: title, text: text, done: car.photos.contains(kind), busy: busy, onBad: { error = "Photo illisible : reprenez-la." },
                  onPhoto: { onPhoto(kind, $0) })
    }

    private var explanation: String {
        switch car.label {
        case "À compléter": return "Ajoutez les trois photos, puis envoyez la voiture pour vérification."
        case "En vérification": return "Izimboa vérifie les papiers et la voiture avant de la mettre dans le catalogue."
        case "À corriger": return car.reason ?? "Corrigez la fiche ou les photos, puis renvoyez."
        case "En pause": return "Elle n'apparaît plus dans le catalogue. Modifiez la fiche pour la remettre."
        default: return "Elle est visible dans le catalogue. Izimboa vous contacte dès qu'un client la demande."
        }
    }
}

private struct PhotoCard: View {
    var title: String
    var text: String
    var done: Bool
    var busy: Bool
    var onBad: () -> Void
    var onPhoto: (Data) -> Void
    @State private var item: PhotosPickerItem?
    @State private var camera = false

    var body: some View {
        Card {
            HStack(spacing: 14) {
                IconTile(icon: done ? "checkmark.circle.fill" : "camera.fill", tint: done ? Brand.go : Brand.sunText, background: done ? Brand.goSoft : Brand.sunSoft, size: 46)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(Typo.titleSmall).foregroundStyle(Brand.navy)
                    Text(text).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                }
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .combine).accessibilityValue(done ? "Fournie" : "À fournir")
            HStack(spacing: 10) {
                if UIImagePickerController.isSourceTypeAvailable(.camera) {
                    SecondaryButton(title: done ? "Reprendre" : "Photo") { camera = true }
                }
                PhotosPicker(selection: $item, matching: .images) {
                    SecondaryLabel(title: "Galerie")
                }
            }
            .disabled(busy)
        }
        .onChange(of: item) { picked in
            guard let picked else { return }
            Task {
                let data = try? await picked.loadTransferable(type: Data.self)
                item = nil
                deliver(data.flatMap { UIImage(data: $0) })
            }
        }
        .fullScreenCover(isPresented: $camera) { CameraView { deliver($0) }.ignoresSafeArea() }
    }

    private func deliver(_ image: UIImage?) {
        if let jpeg = image.flatMap(smallJpeg) { onPhoto(jpeg) } else { onBad() }
    }
}

/// Photo réduite (1600 points au plus, JPEG) et remise droite, pour un réseau mobile lent.
func smallJpeg(_ image: UIImage) -> Data? {
    let side = max(image.size.width, image.size.height)
    guard side > 0 else { return nil }
    let scale = min(1, 1600 / side)
    let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
    let format = UIGraphicsImageRendererFormat()
    format.scale = 1
    return UIGraphicsImageRenderer(size: size, format: format).jpegData(withCompressionQuality: 0.82) { _ in
        image.draw(in: CGRect(origin: .zero, size: size))
    }
}

/// Appareil photo du téléphone.
private struct CameraView: UIViewControllerRepresentable {
    var onImage: (UIImage?) -> Void
    @Environment(\.dismiss) private var dismiss

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let c = UIImagePickerController()
        c.sourceType = .camera
        c.delegate = context.coordinator
        return c
    }
    func updateUIViewController(_ controller: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(self) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        private let parent: CameraView
        init(_ parent: CameraView) { self.parent = parent }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            parent.onImage(info[.originalImage] as? UIImage)
            parent.dismiss()
        }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { parent.dismiss() }
    }
}

/// Fiche de la voiture : ce qu'elle est, qui conduit, la période, les prix.
private struct CarForm: View {
    var car: OwnedCar?
    var busy: Bool
    var serverError: String?
    var onBack: () -> Void
    var onSave: (CarBody) -> Void
    @EnvironmentObject var auth: Auth

    @State private var name: String
    @State private var city: String?
    @State private var plate: String
    @State private var category: String?
    @State private var transmission: String?
    @State private var seats: String
    @State private var year: String
    @State private var air: Bool
    @State private var description: String
    @State private var driver: String?
    /// Prix de la voiture puis du chauffeur, par unité.
    @State private var prices: [RentalUnit: String]
    @State private var driverPrices: [RentalUnit: String]
    @State private var from: Date
    @State private var to: Date
    @State private var active: Bool
    @State private var owner: String
    @State private var phone: String
    @State private var error: String?

    init(car: OwnedCar?, busy: Bool, serverError: String?, onBack: @escaping () -> Void, onSave: @escaping (CarBody) -> Void) {
        self.car = car; self.busy = busy; self.serverError = serverError; self.onBack = onBack; self.onSave = onSave
        func text(_ n: Int64?) -> String { n.map { String($0) } ?? "" }
        _name = State(initialValue: car?.name ?? "")
        _city = State(initialValue: car?.city ?? "Douala")
        _plate = State(initialValue: car?.plate ?? "")
        _category = State(initialValue: car?.category)
        _transmission = State(initialValue: car?.transmission)
        _seats = State(initialValue: car?.seats.map { String($0) } ?? "")
        _year = State(initialValue: car?.year.map { String($0) } ?? "")
        _air = State(initialValue: car?.airConditioning ?? false)
        _description = State(initialValue: car?.description ?? "")
        _driver = State(initialValue: car?.driverOption ?? "OPTIONAL")
        _prices = State(initialValue: [.hour: text(car?.hourPriceXaf), .day: text(car?.dayPriceXaf), .month: text(car?.monthPriceXaf)])
        _driverPrices = State(initialValue: [.hour: text(car?.driverHourXaf), .day: text(car?.driverDayXaf), .month: text(car?.driverMonthXaf)])
        _from = State(initialValue: parseDay(car?.availableFrom) ?? Date())
        _to = State(initialValue: parseDay(car?.availableTo) ?? Date().addingTimeInterval(30 * 86_400))
        _active = State(initialValue: car?.active ?? true)
        _owner = State(initialValue: car?.ownerName ?? "")
        _phone = State(initialValue: formatPhone(car?.ownerPhone))
    }

    private func clean(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }
    private func amount(_ s: String?) -> Int64? { Int64((s ?? "").filter(\.isNumber).prefix(9)) }
    private func price(_ u: RentalUnit) -> Int64? { amount(prices[u]) }
    private func driverPrice(_ u: RentalUnit) -> Int64? { driver == "NEVER" || price(u) == nil ? nil : amount(driverPrices[u]) }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: car == nil ? "Ajouter une voiture" : "Modifier la fiche", onBack: onBack)
            ScrollView {
                VStack(spacing: 14) {
                    vehicle
                    period
                    pricing
                    driving
                    Card {
                        SectionTitle("Vous", icon: "person.crop.circle.fill")
                        Field(label: "Votre nom", text: $owner)
                        if auth.session?.phone == nil { Field(label: "Votre téléphone", text: $phone, keyboard: .phonePad) }
                    }
                    if let e = error ?? serverError { Banner(text: e) }
                }
                .padding(16)
            }
            .scrollDismissesKeyboard(.interactively)
            BottomBar { BigButton(title: car == nil ? "Continuer" : "Enregistrer", loading: busy, action: save) }
        }
        .background(Brand.cloud)
        .onAppear {
            if owner.isEmpty { owner = auth.session?.name ?? "" }
            if phone.isEmpty { phone = formatPhone(auth.session?.phone) }
        }
    }

    private var vehicle: some View {
        Card {
            SectionTitle("La voiture", icon: "car.fill")
            Field(label: "Marque et modèle", text: $name, placeholder: "Toyota Corolla")
            Field(label: "Plaque d'immatriculation", text: $plate, hint: "Vue seulement par l'équipe Izimboa.")
            Chips(options: CarTypes.cities, selected: $city)
            Chips(options: CarTypes.categories, selected: $category)
            Chips(options: CarTypes.transmissions, selected: $transmission)
            HStack(spacing: 10) {
                Field(label: "Places", text: $seats, keyboard: .numberPad)
                Field(label: "Année", text: $year, keyboard: .numberPad)
            }
            ToggleRow(title: "Climatisation", sub: air ? "Oui" : "Non", isOn: $air, color: ServiceColor.ride)
            Field(label: "Description (facultatif)", text: $description)
        }
    }

    private var period: some View {
        Card {
            SectionTitle("Quand la prêtez-vous ?", icon: "calendar")
            DatePicker("Du", selection: $from, displayedComponents: .date)
            DatePicker("Au", selection: $to, in: from..., displayedComponents: .date)
            if car != nil {
                ToggleRow(title: "Visible dans le catalogue", sub: active ? "Les clients peuvent la demander" : "En pause", isOn: $active, color: ServiceColor.ride)
            }
        }
        .font(Typo.body)
        .environment(\.timeZone, doualaZone)
        .environment(\.locale, Locale(identifier: "fr_FR"))
    }

    private var pricing: some View {
        Card {
            SectionTitle("Vos prix (FCFA)", icon: "banknote.fill")
            Text("Remplissez ceux qui vous conviennent, un seul suffit.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
            ForEach(RentalUnit.allCases, id: \.self) { u in Field(label: u.title, text: binding($prices, u), keyboard: .numberPad) }
        }
    }

    private var driving: some View {
        Card {
            SectionTitle("Qui conduit ?", icon: "person.fill")
            Chips(options: CarTypes.driverOptions, selected: $driver)
            if driver != "NEVER" {
                Text("Prix du chauffeur, en plus de la voiture. 0 s'il est compris.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                ForEach(RentalUnit.allCases.filter { price($0) != nil }, id: \.self) { u in
                    Field(label: "Chauffeur, par \(u.one)", text: binding($driverPrices, u), keyboard: .numberPad)
                }
            }
        }
    }

    private func binding(_ source: Binding<[RentalUnit: String]>, _ u: RentalUnit) -> Binding<String> {
        Binding(get: { source.wrappedValue[u] ?? "" }, set: { source.wrappedValue[u] = $0 })
    }

    private var problem: String? {
        if clean(name).isEmpty { return "Indiquez la marque et le modèle." }
        if clean(plate).isEmpty { return "Indiquez la plaque d'immatriculation." }
        if isoDay(to) < isoDay(from) { return "La fin de la période est avant le début." }
        if RentalUnit.allCases.allSatisfy({ (price($0) ?? 0) <= 0 }) { return "Indiquez au moins un prix : à l'heure, au jour ou au mois." }
        if clean(owner).isEmpty { return "Indiquez votre nom." }
        if !isCameroonPhone(phone) { return "Indiquez un numéro camerounais à 9 chiffres." }
        return nil
    }

    private func save() {
        error = problem
        if error != nil { return }
        let text = String(clean(description).prefix(500))
        onSave(CarBody(
            name: String(clean(name).prefix(80)), description: text.isEmpty ? nil : text, city: city ?? "Douala", seats: Int(seats), category: category,
            year: Int(year), transmission: transmission, airConditioning: air, plate: String(clean(plate).prefix(20)), driverOption: driver ?? "OPTIONAL",
            hourPriceXaf: price(.hour), dayPriceXaf: price(.day), monthPriceXaf: price(.month),
            driverHourXaf: driverPrice(.hour), driverDayXaf: driverPrice(.day), driverMonthXaf: driverPrice(.month),
            availableFrom: isoDay(from), availableTo: isoDay(to), active: active, ownerName: clean(owner), ownerPhone: phone))
    }
}
