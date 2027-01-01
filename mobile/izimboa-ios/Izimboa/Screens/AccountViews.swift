import SwiftUI

/// Connexion demandée avant d'envoyer un colis ou de voir ses envois.
struct LoginView: View {
    var reason: String
    var onDone: () -> Void
    @EnvironmentObject var auth: Auth
    @Environment(\.dismiss) private var dismiss
    @State private var error: String?
    @State private var busy = false

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Connexion", onBack: { dismiss() })
            GeometryReader { geo in
                ScrollView {
                    VStack(spacing: 0) {
                        Image("Logo").resizable().scaledToFit().frame(width: 72, height: 72)
                            .frame(width: 104, height: 104)
                            .background(Color.white, in: RoundedRectangle(cornerRadius: 32, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 32, style: .continuous).strokeBorder(Brand.line, lineWidth: 1))
                            .accessibilityLabel("Izimboa")
                        Text("Connectez-vous avec votre numéro").font(Typo.headline).foregroundStyle(Brand.navy).multilineTextAlignment(.center).padding(.top, 24)
                        Text(reason).font(Typo.body).foregroundStyle(Brand.slate).multilineTextAlignment(.center).padding(.top, 10).padding(.bottom, 24)
                        Card {
                            HStack(spacing: 14) {
                                IconTile(icon: "message.fill", tint: Brand.go, background: Brand.goSoft)
                                Text("Vous recevez un code sur WhatsApp. Aucun mot de passe à retenir.").font(Typo.bodySmall).foregroundStyle(Brand.ink)
                            }
                        }
                        if let error { Banner(text: error).padding(.top, 14) }
                    }
                    .padding(24).frame(maxWidth: .infinity, minHeight: geo.size.height)
                }
            }
            BottomBar {
                BigButton(title: "Recevoir mon code WhatsApp", color: Brand.whatsApp, loading: busy) {
                    Task {
                        busy = true; error = nil
                        do { try await auth.login(); onDone() } catch let e as ApiError { if e.code != "cancelled" { error = e.message } } catch {}
                        busy = false
                    }
                }
                Text("En continuant, vous acceptez les conditions d'utilisation et la politique de confidentialité d'Izimboa.")
                    .font(Typo.note).foregroundStyle(Brand.slate).multilineTextAlignment(.center)
            }
        }
        .background(Brand.cloud)
    }
}

/// Compte : numéro, aide, informations, déconnexion.
struct AccountView: View {
    @EnvironmentObject var auth: Auth
    @EnvironmentObject var model: AppModel
    @State private var error: String?
    @State private var confirmDelete = false
    @State private var deleting = false
    @State private var deleted = false
    @State private var deleteError: String?

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Mon compte", onBack: nil)
            ScrollView {
                VStack(spacing: 14) {
                    if let s = auth.session {
                        Card {
                            HStack(spacing: 16) {
                                Avatar(name: s.name)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(s.name ?? "Client Izimboa").font(Typo.title).foregroundStyle(Brand.navy)
                                    if let p = s.phone { Text(formatPhone(p)).font(Typo.body).foregroundStyle(Brand.slate) }
                                }
                            }
                        }
                    } else {
                        if deleted { Banner(text: "Votre compte et vos données ont été supprimés.", error: false) }
                        if let error { Banner(text: error) }
                        Card(color: Brand.navy, spacing: 14) {
                            Text("Vous n'êtes pas connecté").font(Typo.title).foregroundStyle(.white)
                            Text("Votre numéro WhatsApp suffit pour commander et retrouver vos envois.").font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
                            BigButton(title: "Se connecter") {
                                Task {
                                    error = nil
                                    do { try await auth.login() } catch let e as ApiError { if e.code != "cancelled" { error = e.message } } catch {}
                                }
                            }
                        }
                    }
                    Card(spacing: 4) {
                        SectionTitle("Besoin d'aide ?")
                        LinkRow(icon: "envelope.fill", text: "Écrire un e-mail", detail: Config.supportEmail, url: "mailto:\(Config.supportEmail)")
                        LinkRow(icon: "headphones", text: "Formulaire de contact", detail: "Sur izimboa.com", url: "https://izimboa.com/cm/fr/contact/")
                    }
                    Card(spacing: 4) {
                        SectionTitle("À propos")
                        LinkRow(icon: "globe", text: "Site izimboa.com", url: "https://izimboa.com/cm/fr/")
                        LinkRow(icon: "checkmark.shield.fill", text: "Politique de confidentialité", url: "https://izimboa.com/cm/fr/confidentialite/")
                    }
                    if auth.session != nil {
                        SecondaryButton(title: "Se déconnecter", icon: "rectangle.portrait.and.arrow.right") {
                            Task { await auth.logout(); model.recent = nil }
                        }
                        if let deleteError { Banner(text: deleteError) }
                        DeleteAccountButton(busy: deleting) { deleteError = nil; confirmDelete = true }
                    }
                    Text("Izimboa \(Config.version) · Data Engineering Consulting, Douala").font(Typo.note).foregroundStyle(Brand.slate).multilineTextAlignment(.center)
                }
                .padding(16)
            }
        }
        .background(Brand.cloud)
        .toolbar(.hidden, for: .navigationBar)
        .alert("Supprimer votre compte ?", isPresented: $confirmDelete) {
            Button("Supprimer définitivement", role: .destructive) { Task { await delete() } }
            Button("Annuler", role: .cancel) {}
        } message: {
            Text("Votre nom, votre numéro, vos adresses, vos documents et vos photos sont effacés tout de suite. C'est définitif. Seuls les montants et les dates des opérations passées sont gardés pour la comptabilité, sans votre nom.")
        }
    }

    private func delete() async {
        deleting = true
        do { try await model.deleteAccount(); deleted = true } catch { deleteError = error.localizedDescription }
        deleting = false
    }
}

/// Suppression du compte, sous la déconnexion.
private struct DeleteAccountButton: View {
    var busy: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                if busy { ProgressView().tint(Brand.stop) } else { Image(systemName: "trash.fill") }
                Text("Supprimer mon compte et mes données")
            }
            .font(Typo.body).foregroundStyle(Brand.stop).frame(maxWidth: .infinity, minHeight: 52).contentShape(Rectangle())
        }
        .disabled(busy)
    }
}

/// Ligne à toucher, avec son icône (aide, liens).
private struct LinkRow: View {
    var icon: String
    var text: String
    var detail: String? = nil
    var tint: Color = Brand.navy
    var background: Color = Brand.blueSoft
    var url: String

    var body: some View {
        Link(destination: URL(string: url)!) {
            HStack(spacing: 14) {
                IconTile(icon: icon, tint: tint, background: background, size: 42)
                VStack(alignment: .leading, spacing: 1) {
                    Text(text).font(Typo.body).foregroundStyle(tint == Brand.stop ? tint : Brand.ink).multilineTextAlignment(.leading)
                    if let detail { Text(detail).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 15, weight: .semibold)).foregroundStyle(Brand.slate)
            }
            .padding(.vertical, 8).contentShape(Rectangle())
        }
    }
}

/// Service pas encore ouvert (décidé par le serveur pour Course ; Manger plus tard).
struct ComingSoonView: View {
    var service: String
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let ride = service == "Course"
        VStack(spacing: 0) {
            ScreenHeader(title: service, onBack: { dismiss() })
            VStack {
                Spacer()
                EmptyState(
                    icon: ride ? "car.fill" : "fork.knife", title: "\(service) arrive bientôt",
                    text: ride ? "Commander une moto ou une voiture avec un prix fixe, un chauffeur vérifié et le trajet suivi en direct."
                               : "Commander auprès des restaurants de votre quartier et suivre votre repas jusqu'à votre porte.",
                    tint: ride ? ServiceColor.ride : ServiceColor.eat, background: ride ? ServiceColor.rideSoft : ServiceColor.eatSoft
                ) { SecondaryButton(title: "Retour à l'accueil") { dismiss() } }
                Spacer()
            }
            .padding(24)
        }
        .background(Brand.cloud)
    }
}
