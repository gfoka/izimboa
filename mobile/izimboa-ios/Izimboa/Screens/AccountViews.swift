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
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text("Connectez-vous avec votre numéro").font(Typo.headline2).foregroundStyle(Brand.navy)
                    Text("\(reason) Vous recevez un code sur WhatsApp : pas de mot de passe à retenir.").font(Typo.body).foregroundStyle(Brand.slate)
                    if let error { Banner(text: error) }
                    BigButton(title: "Recevoir mon code WhatsApp", color: Brand.whatsApp, loading: busy) {
                        Task {
                            busy = true; error = nil
                            do { try await auth.login(); onDone() } catch let e as ApiError { if e.code != "cancelled" { error = e.message } } catch {}
                            busy = false
                        }
                    }
                    .padding(.top, 8)
                    Text("En continuant, vous acceptez les conditions d'utilisation et la politique de confidentialité d'Izimboa.")
                        .font(Typo.bodySmall).foregroundStyle(Brand.slate)
                }
                .padding(24)
            }
        }
        .background(Brand.cloud)
    }
}

/// Compte : numéro, aide, informations, déconnexion.
struct AccountView: View {
    @EnvironmentObject var auth: Auth
    @EnvironmentObject var model: AppModel
    @Environment(\.openURL) private var openURL
    @State private var error: String?

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Mon compte", onBack: nil)
            ScrollView {
                VStack(spacing: 14) {
                    Card {
                        if let s = auth.session {
                            Text(s.name ?? "Client Izimboa").font(Typo.title).foregroundStyle(Brand.navy)
                            if let p = s.phone { Text(formatPhone(p)).font(Typo.body).foregroundStyle(Brand.slate) }
                        } else {
                            Text("Vous n'êtes pas connecté").font(Typo.title).foregroundStyle(Brand.navy)
                            if let error { Banner(text: error) }
                            BigButton(title: "Se connecter") {
                                Task {
                                    do { try await auth.login() } catch let e as ApiError { if e.code != "cancelled" { error = e.message } } catch {}
                                }
                            }
                        }
                    }
                    Card {
                        SectionTitle("Besoin d'aide ?")
                        Text("Écrivez-nous à \(Config.supportEmail) ou par le formulaire de contact du site.").font(Typo.body).foregroundStyle(Brand.ink)
                        SecondaryButton(title: "Écrire un e-mail") { openURL(URL(string: "mailto:\(Config.supportEmail)")!) }
                        SecondaryButton(title: "Formulaire de contact") { openURL(URL(string: "https://izimboa.com/cm/fr/contact/")!) }
                    }
                    Card {
                        SectionTitle("À propos")
                        LinkLine(text: "Politique de confidentialité", url: "https://izimboa.com/cm/fr/confidentialite/")
                        LinkLine(text: "Supprimer mon compte et mes données", url: "https://izimboa.com/cm/fr/confidentialite/#suppression-compte")
                        LinkLine(text: "Site izimboa.com", url: "https://izimboa.com/cm/fr/")
                        Text("Izimboa \(Config.version) · Data Engineering Consulting, Douala").font(Typo.bodySmall).foregroundStyle(Brand.slate)
                    }
                    if auth.session != nil {
                        SecondaryButton(title: "Se déconnecter", color: Brand.stop) {
                            Task { await auth.logout(); model.recent = nil }
                        }
                    }
                }
                .padding(16)
            }
        }
        .background(Brand.cloud)
        .toolbar(.hidden, for: .navigationBar)
    }
}

private struct LinkLine: View {
    var text: String
    var url: String
    var body: some View {
        Link(destination: URL(string: url)!) {
            Text(text).font(Typo.body).foregroundStyle(Brand.navy).frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 6)
        }
    }
}

/// Service pas encore ouvert (Course tant que la licence VTC n'est pas obtenue, Manger plus tard).
struct ComingSoonView: View {
    var service: String
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let ride = service == "Course"
        let color = ride ? ServiceColor.ride : ServiceColor.eat
        VStack(spacing: 0) {
            ScreenHeader(title: service, onBack: { dismiss() })
            VStack(spacing: 0) {
                Spacer()
                Image(systemName: ride ? "car.fill" : "fork.knife").font(.system(size: 40)).foregroundStyle(color)
                    .frame(width: 84, height: 84).background(color.opacity(0.12), in: RoundedRectangle(cornerRadius: 24))
                Text("\(service) arrive bientôt").font(Typo.headline2).foregroundStyle(Brand.navy).multilineTextAlignment(.center).padding(.top, 20)
                Text(ride ? "Commander une moto ou une voiture avec un prix fixe, un chauffeur vérifié et le trajet suivi en direct. Nous ouvrirons ce service dès que toutes les autorisations seront obtenues."
                          : "Commander auprès des restaurants de votre quartier et suivre votre repas jusqu'à votre porte.")
                    .font(Typo.body).foregroundStyle(Brand.slate).multilineTextAlignment(.center).padding(.top, 10)
                SecondaryButton(title: "Retour à l'accueil") { dismiss() }.padding(.top, 24)
                Spacer()
            }
            .padding(28)
        }
        .background(Brand.cloud)
    }
}
