import CoreText
import SwiftUI

/// Couleurs Izimboa, contrastes forts pour la lecture en plein soleil (les mêmes que sur Android).
enum Brand {
    static let navy = Color(hex: 0x0B2545)
    static let navy2 = Color(hex: 0x16365F)
    static let sun = Color(hex: 0xF28C28)
    static let sunSoft = Color(hex: 0xFFF1E0)
    static let cloud = Color(hex: 0xF4F6F9)
    static let line = Color(hex: 0xE1E7EF)
    static let slate = Color(hex: 0x4A5A70)
    static let ink = Color(hex: 0x14243A)
    static let go = Color(hex: 0x0E7C45)
    static let goSoft = Color(hex: 0xE4F5EB)
    static let stop = Color(hex: 0xB42318)
    static let stopSoft = Color(hex: 0xFDECEA)
    static let whatsApp = Color(hex: 0x0F8043)
    /// Le même orange, assez foncé pour du texte sur fond clair (l'orange du logo sur blanc est illisible au soleil).
    static let sunText = Color(hex: 0x9A4A00)
    static let blueSoft = Color(hex: 0xE8F0FB)
}

/// Couleurs des services.
enum ServiceColor {
    static let ride = Color(hex: 0x2F6FED)
    static let parcel = Color(hex: 0xE0640E)
    static let eat = Color(hex: 0xD9344E)
    static let rideSoft = Color(hex: 0xDFE9FF)
    static let parcelSoft = Color(hex: 0xFFE8D6)
    static let eatSoft = Color(hex: 0xFDE7EB)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

/// Outfit : titres, montants et boutons. Inter : textes. Embarquées (licence OFL), réduites aux caractères latins.
enum Fonts {
    static func register() {
        for name in ["Outfit-SemiBold", "Outfit-Bold", "Outfit-ExtraBold", "Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold"] {
            guard let url = Bundle.main.url(forResource: name, withExtension: "ttf") else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }
}

/// Tailles de texte, alignées sur l'application Android, qui suivent la taille de texte choisie dans les réglages.
enum Typo {
    static let code = Font.custom("Outfit-ExtraBold", size: 34, relativeTo: .largeTitle)
    static let headline = Font.custom("Outfit-Bold", size: 30, relativeTo: .largeTitle)
    static let headline2 = Font.custom("Outfit-Bold", size: 25, relativeTo: .title)
    static let screenTitle = Font.custom("Outfit-Bold", size: 22, relativeTo: .title2)
    static let title = Font.custom("Outfit-Bold", size: 21, relativeTo: .title2)
    static let titleSmall = Font.custom("Outfit-SemiBold", size: 18, relativeTo: .headline)
    static let titleTiny = Font.custom("Outfit-SemiBold", size: 16, relativeTo: .subheadline)
    static let button = Font.custom("Outfit-Bold", size: 18, relativeTo: .headline)
    static let body = Font.custom("Inter-Regular", size: 17, relativeTo: .body)
    static let bodyStrong = Font.custom("Inter-SemiBold", size: 17, relativeTo: .body)
    static let bodySmall = Font.custom("Inter-Regular", size: 15, relativeTo: .subheadline)
    static let bodySmallStrong = Font.custom("Inter-Medium", size: 15, relativeTo: .subheadline)
    static let note = Font.custom("Inter-Regular", size: 14, relativeTo: .footnote)
    static let label = Font.custom("Inter-SemiBold", size: 14, relativeTo: .footnote)
}

// ---- Composants ----

/// Grand bouton principal, pleine largeur : orange, texte bleu nuit (blanc sur les autres couleurs).
struct BigButton: View {
    var title: String
    var color: Color = Brand.sun
    var loading = false
    var enabled = true
    var action: () -> Void

    private var textColor: Color { color == Brand.sun ? Brand.navy : .white }

    var body: some View {
        Button(action: action) {
            ZStack {
                if loading { ProgressView().tint(textColor) } else { Text(title).font(Typo.button).multilineTextAlignment(.center) }
            }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 60)
            // Désactivé : gris franc, pour ne pas ressembler à un bouton orange un peu pâle.
            .foregroundStyle(enabled ? textColor : Brand.slate)
            .background(enabled ? color : Brand.line, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
        .disabled(!enabled || loading)
    }
}

/// Apparence d'une action secondaire : fond blanc et contour fin (boutons, partage, galerie).
struct SecondaryLabel: View {
    var title: String
    var icon: String? = nil
    var color: Color = Brand.navy

    var body: some View {
        HStack(spacing: 8) {
            if let icon { Image(systemName: icon).font(.system(size: 17, weight: .semibold)) }
            Text(title).font(Typo.titleSmall).multilineTextAlignment(.center)
        }
        .padding(.horizontal, 14).padding(.vertical, 10)
        .frame(maxWidth: .infinity, minHeight: 52)
        .foregroundStyle(color)
        .background(Color.white, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(color.opacity(0.3), lineWidth: 1.5))
    }
}

struct SecondaryButton: View {
    var title: String
    var icon: String? = nil
    var color: Color = Brand.navy
    var action: () -> Void

    var body: some View {
        Button(action: action) { SecondaryLabel(title: title, icon: icon, color: color) }
    }
}

/// Gros bouton rond avec son libellé dessous (Appeler).
struct RoundAction: View {
    var icon: String
    var label: String
    var color: Color
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: icon).font(.system(size: 24, weight: .semibold)).foregroundStyle(.white)
                    .frame(width: 60, height: 60).background(color, in: Circle())
                Text(label).font(Typo.label).foregroundStyle(Brand.ink)
            }
        }
        .accessibilityLabel(label)
    }
}

/// Carte à coins arrondis : fond blanc et bord fin (une ombre disparaît en plein soleil, un bord non).
struct Card<Content: View>: View {
    var color: Color = .white
    var spacing: CGFloat = 12
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) { content }
            .padding(18)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(color == .white ? Brand.line : .clear, lineWidth: 1))
    }
}

/// Icône dans un carré arrondi teinté : le repère visuel de chaque ligne et de chaque carte.
struct IconTile: View {
    var icon: String
    var tint: Color = Brand.navy
    var background: Color = Brand.blueSoft
    var size: CGFloat = 48

    var body: some View {
        Image(systemName: icon).font(.system(size: size * 0.42, weight: .semibold)).foregroundStyle(tint)
            .frame(width: size, height: size)
            .background(background, in: RoundedRectangle(cornerRadius: size * 0.32, style: .continuous))
            .accessibilityHidden(true)
    }
}

/// Un arrêt d'un trajet.
struct RouteStop {
    var label: String
    var address: String?
    var detail: String?
    var color: Color
}

/// Départ et arrivée reliés par un trait, comme sur une carte.
struct RouteLine: View {
    var stops: [RouteStop]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(stops.indices, id: \.self) { i in
                let s = stops[i], last = i == stops.count - 1
                HStack(alignment: .top, spacing: 12) {
                    VStack(spacing: 3) {
                        RoundedRectangle(cornerRadius: last && stops.count > 1 ? 2 : 5).fill(s.color).frame(width: 10, height: 10)
                            .frame(width: 16, height: 16).background(s.color.opacity(0.2), in: Circle())
                        if !last { Rectangle().fill(Brand.line).frame(width: 2).frame(maxHeight: .infinity) }
                    }
                    .padding(.top, 2)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(s.label).font(Typo.label).foregroundStyle(Brand.slate)
                        Text(s.address ?? "").font(Typo.titleSmall).foregroundStyle(Brand.ink)
                        if let d = s.detail, !d.isEmpty { Text(d).font(Typo.bodySmall).foregroundStyle(Brand.slate) }
                    }
                    .padding(.bottom, last ? 0 : 16)
                }
                .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

/// Trait fin entre deux parties d'une carte.
struct Separator: View {
    var body: some View { Rectangle().fill(Brand.line).frame(height: 1) }
}

/// Code à donner au livreur ou au chauffeur : une case par chiffre, lisible à bout de bras.
struct CodeCard: View {
    var title: String
    var code: String
    var text: String

    var body: some View {
        Card(color: Brand.navy, spacing: 14) {
            Text(title).font(Typo.titleSmall).foregroundStyle(.white)
            HStack(spacing: 10) {
                ForEach(Array(code.enumerated()), id: \.offset) { _, c in
                    Text(String(c)).font(Typo.code).foregroundStyle(.white)
                        .frame(maxWidth: .infinity, minHeight: 68)
                        .background(Brand.navy2, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(title) : \(code.map(String.init).joined(separator: " "))")
            Text(text).font(Typo.bodySmall).foregroundStyle(.white.opacity(0.85))
        }
    }
}

/// Chargement en cours.
struct Loading: View {
    var text = "Chargement…"
    var body: some View {
        HStack(spacing: 12) {
            ProgressView().tint(Brand.sun)
            Text(text).font(Typo.body).foregroundStyle(Brand.slate)
        }
        .padding(.vertical, 24).frame(maxWidth: .infinity)
    }
}

/// Rien à afficher : dire pourquoi, et quoi faire.
struct EmptyState<Action: View>: View {
    var icon: String
    var title: String
    var text: String
    var tint: Color = Brand.sunText
    var background: Color = Brand.sunSoft
    @ViewBuilder var action: Action

    var body: some View {
        VStack(spacing: 0) {
            IconTile(icon: icon, tint: tint, background: background, size: 88)
            Text(title).font(Typo.headline2).foregroundStyle(Brand.navy).multilineTextAlignment(.center).padding(.top, 20)
            Text(text).font(Typo.body).foregroundStyle(Brand.slate).multilineTextAlignment(.center).padding(.top, 8).padding(.bottom, 24)
            action
        }
        .padding(.vertical, 32).frame(maxWidth: .infinity)
    }
}

/// Initiale d'une personne dans un rond.
struct Avatar: View {
    var name: String?
    var body: some View {
        ZStack {
            if let c = name?.trimmingCharacters(in: .whitespaces).first {
                Text(String(c).uppercased()).font(Typo.screenTitle)
            } else {
                Image(systemName: "person.fill").font(.system(size: 22))
            }
        }
        .foregroundStyle(.white).frame(width: 56, height: 56).background(Brand.navy, in: Circle())
        .accessibilityHidden(true)
    }
}

/// Barre d'action du bas : toujours visible, séparée du contenu qui défile.
struct BottomBar<Content: View>: View {
    @ViewBuilder var content: Content
    var body: some View {
        VStack(spacing: 10) { content }
            .padding(.horizontal, 16).padding(.vertical, 14)
            .frame(maxWidth: .infinity)
            .background(Color.white)
            .overlay(alignment: .top) { Separator() }
    }
}

/// Message d'erreur ou d'information, refermable.
struct Banner: View {
    var text: String
    var error = true
    var onClose: (() -> Void)? = nil

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: error ? "exclamationmark.circle.fill" : "checkmark.circle.fill").font(.system(size: 20))
                .foregroundStyle(error ? Brand.stop : Brand.go)
            Text(text).font(Typo.bodySmallStrong).foregroundStyle(error ? Brand.stop : Brand.go).frame(maxWidth: .infinity, alignment: .leading)
            if let onClose {
                Button(action: onClose) { Image(systemName: "xmark").font(.system(size: 15, weight: .bold)).foregroundStyle(error ? Brand.stop : Brand.go)
                    .frame(width: 44, height: 44).contentShape(Rectangle()) }
                    .accessibilityLabel("Fermer")
            }
        }
        .padding(.leading, 14).padding(.trailing, onClose == nil ? 14 : 4).padding(.vertical, onClose == nil ? 14 : 6)
        .background(error ? Brand.stopSoft : Brand.goSoft, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

struct Pill: View {
    var text: String
    var background: Color
    var foreground: Color
    var dot = false

    var body: some View {
        HStack(spacing: 7) {
            if dot { Circle().fill(foreground).frame(width: 8, height: 8) }
            Text(text).font(Typo.label).lineLimit(1)
        }
        .padding(.horizontal, 12).padding(.vertical, 6)
        .foregroundStyle(foreground)
        .background(background, in: Capsule())
        .fixedSize()
    }
}

func statusColors(_ status: String) -> (Color, Color) {
    switch status {
    case "DELIVERED": return (Brand.goSoft, Brand.go)
    case "FAILED": return (Brand.stopSoft, Brand.stop)
    case "CANCELLED", "RETURNED": return (Brand.cloud, Brand.slate)
    case "CREATED": return (Brand.sunSoft, Brand.sunText)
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
        HStack(spacing: 12) {
            if let onBack {
                Button(action: onBack) {
                    Image(systemName: "chevron.left").font(.system(size: 18, weight: .semibold)).foregroundStyle(Brand.navy)
                        .frame(width: 46, height: 46).background(Color.white, in: Circle())
                        .overlay(Circle().strokeBorder(Brand.line, lineWidth: 1))
                }
                .accessibilityLabel("Retour")
            }
            Text(title).font(Typo.screenTitle).foregroundStyle(Brand.navy).lineLimit(1).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
        }
        .frame(minHeight: 46)
        .padding(.leading, onBack == nil ? 16 : 12).padding(.trailing, 16).padding(.vertical, 8)
        .background(Brand.cloud.ignoresSafeArea(edges: .top))
    }
}

/// Titre de section, avec une icône quand il ouvre une carte.
struct SectionTitle: View {
    var text: String
    var icon: String?
    var tint: Color
    init(_ text: String, icon: String? = nil, tint: Color = Brand.navy) { self.text = text; self.icon = icon; self.tint = tint }
    var body: some View {
        HStack(spacing: 10) {
            if let icon { Image(systemName: icon).font(.system(size: 18, weight: .semibold)).foregroundStyle(tint).frame(width: 24).accessibilityHidden(true) }
            Text(text).font(Typo.titleSmall).foregroundStyle(Brand.navy).accessibilityAddTraits(.isHeader)
        }
    }
}

/// Champ de saisie avec libellé, aide et erreur.
struct Field: View {
    var label: String
    @Binding var text: String
    var placeholder: String = ""
    var keyboard: UIKeyboardType = .default
    var error: String? = nil
    var hint: String? = nil
    @FocusState private var focused: Bool

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label).font(Typo.label).foregroundStyle(Brand.slate)
            TextField(label, text: $text, prompt: Text(placeholder).foregroundColor(Brand.slate.opacity(0.75)))
                .font(Typo.body)
                .keyboardType(keyboard)
                .focused($focused)
                .textContentType(keyboard == .phonePad ? .telephoneNumber : nil)
                .padding(.horizontal, 16).frame(minHeight: 54)
                // Toucher n'importe où dans le cadre ouvre le clavier.
                .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(Color.white).onTapGesture { focused = true })
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(error != nil ? Brand.stop : focused ? Brand.navy : Brand.line, lineWidth: focused || error != nil ? 2 : 1))
                .accessibilityLabel(label)
            if let below = error ?? hint {
                Text(below).font(Typo.note).foregroundStyle(error != nil ? Brand.stop : Brand.slate)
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
            Text(value).font(strong ? Typo.title : Typo.bodySmallStrong).foregroundStyle(Brand.navy).lineLimit(1).fixedSize()
        }
    }
}
