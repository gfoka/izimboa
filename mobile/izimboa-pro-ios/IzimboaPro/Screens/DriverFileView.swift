import SwiftUI

/// Devenir chauffeur (décision 83), au même format que le dossier de livreur : le véhicule, chaque document, l'envoi.
struct DriverFileView: View {
    private enum Step: Equatable { case hub, vehicle, document(String) }

    @ObservedObject var model: AppModel
    @ObservedObject var state: DriverFile
    var profile: DriverProfile
    /// L'identité et la CNI du livreur sont déjà fournies.
    var fileComplete: Bool
    @State private var step = Step.hub
    // Le véhicule reste sur le téléphone jusqu'à l'envoi : le serveur ne reçoit qu'une demande complète.
    @State private var category: String?
    @State private var vehicle: String
    @State private var color: String
    @State private var plate: String

    init(model: AppModel, state: DriverFile, profile: DriverProfile, fileComplete: Bool) {
        self.model = model
        self.state = state
        self.profile = profile
        self.fileComplete = fileComplete
        _category = State(initialValue: profile.category)
        _vehicle = State(initialValue: profile.vehicle ?? "")
        _color = State(initialValue: profile.color ?? "")
        _plate = State(initialValue: profile.plate ?? "")
    }

    private var vehicleDone: Bool { category != nil && !vehicle.isBlank && !color.isBlank && !plate.isBlank }
    private var vehicleChanged: Bool {
        category != profile.category || vehicle.trimmed != (profile.vehicle ?? "") || color.trimmed != (profile.color ?? "")
            || plate.trimmed != (profile.plate ?? "")
    }

    var body: some View {
        if step == .vehicle { vehiclePage }
        else if case let .document(code) = step, let doc = state.documents.first(where: { $0.type.code == code }) {
            DocumentStep(doc: doc, demo: model.demo, busy: state.busy, message: $state.message, onBack: { step = .hub }) { upload in
                if await state.upload(upload) { step = .hub }
            }
        } else { hub }
    }

    private var vehiclePage: some View {
        Page(title: "Votre véhicule", onBack: { step = .hub }) {
            HStack(spacing: 12) { choice("MOTO", "Moto", Icon.moto); choice("CAR", "Voiture", "car.fill") }
            Field(label: "Marque et modèle", text: $vehicle, limit: 80)
            Field(label: "Couleur", text: $color, caps: .sentences, limit: 30)
            Field(label: "Plaque", text: $plate, keyboard: .asciiCapable, caps: .characters, limit: 20)
            Text("Le client voit ces informations pour reconnaître votre véhicule.").font(Typo.bodyMedium).foregroundStyle(Brand.slate)
        } bottom: {
            BigButton(title: "Continuer", enabled: vehicleDone) { step = .hub }
        }
    }

    private func choice(_ value: String, _ label: String, _ icon: String) -> some View {
        let on = category == value
        return Button { category = value } label: {
            VStack(spacing: 8) {
                Icon(icon, 36).frame(height: 48)
                Text(label).font(Typo.title)
            }
            .foregroundStyle(Brand.navy).frame(maxWidth: .infinity).padding(20)
            .background(on ? Brand.sunSoft : Color.white, in: RoundedRectangle(cornerRadius: 24))
            .overlay(RoundedRectangle(cornerRadius: 24).strokeBorder(on ? Brand.sun : Brand.line, lineWidth: on ? 3 : 1))
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private var hub: some View {
        let sent = (profile.status == "PENDING" || profile.status == "APPROVED") && !vehicleChanged
        return Page(title: "Transporter des passagers", onBack: close) {
            statusLine
            if let m = state.message { Banner(text: m, onClose: { state.message = nil }) }
            let required = state.documents.filter { $0.type.mandatory }
            StepsDone(done: required.filter { $0.summary.done }.count + (vehicleDone ? 1 : 0) + (fileComplete ? 1 : 0), total: required.count + 2)
            TaskRow(icon: "person.fill", title: "Votre identité", detail: fileComplete ? "Fournie" : "À compléter d'abord", done: fileComplete) {
                model.showDriver = false
                model.showFile = true
            }
            TaskRow(icon: category == "CAR" ? "car.fill" : Icon.moto, title: "Votre véhicule",
                    detail: vehicleDone ? "\(vehicle) · \(plate)" : "Moto ou voiture, plaque", done: vehicleDone) { step = .vehicle }
            ForEach(state.documents) { doc in
                TaskRow(icon: documentIcon(doc.type.code), title: doc.type.name, detail: doc.summary.text, done: doc.summary.done) { step = .document(doc.type.code) }
            }
        } bottom: {
            if profile.status == "SUSPENDED" || sent { SecondaryButton(title: "Retour à l'accueil", action: close) } else {
                let ready = vehicleDone && profile.documentsReady
                BigButton(title: "Envoyer ma demande", enabled: ready, loading: state.busy) {
                    guard let category else { return }
                    let body = DriverBody(category: category, vehicle: vehicle.trimmed, color: color.trimmed, plate: plate.trimmed)
                    Task { _ = await state.submit(body) }
                }
                if !ready {
                    Text("Complétez les lignes marquées « À fournir » pour envoyer votre demande.").font(Typo.bodyMedium).foregroundStyle(Brand.slate)
                }
            }
        }
    }

    private func close() { state.message = nil; model.showDriver = false }

    @ViewBuilder private var statusLine: some View {
        let why = profile.reason.map { " : \($0)" } ?? "."
        if profile.status == "SUSPENDED" { Banner(text: "Trajets suspendus\(why) Contactez Izimboa.") }
        else if profile.status == "REFUSED" { Banner(text: "À corriger\(why)") }
        else if profile.canDrive { Banner(text: "Vous êtes autorisé : en ligne, vous recevez aussi des passagers.", error: false) }
        else if profile.status == "APPROVED", !profile.documentsReady { Banner(text: "Un document manque ou a expiré : renouvelez-le pour reprendre les trajets.") }
        else if profile.status != "NONE" { Banner(text: "Demande envoyée. Izimboa vérifie vos documents avant votre premier trajet.", error: false) }
        else {
            Text("Ajoutez votre véhicule et vos documents. Izimboa les vérifie, puis vous recevez des passagers en plus des colis.")
                .font(Typo.body).foregroundStyle(Brand.slate)
        }
    }
}
