import SwiftUI

struct LoginView: View {
    var message: String?
    var onLogin: () async -> Void
    @State private var busy = false

    var body: some View {
        VStack(spacing: 12) {
            Spacer()
            Image("Symbol").resizable().scaledToFit().frame(width: 130, height: 130).accessibilityHidden(true)
            Text("Izimboa Pro").font(Typo.display).foregroundStyle(.white)
            Text("Recevez des courses près de vous.\nGagnez plus, chaque jour.").font(Typo.body).foregroundStyle(.white.opacity(0.85))
            Spacer()
            if let message { Banner(text: message) }
            BigButton(title: "SE CONNECTER", loading: busy) {
                busy = true
                Task { await onLogin(); busy = false }
            }
            Text("Avec votre compte Izimboa (WhatsApp, Google ou e-mail).").font(Typo.bodySmall).foregroundStyle(.white.opacity(0.75))
        }
        .multilineTextAlignment(.center)
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(Brand.navy.ignoresSafeArea())
    }
}

/// Avant le dossier : chargement, ou réseau absent (le dossier se charge depuis le serveur).
struct WelcomeView: View {
    var session: Session
    var message: String?
    var onRetry: () -> Void
    var onLogout: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Spacer()
            Text("Bonjour\(session.name.map { " \($0)" } ?? "") 👋").font(Typo.headline).foregroundStyle(Brand.navy)
            Text("Pour devenir livreur Izimboa, vous allez donner votre nom et photographier votre carte d'identité. Izimboa vérifie puis active votre compte.")
                .font(Typo.body).foregroundStyle(Brand.ink)
            if let phone = session.phone { Text("Numéro du compte : \(formatPhone(phone))").font(Typo.title).foregroundStyle(Brand.navy) }
            if let message { Banner(text: message) } else { ProgressView().controlSize(.large).tint(Brand.sun) }
            Spacer()
            BigButton(title: "RÉESSAYER", action: onRetry)
            SecondaryButton(title: "Se déconnecter", action: onLogout)
        }
        .padding(24)
        .background(Brand.cloud.ignoresSafeArea())
    }
}

/// Accueil : un énorme bouton rond pour passer en ligne. Rien d'autre à comprendre.
struct HomeView: View {
    @ObservedObject var model: AppModel
    @ObservedObject var courier: Courier
    var session: Session
    var file: MyFile?
    var driver: DriverProfile?
    var onLogout: () -> Void
    @State private var menu = false

    private var s: Courier.State { courier.state }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Bonjour\(session.name.map { " \($0)" } ?? "")").font(Typo.headline2).foregroundStyle(s.online ? .white : Brand.navy)
                    Text(s.online ? "Vous êtes en ligne" : "Vous êtes hors ligne").font(Typo.body).foregroundStyle(s.online ? Brand.sun : Brand.slate)
                }
                Spacer()
                Button { menu = true } label: {
                    Image(systemName: "person.crop.circle").font(.system(size: 30)).frame(width: 56, height: 56)
                        .foregroundStyle(s.online ? .white : Brand.navy)
                }
                .accessibilityLabel("Mon compte")
            }
            .padding(.leading, 24).padding(.trailing, 12).padding(.top, 8)

            Spacer(minLength: 8)
            PowerButton(online: s.online, busy: s.busy, still: model.frozen) { Task { await model.toggleOnline() } }
            Spacer(minLength: 8)

            VStack(spacing: 12) {
                if !s.online {
                    if let file { FileReminder(file: file) { model.showFile = true } }
                    if let driver { DriverReminder(profile: driver) { model.showDriver = true } }
                }
                if let m = s.message { Banner(text: m, onClose: { courier.clearMessage() }) }
                else if let i = s.info { Banner(text: i, error: false, onClose: { courier.clearMessage() }) }
                if s.online, let problem = s.settingsProblem {
                    Banner(text: problem)
                    SecondaryButton(title: "Ouvrir les réglages", color: .white) { Phone.settings() }
                } else if s.online { GpsLine(state: s) }
                else if model.askSettings { SecondaryButton(title: "Ouvrir les réglages") { Phone.settings() } }
                Text(s.online ? "Gardez l'application ouverte ou en arrière-plan, sans la fermer. Une course qui arrive sonne comme un appel."
                              : "Passez en ligne pour recevoir des courses près de vous. Votre position n'est partagée que lorsque vous êtes en ligne.")
                    .font(Typo.body).foregroundStyle(s.online ? .white.opacity(0.88) : Brand.slate).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(24)
        }
        .frame(maxWidth: .infinity)
        .background((s.online ? Brand.navy : Brand.cloud).ignoresSafeArea())
        .confirmationDialog(accountTitle, isPresented: $menu, titleVisibility: .visible) {
            Button("Confidentialité") { UIApplication.shared.open(Config.privacyURL) }
            Button("Supprimer mon compte et mes données") { UIApplication.shared.open(Config.accountDeletionURL) }
            if !s.online { Button("Se déconnecter", role: .destructive, action: onLogout) }
            Button("Annuler", role: .cancel) {}
        } message: { Text(s.online ? "Passez hors ligne pour vous déconnecter." : "Izimboa Pro \(Config.version)") }
    }

    private var accountTitle: String { [session.name, session.phone.map(formatPhone)].compactMap { $0 }.joined(separator: " · ") }
}

private struct PowerButton: View {
    var online: Bool
    var busy: Bool
    var still: Bool
    var action: () -> Void
    @State private var pulse = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let color = online ? Brand.go : Brand.offline
        Button(action: action) {
            ZStack {
                Circle().fill(color.opacity(0.22)).frame(width: 264, height: 264).scaleEffect(pulse ? 1.08 : 1)
                Circle().fill(color).frame(width: 224, height: 224).overlay(Circle().strokeBorder(.white.opacity(0.9), lineWidth: 6))
                if busy { ProgressView().controlSize(.large).tint(.white) } else {
                    VStack(spacing: 8) {
                        Image(systemName: "power").font(.system(size: 60, weight: .bold))
                        Text(online ? "EN LIGNE" : "PASSER\nEN LIGNE").font(Typo.headline2).multilineTextAlignment(.center)
                        if online { Text("toucher pour arrêter").font(Typo.bodySmall) }
                    }
                    .foregroundStyle(.white)
                }
            }
        }
        .buttonStyle(PressStyle())
        .disabled(busy)
        .accessibilityLabel(online ? "En ligne, toucher pour arrêter" : "Passer en ligne")
        .task(id: online) {
            pulse = false
            guard online, !still, !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 1.1).repeatForever(autoreverses: true)) { pulse = true }
        }
    }
}

/// État de la position : le livreur sait tout de suite si quelque chose cloche.
private struct GpsLine: View {
    var state: Courier.State

    var body: some View {
        if let e = state.sendError { Banner(text: e) } else {
            TimelineView(.periodic(from: .now, by: 5)) { t in
                Label(text(t.date), systemImage: "location.fill").font(Typo.bodySmall).foregroundStyle(.white.opacity(0.8))
            }
        }
    }

    private func text(_ now: Date) -> String {
        func ago(_ d: Date) -> String {
            let s = max(0, Int(now.timeIntervalSince(d)))
            return s < 60 ? "il y a \(s) s" : "il y a \(s / 60) min"
        }
        guard let gps = state.gpsAt else { return "Recherche de votre position…" }
        guard let sent = state.sentAt else { return "Position trouvée \(ago(gps)), envoi en cours…" }
        return "Position \(ago(gps)) · envoyée \(ago(sent))"
    }
}

/// Ligne d'accueil à toucher.
private struct Reminder: View {
    var text: String
    var color: Color
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack {
                Text(text).font(Typo.body).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                Image(systemName: "chevron.right").font(.system(size: 18, weight: .bold))
            }
            .foregroundStyle(Brand.navy).padding(16).background(color, in: RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(PressStyle())
    }
}

/// Dossier à compléter (livreur déjà actif) ou document qui expire bientôt.
struct FileReminder: View {
    var file: MyFile
    var onOpen: () -> Void
    var body: some View {
        if !file.complete {
            Reminder(text: "Complétez votre dossier" + (file.deadline.map { " avant le \(frenchDay($0))" } ?? "") + ".", color: Brand.sunSoft, action: onOpen)
        } else if file.documents.contains(where: { $0.state == "EXPIRING_SOON" && $0.type.mandatory }) {
            Reminder(text: "Un document expire bientôt : renouvelez-le.", color: Brand.sunSoft, action: onOpen)
        }
    }
}

/// Inviter à devenir chauffeur, ou dire où en est la demande.
struct DriverReminder: View {
    var profile: DriverProfile
    var onOpen: () -> Void
    var body: some View { if profile.available { Reminder(text: text, color: .white, action: onOpen) } }

    private var text: String {
        if profile.canDrive { return "Passagers : vous êtes autorisé." }
        switch profile.status {
        case "NONE": return "Nouveau : transportez aussi des passagers, en moto ou en voiture."
        case "REFUSED": return "Votre demande de chauffeur est à corriger."
        case "SUSPENDED": return "Vos trajets de passagers sont suspendus."
        case "APPROVED" where !profile.documentsReady: return "Un document de chauffeur est à renouveler."
        default: return "Demande de chauffeur en cours de vérification."
        }
    }
}
