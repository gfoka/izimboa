import SwiftUI

/// Dossier du livreur : identité, puis chaque document page par page, puis envoi. Un écran à la fois.
/// `onClose` : retour à l'accueil (livreur déjà actif), sinon nil.
struct CourierFileView: View {
    private enum Step: Equatable { case hub, documents, profile, document(String) }

    @ObservedObject var model: AppModel
    @ObservedObject var state: CourierFile
    var file: MyFile
    var onClose: (() -> Void)?
    @State private var step: Step?

    var body: some View {
        let current = step ?? (file.hasName ? .hub : .profile)
        if file.status == "SUSPENDED" {
            status("Compte suspendu", (file.reason.map { "Motif : \($0)\n\n" } ?? "") + "Contactez Izimboa pour en savoir plus.", edit: false)
        } else if file.status == "PENDING", current == .hub {
            status("Dossier envoyé ✓", "Izimboa vérifie vos documents. Dès que votre compte est validé, vous pourrez passer en ligne et recevoir des courses.", edit: true)
        } else if current == .profile {
            ProfileStep(file: file, state: state, onBack: file.hasName || onClose != nil ? { step = .hub } : nil) { step = .hub }
        } else if case let .document(code) = current, let doc = file.documents.first(where: { $0.type.code == code }) {
            DocumentStep(doc: doc, demo: model.demo, busy: state.busy, message: $state.message, onBack: { step = .hub }) { upload in
                if await state.upload(upload) { step = .hub }
            }
        } else {
            hub
        }
    }

    private func status(_ title: String, _ text: String, edit: Bool) -> some View {
        Page(title: title, onBack: nil) {
            Text(text).font(Typo.body).foregroundStyle(Brand.ink).padding(.top, 12)
            if let m = state.message { Banner(text: m, onClose: { state.message = nil }) }
        } bottom: {
            BigButton(title: "ACTUALISER", loading: state.busy) { Task { await state.refresh(silent: false) } }
            if edit { SecondaryButton(title: "Voir ou corriger mes documents") { step = .documents } }
            SecondaryButton(title: "Se déconnecter", color: Brand.slate) { Task { await model.signOut() } }
        }
    }

    private var hubBack: (() -> Void)? {
        if let onClose { return onClose }
        return file.status == "PENDING" ? { step = .hub } : nil
    }

    private var hub: some View {
        Page(title: "Votre dossier livreur", onBack: hubBack) {
            Text("Pour recevoir des courses, Izimboa vérifie votre identité. Touchez chaque ligne pour la compléter.").font(Typo.body).foregroundStyle(Brand.slate)
            if file.status == "REJECTED" { Banner(text: "Dossier à corriger" + (file.reason.map { " : \($0)" } ?? ".")) }
            if let d = file.deadline { Banner(text: "À compléter avant le \(frenchDay(d)) pour continuer à recevoir des courses.") }
            if let m = state.message { Banner(text: m, onClose: { state.message = nil }) }
            FileRow(title: "Votre identité", detail: file.hasName ? "\(file.firstName ?? "") \(file.lastName ?? "")" : "Prénom et nom", done: file.hasName) { step = .profile }
            ForEach(file.documents) { doc in
                FileRow(title: doc.type.name, detail: doc.summary.text, done: doc.summary.done) { step = .document(doc.type.code) }
            }
        } bottom: {
            BigButton(title: file.status == "ACTIVE" ? "TERMINER" : "ENVOYER MON DOSSIER", enabled: file.complete, loading: state.busy) {
                Task { if await state.submit() { step = .hub; if file.status == "ACTIVE" { onClose?() } } }
            }
            if !file.complete {
                Text("Complétez les lignes marquées « À fournir » pour envoyer votre dossier.").font(Typo.bodySmall).foregroundStyle(Brand.slate)
            }
            if onClose == nil { SecondaryButton(title: "Se déconnecter", color: Brand.slate) { Task { await model.signOut() } } }
        }
    }
}

struct FileRow: View {
    var title: String
    var detail: String
    var done: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(Typo.title).foregroundStyle(Brand.navy)
                    Text(detail).font(Typo.body).foregroundStyle(done ? Brand.go : Brand.sunText)
                }
                .multilineTextAlignment(.leading)
                Spacer()
                Image(systemName: done ? "checkmark.circle.fill" : "camera.fill").font(.system(size: 28)).foregroundStyle(done ? Brand.go : Brand.sun)
                    .accessibilityHidden(true)
            }
            .padding(20).background(Color.white, in: RoundedRectangle(cornerRadius: 20))
        }
        .buttonStyle(PressStyle())
    }
}

private struct ProfileStep: View {
    @ObservedObject var state: CourierFile
    var onBack: (() -> Void)?
    var onDone: () -> Void
    @State private var first: String
    @State private var last: String
    @State private var email: String

    init(file: MyFile, state: CourierFile, onBack: (() -> Void)?, onDone: @escaping () -> Void) {
        self.state = state
        self.onBack = onBack
        self.onDone = onDone
        _first = State(initialValue: file.firstName ?? "")
        _last = State(initialValue: file.lastName ?? "")
        _email = State(initialValue: file.email ?? "")
    }

    var body: some View {
        Page(title: "Votre identité", onBack: onBack) {
            Text("Comme sur votre carte d'identité.").font(Typo.body).foregroundStyle(Brand.slate)
            Field(label: "Prénom", text: $first)
            Field(label: "Nom", text: $last)
            Field(label: "E-mail (facultatif)", text: $email, keyboard: .emailAddress, caps: .never)
            if let m = state.message { Banner(text: m, onClose: { state.message = nil }) }
        } bottom: {
            BigButton(title: "CONTINUER", enabled: !first.isBlank && !last.isBlank, loading: state.busy) {
                Task { if await state.saveProfile(first, last, email) { onDone() } }
            }
        }
    }
}

/// Un document : une photo par page, son numéro et sa date d'expiration si l'équipe les demande.
struct DocumentStep: View {
    var doc: DocRequirement
    var demo: Bool
    var busy: Bool
    @Binding var message: String?
    var onBack: () -> Void
    var onSend: (DocUpload) async -> Void
    @State private var number = ""
    @State private var expires: Date?
    @State private var picking = false
    @State private var photos: [Int: Data] = [:]
    @State private var shooting: DocPage?
    @State private var photoError: String?

    private var type: DocType { doc.type }

    var body: some View {
        Page(title: type.name, onBack: onBack) {
            Text(type.help ?? "Photographiez le document en entier, bien lisible, sans reflet.").font(Typo.body).foregroundStyle(Brand.slate)
            if doc.submitted != nil { Text("Déjà envoyé. Reprenez les photos pour le remplacer.").font(Typo.bodySmall).foregroundStyle(Brand.go) }
            ForEach(type.pages) { page in pageButton(page) }
            if type.numberRequirement != "NONE" {
                Field(label: type.numberRequirement == "REQUIRED" ? "Numéro du document" : "Numéro (facultatif)", text: $number, keyboard: .asciiCapable, caps: .characters)
            }
            if type.expiryRequired {
                SecondaryButton(title: expires.map { "Expire le \(frenchDay(isoDay($0)))" } ?? "Date d'expiration : choisir") { picking = true }
            }
            if let e = photoError { Banner(text: e, onClose: { photoError = nil }) }
            if let m = message { Banner(text: m, onClose: { message = nil }) }
        } bottom: {
            BigButton(title: "ENVOYER CE DOCUMENT", enabled: ready, loading: busy) {
                let upload = DocUpload(code: type.code, number: number.isBlank ? nil : number.trimmed, expiresOn: expires.map(isoDay), pages: photos)
                Task { await onSend(upload) }
            }
        }
        .onAppear {
            number = doc.submitted?.number ?? ""
            expires = parseDay(doc.submitted?.expiresOn)
        }
        .fullScreenCover(item: $shooting) { page in
            CameraView(front: page.camera == "FRONT") { image in
                if let jpeg = image.flatMap(smallJpeg) { photos[page.id] = jpeg } else { photoError = "Photo illisible : reprenez-la." }
            }
            .ignoresSafeArea()
        }
        .sheet(isPresented: $picking) { ExpirySheet(date: $expires) }
    }

    private var ready: Bool {
        type.pages.allSatisfy { photos[$0.id] != nil } && (type.numberRequirement != "REQUIRED" || !number.isBlank) && (!type.expiryRequired || expires != nil)
    }

    private func pageButton(_ page: DocPage) -> some View {
        let shot = photos[page.id]
        return Button { shoot(page) } label: {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 12) {
                    Image(systemName: shot != nil ? "checkmark.circle.fill" : "camera.fill").font(.system(size: 28)).foregroundStyle(shot != nil ? Brand.go : Brand.sun)
                    Text(shot != nil ? "\(page.name) : reprendre" : "Photographier : \(page.name)").font(Typo.title).foregroundStyle(Brand.navy).multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                }
                if let shot, let image = UIImage(data: shot) {
                    Image(uiImage: image).resizable().scaledToFit().frame(maxWidth: .infinity).frame(height: 180).accessibilityHidden(true)
                }
            }
            .padding(16).background(Color.white, in: RoundedRectangle(cornerRadius: 20))
            .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(shot != nil ? Brand.go : Brand.line, lineWidth: 2))
        }
        .buttonStyle(PressStyle())
    }

    private func shoot(_ page: DocPage) {
        if demo {
            // Démonstration : le simulateur n'a pas d'appareil photo.
            photos[page.id] = UIGraphicsImageRenderer(size: CGSize(width: 320, height: 200)).jpegData(withCompressionQuality: 0.8) { c in
                UIColor(Brand.line).setFill()
                c.fill(CGRect(x: 0, y: 0, width: 320, height: 200))
            }
        } else if CameraView.available { shooting = page } else {
            photoError = "Impossible d'ouvrir l'appareil photo."
        }
    }
}

private struct ExpirySheet: View {
    @Binding var date: Date?
    @Environment(\.dismiss) private var dismiss
    @State private var chosen = Date()

    var body: some View {
        VStack(spacing: 12) {
            Text("Date d'expiration").font(Typo.headline2).foregroundStyle(Brand.navy)
            DatePicker("Date d'expiration", selection: $chosen, displayedComponents: .date).datePickerStyle(.wheel).labelsHidden()
                .environment(\.locale, Locale(identifier: "fr_FR"))
                .environment(\.timeZone, TimeZone(identifier: "Africa/Douala") ?? .current)
            BigButton(title: "VALIDER LA DATE") { date = chosen; dismiss() }
        }
        .padding(24)
        .presentationDetents([.height(420)])
        .onAppear { chosen = date ?? Date() }
    }
}
