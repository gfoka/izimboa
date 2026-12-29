import SwiftUI

/// Couleurs Izimboa, contrastes forts pour la lecture en plein soleil (les mêmes que sur Android).
enum Brand {
    static let navy = Color(hex: 0x0B2545)
    static let sun = Color(hex: 0xF28C28)
    static let sunSoft = Color(hex: 0xFFF3E6)
    /// Orange assez foncé pour se lire en texte sur fond blanc.
    static let sunText = Color(hex: 0xB45309)
    static let cloud = Color(hex: 0xF4F6F9)
    static let line = Color(hex: 0xE3E8EF)
    static let slate = Color(hex: 0x4A5A70)
    static let ink = Color(hex: 0x14243A)
    static let go = Color(hex: 0x14894E)
    static let goSoft = Color(hex: 0xE6F5EC)
    static let stop = Color(hex: 0xB42318)
    static let stopSoft = Color(hex: 0xFDECEA)
    static let whatsApp = Color(hex: 0x128C4A)
    static let offline = Color(hex: 0x66748A)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

enum Typo {
    static let displayLarge = Font.system(size: 52, weight: .black)
    static let display = Font.system(size: 40, weight: .black)
    static let headline = Font.system(size: 30, weight: .heavy)
    static let headline2 = Font.system(size: 24, weight: .heavy)
    static let title = Font.system(size: 21, weight: .bold)
    static let titleSmall = Font.system(size: 18, weight: .bold)
    static let body = Font.system(size: 18)
    static let bodySmall = Font.system(size: 16)
    static let button = Font.system(size: 19, weight: .heavy)
}

/// Bouton principal : 72 points de haut, pleine largeur, utilisable avec un gant.
struct BigButton: View {
    var title: String
    var icon: String? = nil
    var color: Color = Brand.sun
    var textColor: Color = Brand.navy
    var enabled = true
    var loading = false
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                if loading { ProgressView().controlSize(.large).tint(textColor) } else {
                    if let icon { Image(systemName: icon).font(.system(size: 24, weight: .bold)).accessibilityHidden(true) }
                    Text(title).font(Typo.button).multilineTextAlignment(.center)
                }
            }
            .frame(maxWidth: .infinity, minHeight: 72)
            .padding(.horizontal, 12)
            .foregroundStyle(textColor)
            .background(color.opacity(enabled ? 1 : 0.45), in: RoundedRectangle(cornerRadius: 20))
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled || loading)
        .accessibilityLabel(title)
    }
}

/// Réaction immédiate au toucher.
struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(.easeOut(duration: 0.1), value: configuration.isPressed)
    }
}

struct SecondaryButton: View {
    var title: String
    var color: Color = Brand.navy
    var enabled = true
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(Typo.titleSmall).multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: 60)
                .padding(.horizontal, 12)
                .foregroundStyle(color)
                .contentShape(RoundedRectangle(cornerRadius: 18))
                .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(color, lineWidth: 2))
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.4)
    }
}

/// Gros bouton rond avec libellé dessous (Appeler, WhatsApp, Itinéraire).
struct RoundAction: View {
    var icon: String
    var label: String
    var color: Color
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: icon).font(.system(size: 28, weight: .semibold)).foregroundStyle(.white)
                    .frame(width: 68, height: 68).background(color, in: Circle())
                Text(label).font(Typo.bodySmall).foregroundStyle(Brand.ink)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label)
    }
}

struct Card<Content: View>: View {
    var color: Color = .white
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 8) { content }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color, in: RoundedRectangle(cornerRadius: 22))
    }
}

struct Pill: View {
    var text: String
    var body: some View {
        Text(text).font(.system(size: 16, weight: .heavy)).foregroundStyle(Brand.navy)
            .padding(.horizontal, 12).padding(.vertical, 5).background(Brand.sun, in: Capsule())
    }
}

/// Bandeau d'information ou d'erreur, bien visible.
struct Banner: View {
    var text: String
    var error = true
    var onClose: (() -> Void)? = nil

    var body: some View {
        HStack(spacing: 12) {
            Text(text).font(Typo.body).fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
            if let onClose {
                Button(action: onClose) { Text("OK").font(Typo.button).frame(minWidth: 44, minHeight: 44).contentShape(Rectangle()) }
            }
        }
        .foregroundStyle(error ? Brand.stop : Brand.go)
        .padding(16)
        .background(error ? Brand.stopSoft : Brand.goSoft, in: RoundedRectangle(cornerRadius: 16))
    }
}

/// Montant à encaisser, bien en vue.
struct CashBox: View {
    var label: String
    var amount: Int64
    var detail: String? = nil

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: "banknote.fill").font(.system(size: 28)).foregroundStyle(Brand.navy).accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(label).font(Typo.bodySmall).foregroundStyle(Brand.slate)
                Text(fcfa(amount)).font(Typo.headline).foregroundStyle(Brand.navy)
                if let detail { Text(detail).font(Typo.body).foregroundStyle(Brand.slate) }
            }
            Spacer(minLength: 0)
        }
        .padding(18)
        .background(Brand.sunSoft, in: RoundedRectangle(cornerRadius: 20))
        .accessibilityElement(children: .combine)
    }
}

/// Champ de saisie avec libellé.
struct Field: View {
    var label: String
    @Binding var text: String
    var keyboard: UIKeyboardType = .default
    var caps: TextInputAutocapitalization = .words
    var limit = 120

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label).font(Typo.bodySmall).foregroundStyle(Brand.slate).accessibilityHidden(true)
            TextField("", text: $text)
                .font(Typo.title).foregroundStyle(Brand.ink)
                .keyboardType(keyboard)
                .textInputAutocapitalization(caps)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .accessibilityLabel(label)
                .padding(.horizontal, 16).frame(minHeight: 60)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Brand.line, lineWidth: 2))
                .onChange(of: text) { if $0.count > limit { text = String($0.prefix(limit)) } }
        }
    }
}

/// Page du dossier : titre, contenu qui défile, bouton en bas.
struct Page<Content: View, Bottom: View>: View {
    var title: String
    var onBack: (() -> Void)?
    @ViewBuilder var content: Content
    @ViewBuilder var bottom: Bottom

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 4) {
                if let onBack {
                    Button(action: onBack) {
                        Image(systemName: "arrow.left").font(.system(size: 22, weight: .bold)).frame(width: 56, height: 56).contentShape(Rectangle())
                    }
                    .accessibilityLabel("Retour")
                } else {
                    Spacer().frame(width: 16, height: 56)
                }
                Text(title).font(Typo.headline2).lineLimit(2).minimumScaleFactor(0.8)
                Spacer(minLength: 0)
            }
            .foregroundStyle(Brand.navy)
            .padding(.horizontal, 8)
            ScrollView {
                VStack(alignment: .leading, spacing: 14) { content }.padding(.horizontal, 24).padding(.vertical, 12)
            }
            .scrollDismissesKeyboard(.interactively)
            VStack(spacing: 12) { bottom }.padding(.horizontal, 24).padding(.top, 12).padding(.bottom, 16)
        }
        .background(Brand.cloud.ignoresSafeArea())
    }
}

/// Fin de course : plein écran, vert si c'est réussi.
struct DoneScreen: View {
    var ok: Bool
    var title: String
    var detail: String?
    var onClose: () -> Void

    var body: some View {
        VStack(spacing: 16) {
            Spacer()
            Image(systemName: ok ? "checkmark.circle.fill" : "arrow.uturn.backward.circle.fill").font(.system(size: 110)).accessibilityHidden(true)
            Text(title).font(Typo.display)
            if let detail { Text(detail).font(Typo.titleSmall) }
            Spacer()
            BigButton(title: "TERMINER", color: .white, textColor: ok ? Brand.go : Brand.navy, action: onClose)
        }
        .multilineTextAlignment(.center)
        .foregroundStyle(.white)
        .padding(24)
        .frame(maxWidth: .infinity)
        .background((ok ? Brand.go : Brand.navy).ignoresSafeArea())
    }
}

/// Écran « Que se passe-t-il ? » et ses choix en un appui.
struct ProblemPage<Content: View>: View {
    var onBack: () -> Void
    @ViewBuilder var content: Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                BackLink(action: onBack)
                Text("Que se passe-t-il ?").font(Typo.headline).foregroundStyle(Brand.navy)
                content
            }
            .padding(16)
        }
        .background(Brand.cloud.ignoresSafeArea())
    }
}

struct BackLink: View {
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            Label("Retour", systemImage: "arrow.left").font(Typo.titleSmall).foregroundStyle(Brand.navy).frame(minHeight: 48).contentShape(Rectangle())
        }
    }
}

struct ProblemLink: View {
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            Label("Signaler un problème", systemImage: "exclamationmark.triangle.fill").font(Typo.titleSmall).foregroundStyle(Brand.stop)
                .frame(maxWidth: .infinity, minHeight: 52).contentShape(Rectangle())
        }
    }
}
