import SwiftUI

struct LoginView: View {
    var message: String?
    var onLogin: () async -> Void
    @State private var busy = false

    var body: some View {
        VStack(spacing: 14) {
            CenteredScroll {
                Image("Symbol").resizable().scaledToFit().frame(width: 100, height: 100).frame(width: 136, height: 136)
                    .background(Brand.navy2, in: RoundedRectangle(cornerRadius: 40)).accessibilityHidden(true)
                Text("Izimboa Pro").font(Typo.display).foregroundStyle(.white).padding(.top, 24)
                Text("Recevez des courses près de vous.").font(Typo.body).foregroundStyle(.white.opacity(0.8)).multilineTextAlignment(.center).padding(.top, 8)
                VStack(alignment: .leading, spacing: 16) {
                    promise("banknote.fill", "Votre gain est affiché avant d'accepter")
                    promise("bell.badge.fill", "Une course sonne comme un appel")
                    promise("power", "Vous travaillez quand vous voulez")
                }
                .padding(.top, 32)
            }
            if let message { Banner(text: message) }
            BigButton(title: "Se connecter", loading: busy) {
                busy = true
                Task { await onLogin(); busy = false }
            }
            Text("Avec votre compte Izimboa : WhatsApp, Google ou e-mail.").font(Typo.bodySmall).foregroundStyle(.white.opacity(0.75)).multilineTextAlignment(.center)
        }
        .padding(24)
        .background(Brand.navy.ignoresSafeArea())
        .statusBar(onDark: true)
    }

    private func promise(_ icon: String, _ text: String) -> some View {
        HStack(spacing: 14) {
            IconTile(icon: icon, tint: Brand.sun, background: Brand.navy2, size: 44)
            Text(text).font(Typo.body).foregroundStyle(.white).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

/// Avant le dossier : chargement, ou réseau absent (le dossier se charge depuis le serveur).
struct WelcomeView: View {
    var session: Session
    var message: String?
    var onRetry: () -> Void
    var onLogout: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    Text("Bonjour\(session.name.map { " \($0)" } ?? "")").font(Typo.displaySmall).foregroundStyle(Brand.navy)
                    Text("Trois étapes pour devenir livreur Izimboa.").font(Typo.body).foregroundStyle(Brand.slate)
                    Card(spacing: 18) {
                        IconRow(icon: "person.fill", tint: Brand.sunText, tile: Brand.sunSoft, title: "Votre nom", text: "Comme sur votre carte d'identité.")
                        IconRow(icon: "camera.fill", tint: Brand.sunText, tile: Brand.sunSoft, title: "Votre carte d'identité", text: "Vous la photographiez avec ce téléphone.")
                        IconRow(icon: "checkmark.shield.fill", tint: Brand.sunText, tile: Brand.sunSoft, title: "La vérification", text: "Izimboa contrôle, puis active votre compte.")
                    }
                    if let phone = session.phone {
                        Card(spacing: 2) {
                            Text("Numéro du compte").font(Typo.label).foregroundStyle(Brand.slate)
                            Text(formatPhone(phone)).font(Typo.title).foregroundStyle(Brand.navy)
                        }
                    }
                    if let message { Banner(text: message) } else {
                        HStack(spacing: 12) {
                            ProgressView().tint(Brand.sun)
                            Text("Chargement de votre dossier…").font(Typo.bodyMedium).foregroundStyle(Brand.slate)
                        }
                    }
                }
                .padding(.horizontal, 20).padding(.vertical, 28)
            }
            BottomBar {
                BigButton(title: "Réessayer", action: onRetry)
                SecondaryButton(title: "Se déconnecter", action: onLogout)
            }
        }
        .background(Brand.cloud.ignoresSafeArea())
        .statusBar(onDark: false)
    }
}

/// Accueil : un énorme bouton rond pour passer en ligne. Orange quand il attend un appui, vert quand il est actif.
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
            header
            GeometryReader { g in
                PowerButton(online: s.online, busy: s.busy, still: model.frozen, size: max(120, min(224, g.size.height * 0.78, g.size.width * 0.6))) {
                    Task { await model.toggleOnline() }
                }
                .frame(width: g.size.width, height: g.size.height)
            }
            VStack(spacing: 10) {
                if !s.online {
                    if let file { FileReminder(file: file) { model.showFile = true } }
                    if let driver { DriverReminder(profile: driver) { model.showDriver = true } }
                }
                if let m = s.message { Banner(text: m, onClose: { courier.clearMessage() }) }
                else if let i = s.info { Banner(text: i, error: false, onClose: { courier.clearMessage() }) }
                if s.online { online } else { offline }
            }
            .padding(.horizontal, 16).padding(.bottom, 16)
        }
        .background((s.online ? Brand.navy : Brand.cloud).ignoresSafeArea())
        .statusBar(onDark: s.online)
        .confirmationDialog(accountTitle, isPresented: $menu, titleVisibility: .visible) {
            Button("Confidentialité") { UIApplication.shared.open(Config.privacyURL) }
            Button("Supprimer mon compte et mes données") { UIApplication.shared.open(Config.accountDeletionURL) }
            if !s.online { Button("Se déconnecter", role: .destructive, action: onLogout) }
            Button("Annuler", role: .cancel) {}
        } message: { Text(s.online ? "Passez hors ligne pour vous déconnecter." : "Izimboa Pro \(Config.version)") }
    }

    private var header: some View {
        HStack(spacing: 14) {
            Group {
                if let c = session.name?.trimmed.first { Text(String(c).uppercased()).font(Typo.title) } else { Icon("person.fill", 22) }
            }
            .foregroundStyle(.white).frame(width: 52, height: 52).background(s.online ? Brand.navy2 : Brand.navy, in: Circle())
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 5) {
                Text("Bonjour\(session.name.map { " \($0)" } ?? "")").font(Typo.title).foregroundStyle(s.online ? .white : Brand.navy).lineLimit(1)
                if s.online { Pill(text: "En ligne", background: Color(hex: 0x1B5A50), color: Color(hex: 0x9BF0BF), dot: true) }
                else { Pill(text: "Hors ligne", background: Brand.line, color: Brand.slate, dot: true) }
            }
            Spacer(minLength: 0)
            Button { menu = true } label: {
                Icon("ellipsis", 22).frame(width: 56, height: 56).foregroundStyle(s.online ? .white : Brand.slate).contentShape(Rectangle())
            }
            .accessibilityLabel("Mon compte")
        }
        .padding(.leading, 20).padding(.trailing, 8).padding(.top, 12)
    }

    @ViewBuilder private var online: some View {
        if let problem = s.settingsProblem {
            Banner(text: problem)
            SecondaryButton(title: "Ouvrir les réglages", icon: "gearshape.fill", color: .white) { Phone.settings() }
        }
        VStack(alignment: .leading, spacing: 14) {
            if s.settingsProblem == nil { GpsLine(state: s) }
            Note(icon: "bell.badge.fill", text: "Une course qui arrive sonne comme un appel. Laissez l'application ouverte ou en arrière-plan, sans la fermer.",
                 color: .white, tint: Brand.sun)
        }
        .padding(18).background(Brand.navy2, in: RoundedRectangle(cornerRadius: 24))
    }

    @ViewBuilder private var offline: some View {
        if model.askSettings { SecondaryButton(title: "Ouvrir les réglages", icon: "gearshape.fill") { Phone.settings() } }
        Note(icon: "location.fill", text: "Votre position est partagée seulement quand vous êtes en ligne.", color: Brand.slate, tint: Brand.slate).padding(6)
    }

    private var accountTitle: String { [session.name, session.phone.map(formatPhone)].compactMap { $0 }.joined(separator: " · ") }
}

private struct Note: View {
    var icon: String
    var text: String
    var color: Color
    var tint: Color
    var body: some View {
        HStack(spacing: 12) {
            Icon(icon, 20).foregroundStyle(tint).frame(width: 24)
            Text(text).font(Typo.bodyMedium).foregroundStyle(color).fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

private struct PowerButton: View {
    var online: Bool
    var busy: Bool
    var still: Bool
    var size: CGFloat
    var action: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let content = online ? Color.white : Brand.navy
        ZStack {
            if online { waves } else { Circle().fill(Brand.sun.opacity(0.16)).frame(width: size * 1.18, height: size * 1.18) }
            Button(action: action) {
                VStack(spacing: 6) {
                    if busy { ProgressView().controlSize(.large).tint(content) } else {
                        Icon("power", size * 0.26)
                        Text(online ? "En ligne" : "Passer\nen ligne").font(Typo.headline2).multilineTextAlignment(.center)
                        if online { Text("Toucher pour arrêter").font(Typo.bodySmall) }
                    }
                }
                .foregroundStyle(content)
                .frame(width: size, height: size)
                .background(online ? Brand.goOnDark : Brand.sun, in: Circle())
                .shadow(color: Brand.sun.opacity(online ? 0 : 0.35), radius: 14, y: 6)
                .contentShape(Circle())
            }
            .buttonStyle(PressStyle())
            .disabled(busy)
            .accessibilityLabel(online ? "En ligne, toucher pour arrêter" : "Passer en ligne")
        }
    }

    /// En ligne : deux ondes partent du bouton, comme un radar qui cherche une course.
    private var waves: some View {
        let frozen = still || reduceMotion
        return TimelineView(.animation(minimumInterval: 1 / 30, paused: frozen)) { t in
            let p = frozen ? 0.35 : t.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 2.6) / 2.6
            ZStack { wave(p); wave((p + 0.5).truncatingRemainder(dividingBy: 1)) }
        }
        .accessibilityHidden(true)
        .allowsHitTesting(false)
    }

    private func wave(_ p: Double) -> some View {
        Circle().fill(Color(hex: 0x4BD98A).opacity(0.3 * (1 - p))).frame(width: size * (1 + p * 0.5), height: size * (1 + p * 0.5))
    }
}

/// État de la position : le livreur sait tout de suite si quelque chose cloche.
private struct GpsLine: View {
    var state: Courier.State

    var body: some View {
        if let e = state.sendError { Banner(text: e) } else {
            TimelineView(.periodic(from: .now, by: 5)) { t in
                Note(icon: state.sentAt == nil ? "location" : "location.fill", text: text(t.date), color: .white,
                     tint: state.sentAt == nil ? Brand.sun : Color(hex: 0x6BE3A0))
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
        return "Position envoyée \(ago(sent))"
    }
}

/// Rappel sur l'accueil : une ligne à toucher.
private struct Reminder: View {
    var icon: String
    var title: String
    var text: String
    var warn: Bool
    var action: () -> Void
    var body: some View {
        RowCard(icon: icon, tile: warn ? Brand.sun : Brand.blueSoft, title: title, detail: text, color: warn ? Brand.sunSoft : .white, action: action)
    }
}

/// Dossier à compléter (livreur déjà actif) ou document qui expire bientôt.
struct FileReminder: View {
    var file: MyFile
    var onOpen: () -> Void
    var body: some View {
        if !file.complete {
            Reminder(icon: "person.text.rectangle.fill", title: "Votre dossier",
                     text: "Complétez votre dossier" + (file.deadline.map { " avant le \(frenchDay($0))" } ?? "") + ".", warn: true, action: onOpen)
        } else if file.documents.contains(where: { $0.state == "EXPIRING_SOON" && $0.type.mandatory }) {
            Reminder(icon: "person.text.rectangle.fill", title: "Votre dossier", text: "Un document expire bientôt : renouvelez-le.", warn: true, action: onOpen)
        }
    }
}

/// Inviter à devenir chauffeur, ou dire où en est la demande.
struct DriverReminder: View {
    var profile: DriverProfile
    var onOpen: () -> Void

    var body: some View {
        if profile.available {
            Reminder(icon: "car.fill", title: profile.status == "NONE" ? "Transportez des passagers" : "Passagers", text: text,
                     warn: profile.status == "REFUSED" || profile.status == "SUSPENDED" || (profile.status == "APPROVED" && !profile.documentsReady),
                     action: onOpen)
        }
    }

    private var text: String {
        if profile.canDrive { return "Vous êtes autorisé." }
        switch profile.status {
        case "NONE": return "En plus des colis, en moto ou en voiture."
        case "REFUSED": return "Votre demande de chauffeur est à corriger."
        case "SUSPENDED": return "Vos trajets sont suspendus."
        case "APPROVED" where !profile.documentsReady: return "Un document de chauffeur est à renouveler."
        default: return "Demande de chauffeur en cours de vérification."
        }
    }
}
