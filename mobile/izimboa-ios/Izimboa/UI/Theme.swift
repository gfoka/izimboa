import SwiftUI

/// Couleurs Izimboa, contrastes forts pour la lecture en plein soleil (les mêmes que sur Android).
enum Brand {
    static let navy = Color(hex: 0x0B2545)
    static let navy2 = Color(hex: 0x13345E)
    static let sun = Color(hex: 0xF28C28)
    static let sunSoft = Color(hex: 0xFFF3E6)
    static let cloud = Color(hex: 0xF4F6F9)
    static let line = Color(hex: 0xE3E8EF)
    static let slate = Color(hex: 0x4A5A70)
    static let ink = Color(hex: 0x14243A)
    static let go = Color(hex: 0x14894E)
    static let goSoft = Color(hex: 0xE6F5EC)
    static let stop = Color(hex: 0xB42318)
    static let stopSoft = Color(hex: 0xFDECEA)
    static let whatsApp = Color(hex: 0x128C4A)
    static let brownSun = Color(hex: 0x8A4B0B)
    static let blueSoft = Color(hex: 0xE8F0FB)
}

/// Couleurs des services.
enum ServiceColor {
    static let ride = Color(hex: 0x2F6FED)
    static let parcel = Color(hex: 0xE0640E)
    static let eat = Color(hex: 0xD9344E)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

/// Tailles de texte, alignées sur l'application Android, qui suivent la taille de texte choisie dans les réglages.
enum Typo {
    static let headline = Font.system(size: 30, weight: .heavy)
    static let headline2 = Font.system(size: 24, weight: .heavy)
    static let title = Font.system(size: 21, weight: .bold)
    static let titleSmall = Font.system(size: 18, weight: .bold)
    static let body = Font.system(size: 18)
    static let bodySmall = Font.system(size: 16)
    static let button = Font.system(size: 19, weight: .heavy)
}

// ---- Composants ----

/// Grand bouton principal (au moins 56 points de haut : facile à toucher en moto, au soleil).
struct BigButton: View {
    var title: String
    var color: Color = Brand.navy
    var textColor: Color = .white
    var loading = false
    var enabled = true
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack {
                if loading { ProgressView().tint(textColor) } else { Text(title).font(Typo.button).multilineTextAlignment(.center) }
            }
            .frame(maxWidth: .infinity, minHeight: 58)
            .padding(.horizontal, 12)
            .foregroundStyle(textColor)
            .background(enabled ? color : color.opacity(0.4), in: RoundedRectangle(cornerRadius: 16))
        }
        .disabled(!enabled || loading)
    }
}

struct SecondaryButton: View {
    var title: String
    var color: Color = Brand.navy
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title).font(.system(size: 17, weight: .bold))
                .frame(maxWidth: .infinity, minHeight: 50)
                .foregroundStyle(color)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(color.opacity(0.35), lineWidth: 1.5))
        }
    }
}

/// Carte blanche à coins arrondis.
struct Card<Content: View>: View {
    var color: Color = .white
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) { content }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color, in: RoundedRectangle(cornerRadius: 20))
    }
}

/// Message d'erreur ou d'information, refermable.
struct Banner: View {
    var text: String
    var error = true
    var onClose: (() -> Void)? = nil

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: error ? "exclamationmark.circle.fill" : "checkmark.circle.fill")
                .foregroundStyle(error ? Brand.stop : Brand.go)
            Text(text).font(Typo.bodySmall).foregroundStyle(error ? Brand.stop : Brand.go).frame(maxWidth: .infinity, alignment: .leading)
            if let onClose {
                Button(action: onClose) { Image(systemName: "xmark").foregroundStyle(Brand.slate) }
                    .accessibilityLabel("Fermer")
            }
        }
        .padding(14)
        .background(error ? Brand.stopSoft : Brand.goSoft, in: RoundedRectangle(cornerRadius: 14))
    }
}

struct Pill: View {
    var text: String
    var background: Color
    var foreground: Color

    var body: some View {
        Text(text).font(.system(size: 14, weight: .bold)).lineLimit(1)
            .padding(.horizontal, 10).padding(.vertical, 5)
            .foregroundStyle(foreground)
            .background(background, in: Capsule())
    }
}

func statusColors(_ status: String) -> (Color, Color) {
    switch status {
    case "DELIVERED": return (Brand.goSoft, Brand.go)
    case "FAILED": return (Brand.stopSoft, Brand.stop)
    case "CANCELLED", "RETURNED": return (Brand.cloud, Brand.slate)
    case "CREATED": return (Brand.sunSoft, Brand.brownSun)
    default: return (Brand.blueSoft, Brand.navy)
    }
}

struct StatusPill: View {
    var status: String
    var short = true
    var body: some View {
        let (bg, fg) = statusColors(status)
        Pill(text: short ? (Statuses.short[status] ?? status) : Statuses.of(status), background: bg, foreground: fg)
    }
}

/// En-tête d'écran : retour + titre.
struct ScreenHeader: View {
    var title: String
    var onBack: (() -> Void)?

    var body: some View {
        HStack(spacing: 4) {
            if let onBack {
                Button(action: onBack) {
                    Image(systemName: "chevron.left").font(.system(size: 20, weight: .semibold)).foregroundStyle(Brand.navy)
                        .frame(width: 44, height: 44)
                }
                .accessibilityLabel("Retour")
            } else {
                Spacer().frame(width: 12)
            }
            Text(title).font(Typo.title).foregroundStyle(Brand.navy).lineLimit(1)
            Spacer()
        }
        .padding(.horizontal, 8).padding(.vertical, 6)
        .background(Color.white.ignoresSafeArea(edges: .top))
    }
}

struct SectionTitle: View {
    var text: String
    init(_ text: String) { self.text = text }
    var body: some View { Text(text).font(Typo.titleSmall).foregroundStyle(Brand.navy) }
}

/// Champ de saisie avec libellé, aide et erreur.
struct Field: View {
    var label: String
    @Binding var text: String
    var placeholder: String = ""
    var keyboard: UIKeyboardType = .default
    var error: String? = nil
    var hint: String? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label).font(.system(size: 15, weight: .semibold)).foregroundStyle(Brand.slate)
            TextField(placeholder, text: $text)
                .font(Typo.body)
                .keyboardType(keyboard)
                .textContentType(keyboard == .phonePad ? .telephoneNumber : nil)
                .padding(.horizontal, 14).frame(minHeight: 52)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(error != nil ? Brand.stop : Brand.line, lineWidth: 1.5))
            if let below = error ?? hint {
                Text(below).font(Typo.bodySmall).foregroundStyle(error != nil ? Brand.stop : Brand.slate)
            }
        }
    }
}

/// Ligne « libellé … montant » d'un détail de prix.
struct PriceLine: View {
    var label: String
    var value: String
    var strong = false
    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(label).font(strong ? Typo.titleSmall : Typo.bodySmall).foregroundStyle(strong ? Brand.navy : Brand.slate)
            Spacer(minLength: 12)
            Text(value).font(strong ? Typo.titleSmall : Typo.bodySmall).foregroundStyle(Brand.navy)
        }
    }
}
