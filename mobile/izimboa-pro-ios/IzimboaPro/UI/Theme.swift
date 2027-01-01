import SwiftUI

/// Couleurs Izimboa, contrastes forts pour la lecture en plein soleil (les mêmes que sur Android).
enum Brand {
    static let navy = Color(hex: 0x0B2545)
    /// Cartes posées sur le bleu nuit.
    static let navy2 = Color(hex: 0x16365F)
    /// Fonds et icônes ; jamais de texte orange sur blanc (illisible au soleil).
    static let sun = Color(hex: 0xF28C28)
    static let sunSoft = Color(hex: 0xFFF1E0)
    /// Le même orange, assez foncé pour du texte sur fond clair.
    static let sunText = Color(hex: 0x9A4A00)
    static let cloud = Color(hex: 0xF4F6F9)
    static let line = Color(hex: 0xE1E7EF)
    static let slate = Color(hex: 0x4A5A70)
    static let ink = Color(hex: 0x14243A)
    static let go = Color(hex: 0x0E7C45)
    /// Le même vert, plus lumineux sur le bleu nuit.
    static let goOnDark = Color(hex: 0x14944F)
    static let goSoft = Color(hex: 0xE4F5EB)
    static let stop = Color(hex: 0xB42318)
    static let stopSoft = Color(hex: 0xFDECEA)
    static let stopOnDark = Color(hex: 0xFF7A6B)
    static let whatsApp = Color(hex: 0x0F8043)
    static let blueSoft = Color(hex: 0xE8F0FB)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

/// Outfit : titres, montants et boutons. Inter : textes.
enum Typo {
    static let displayLarge = Font.custom("Outfit-ExtraBold", size: 58)
    static let display = Font.custom("Outfit-ExtraBold", size: 38)
    static let displaySmall = Font.custom("Outfit-ExtraBold", size: 34)
    static let headline = Font.custom("Outfit-Bold", size: 30)
    static let headline2 = Font.custom("Outfit-Bold", size: 25)
    static let title = Font.custom("Outfit-Bold", size: 21)
    static let titleMedium = Font.custom("Outfit-SemiBold", size: 18)
    static let button = Font.custom("Outfit-Bold", size: 20)
    static let body = Font.custom("Inter-Regular", size: 17)
    static let bodyMedium = Font.custom("Inter-Regular", size: 16)
    static let bodySmall = Font.custom("Inter-Regular", size: 14)
    static let banner = Font.custom("Inter-Medium", size: 16)
    static let label = Font.custom("Inter-SemiBold", size: 14)
}

extension View {
    /// Heure, réseau et batterie lisibles : en clair sur fond foncé, en foncé sur fond clair.
    func statusBar(onDark: Bool) -> some View { preferredColorScheme(onDark ? .dark : .light) }
}

/// Icône du système, ou la moto dessinée (iOS 16 n'en a pas).
struct Icon: View {
    static let moto = "moto"
    var name: String
    var size: CGFloat

    init(_ name: String, _ size: CGFloat) { self.name = name; self.size = size }

    var body: some View {
        Group {
            if name == Self.moto { Image("Moto").resizable().scaledToFit().frame(width: size * 1.3, height: size * 1.3) }
            else { Image(systemName: name).font(.system(size: size, weight: .semibold)) }
        }
        .accessibilityHidden(true)
    }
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

    // Désactivé : gris franc, pour ne pas ressembler à un bouton orange un peu pâle. En attente : la couleur reste.
    private var lit: Bool { enabled || loading }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                if loading { ProgressView().controlSize(.large).tint(textColor) } else {
                    if let icon { Icon(icon, 24) }
                    Text(title).font(Typo.button).multilineTextAlignment(.center)
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 72)
            .foregroundStyle(lit ? textColor : Brand.slate)
            .background(lit ? color : Brand.line, in: RoundedRectangle(cornerRadius: 20))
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

/// Action secondaire : contour fin, ou fond transparent sur le bleu nuit.
struct SecondaryButton: View {
    var title: String
    var icon: String? = nil
    var color: Color = Brand.navy
    var minHeight: CGFloat = 60
    var enabled = true
    var action: () -> Void

    var body: some View {
        let onDark = color == .white
        let shape = RoundedRectangle(cornerRadius: 18)
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon { Icon(icon, 18) }
                Text(title).font(Typo.titleMedium).multilineTextAlignment(.center)
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: minHeight)
            .foregroundStyle(color.opacity(enabled ? 1 : 0.5))
            .background(onDark ? Color.clear : Color.white, in: shape)
            .overlay(shape.strokeBorder(color.opacity(onDark ? 0.35 : enabled ? 0.3 : 0.15), lineWidth: 1.5))
            .contentShape(shape)
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
    }
}

/// Gros bouton rond avec libellé dessous (Appeler, WhatsApp, Itinéraire).
struct RoundAction: View {
    var icon: String
    var label: String
    var color: Color
    var iconColor: Color = .white
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                Icon(icon, 26).foregroundStyle(iconColor).frame(width: 68, height: 68).background(color, in: Circle())
                Text(label).font(Typo.label).foregroundStyle(Brand.ink)
            }
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(PressStyle())
        .accessibilityLabel(label)
    }
}

/// Carte : fond blanc et bord fin (une ombre disparaît en plein soleil, un bord non).
struct Card<Content: View>: View {
    var color: Color = .white
    var spacing: CGFloat = 10
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: spacing) { content }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(color, in: RoundedRectangle(cornerRadius: 24))
            .overlay { if color == .white { RoundedRectangle(cornerRadius: 24).strokeBorder(Brand.line, lineWidth: 1) } }
    }
}

struct Pill: View {
    var text: String
    var background: Color = Brand.sun
    var color: Color = Brand.navy
    var dot = false

    var body: some View {
        HStack(spacing: 7) {
            if dot { Circle().fill(color).frame(width: 8, height: 8) }
            Text(text).font(Typo.label).lineLimit(1)
        }
        .foregroundStyle(color).padding(.horizontal, 12).padding(.vertical, 6).background(background, in: Capsule())
    }
}

/// Icône dans un carré arrondi teinté : le repère visuel de chaque ligne et de chaque carte.
struct IconTile: View {
    var icon: String
    var tint: Color = Brand.navy
    var background: Color = Brand.blueSoft
    var size: CGFloat = 48

    var body: some View {
        Icon(icon, size * 0.44).foregroundStyle(tint).frame(width: size, height: size)
            .background(background, in: RoundedRectangle(cornerRadius: size * 0.32))
    }
}

/// Une ligne à toucher : icône, titre, détail, et un signe au bout.
struct RowCard: View {
    var icon: String
    var tint: Color = Brand.navy
    var tile: Color = Brand.blueSoft
    var title: String
    var detail: String? = nil
    var detailColor: Color = Brand.slate
    var color: Color = .white
    var done = false
    var enabled = true
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Card(color: color) {
                HStack(spacing: 14) {
                    IconTile(icon: icon, tint: tint, background: tile)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title).font(Typo.titleMedium).foregroundStyle(Brand.navy)
                        if let detail { Text(detail).font(Typo.bodyMedium).foregroundStyle(detailColor) }
                    }
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if done { Icon("checkmark.circle.fill", 24).foregroundStyle(Brand.go) }
                    else { Icon("chevron.right", 17).foregroundStyle(Brand.slate) }
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled)
    }
}

/// Icône, titre et texte, sans action.
struct IconRow: View {
    var icon: String
    var tint: Color = Brand.navy
    var tile: Color = Brand.blueSoft
    var title: String
    var text: String

    var body: some View {
        HStack(spacing: 14) {
            IconTile(icon: icon, tint: tint, background: tile)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(Typo.titleMedium).foregroundStyle(Brand.navy)
                Text(text).font(Typo.bodyMedium).foregroundStyle(Brand.slate)
            }
            Spacer(minLength: 0)
        }
        .accessibilityElement(children: .combine)
    }
}

/// Renseignement utile : « Le colis », « Ensuite, livraison à »…
struct InfoCard: View {
    var icon: String
    var label: String
    var text: String

    var body: some View {
        Card {
            HStack(spacing: 14) {
                IconTile(icon: icon, size: 44)
                VStack(alignment: .leading, spacing: 2) {
                    Text(label).font(Typo.label).foregroundStyle(Brand.slate)
                    Text(text).font(Typo.body).foregroundStyle(Brand.ink)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }
}

struct RouteStop { var label: String; var address: String; var detail: String?; var color: Color }

/// Départ et arrivée reliés par un trait, comme sur une carte (sur fond bleu nuit).
struct RouteLine: View {
    var stops: [RouteStop]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(stops.indices, id: \.self) { i in
                let s = stops[i], last = i == stops.count - 1
                HStack(alignment: .top, spacing: 12) {
                    VStack(spacing: 3) {
                        RoundedRectangle(cornerRadius: last ? 2 : 5).fill(s.color).frame(width: 10, height: 10)
                            .frame(width: 16, height: 16).background(s.color.opacity(0.35), in: Circle())
                        if !last { Rectangle().fill(.white.opacity(0.25)).frame(width: 2).frame(maxHeight: .infinity) }
                    }
                    .frame(width: 18).padding(.top, 2)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(s.label).font(Typo.label).foregroundStyle(.white.opacity(0.75))
                        Text(s.address).font(Typo.titleMedium).foregroundStyle(.white)
                        if let d = s.detail, !d.isBlank { Text(d).font(Typo.bodyMedium).foregroundStyle(.white.opacity(0.75)) }
                    }
                    .padding(.bottom, last ? 0 : 16)
                }
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityElement(children: .combine)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Bandeau d'information ou d'erreur, bien visible.
struct Banner: View {
    var text: String
    var error = true
    var onClose: (() -> Void)? = nil

    var body: some View {
        HStack(spacing: 12) {
            Icon(error ? "exclamationmark.circle.fill" : "checkmark.circle.fill", 21)
            Text(text).font(Typo.banner).multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 14)
            if let onClose {
                Button(action: onClose) { Icon("xmark", 16).frame(width: 44, height: 44).contentShape(Rectangle()) }.accessibilityLabel("Fermer")
            }
        }
        .foregroundStyle(error ? Brand.stop : Brand.go)
        .padding(.leading, 14).padding(.trailing, onClose == nil ? 14 : 4)
        .background(error ? Brand.stopSoft : Brand.goSoft, in: RoundedRectangle(cornerRadius: 18))
    }
}

/// Argent liquide à prendre au client : toujours la même carte, pour la reconnaître d'un coup d'œil.
struct CashCard: View {
    var label: String
    var amount: Int64
    var detail: String? = nil

    var body: some View {
        HStack(spacing: 16) {
            IconTile(icon: "banknote.fill", background: Brand.sun, size: 52)
            VStack(alignment: .leading, spacing: 0) {
                Text(label).font(Typo.label).foregroundStyle(Brand.sunText)
                Text(fcfa(amount)).font(Typo.headline).foregroundStyle(Brand.navy).lineLimit(1).minimumScaleFactor(0.7)
                if let detail { Text(detail).font(Typo.bodyMedium).foregroundStyle(Brand.slate) }
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 20).padding(.vertical, 16)
        .background(Brand.sunSoft, in: RoundedRectangle(cornerRadius: 24))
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
            Text(label).font(Typo.label).foregroundStyle(Brand.slate).accessibilityHidden(true)
            TextField("", text: $text)
                .font(Typo.titleMedium).foregroundStyle(Brand.ink)
                .keyboardType(keyboard)
                .textInputAutocapitalization(caps)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .accessibilityLabel(label)
                .padding(.horizontal, 16).frame(minHeight: 60)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 18))
                .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(Brand.line, lineWidth: 1.5))
                .onChange(of: text) { if $0.count > limit { text = String($0.prefix(limit)) } }
        }
    }
}

/// Retour et titre, sur fond clair.
struct BackTitle: View {
    var title: String
    var onBack: (() -> Void)?

    var body: some View {
        HStack(spacing: 0) {
            if let onBack {
                Button(action: onBack) { Icon("arrow.left", 22).frame(width: 56, height: 56).contentShape(Rectangle()) }
                    .accessibilityLabel("Retour")
            }
            Text(title).font(Typo.headline2).lineLimit(2).minimumScaleFactor(0.8)
                .frame(minHeight: 56).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
        }
        .foregroundStyle(Brand.navy)
        .padding(.leading, onBack == nil ? 20 : 6).padding(.trailing, 20).padding(.vertical, 4)
    }
}

/// Barre d'action du bas : toujours visible, séparée du contenu qui défile.
struct BottomBar<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        VStack(spacing: 10) { content }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 16).padding(.vertical, 14)
            .background(Color.white.ignoresSafeArea(edges: .bottom))
            .overlay(alignment: .top) { Rectangle().fill(Brand.line).frame(height: 1) }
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
            BackTitle(title: title, onBack: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 12) { content }.padding(.horizontal, 16).padding(.top, 4).padding(.bottom, 16)
            }
            .scrollDismissesKeyboard(.interactively)
            BottomBar { bottom }
        }
        .background(Brand.cloud.ignoresSafeArea())
        .statusBar(onDark: false)
    }
}

/// Contenu centré quand il tient à l'écran, qui défile sinon.
struct CenteredScroll<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        GeometryReader { g in
            ScrollView {
                VStack(spacing: 0) { content }.frame(maxWidth: .infinity, minHeight: g.size.height)
            }
            .scrollBounceIfNeeded()
        }
    }
}

private extension View {
    @ViewBuilder func scrollBounceIfNeeded() -> some View {
        if #available(iOS 16.4, *) { scrollBounceBehavior(.basedOnSize) } else { self }
    }
}

/// Fin d'une livraison ou d'un trajet : le résultat en grand, puis l'argent, comme sur un reçu.
struct ResultScreen: View {
    var ok: Bool
    var title: String
    var lines: [(label: String, amount: Int64)] = []
    var note: String? = nil
    var onClose: () -> Void

    var body: some View {
        let color = ok ? Brand.go : Brand.navy
        VStack(spacing: 16) {
            CenteredScroll {
                Icon(ok ? "checkmark" : "arrow.uturn.backward", 54).foregroundStyle(color)
                    .frame(width: 112, height: 112).background(.white, in: Circle())
                    .padding(18).background(.white.opacity(0.16), in: Circle())
                Text(title).font(Typo.display).foregroundStyle(.white).multilineTextAlignment(.center).padding(.top, 22)
                if !lines.isEmpty || note != nil {
                    Card(spacing: 14) {
                        ForEach(lines.indices, id: \.self) { i in
                            if i > 0 { Rectangle().fill(Brand.line).frame(height: 1) }
                            VStack(alignment: .leading, spacing: 0) {
                                Text(lines[i].label).font(Typo.body).foregroundStyle(Brand.slate)
                                Text(fcfa(lines[i].amount)).font(Typo.headline).foregroundStyle(Brand.navy)
                            }
                            .accessibilityElement(children: .combine)
                        }
                        if let note { Text(note).font(Typo.bodyMedium).foregroundStyle(Brand.ink) }
                    }
                    .padding(.top, 26)
                }
            }
            BigButton(title: "Terminer", color: .white, textColor: color, action: onClose)
        }
        .padding(20)
        .background(color.ignoresSafeArea())
        .statusBar(onDark: true)
    }
}

/// Écran « Que se passe-t-il ? » et ses choix en un appui.
struct ProblemPage<Content: View>: View {
    var onBack: () -> Void
    @ViewBuilder var content: Content

    var body: some View {
        VStack(spacing: 0) {
            BackTitle(title: "Que se passe-t-il ?", onBack: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 10) { content }.padding(.horizontal, 16).padding(.bottom, 16)
            }
        }
        .background(Brand.cloud.ignoresSafeArea())
        .statusBar(onDark: false)
    }
}

struct ReasonRow: View {
    var icon: String
    var text: String
    var enabled: Bool
    var action: () -> Void
    var body: some View { RowCard(icon: icon, tint: Brand.stop, tile: Brand.stopSoft, title: text, enabled: enabled, action: action) }
}

struct ProblemLink: View {
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) { Icon("exclamationmark.triangle.fill", 18); Text("Signaler un problème").font(Typo.titleMedium) }
                .foregroundStyle(Brand.stop).frame(maxWidth: .infinity, minHeight: 52).contentShape(Rectangle())
        }
        .buttonStyle(PressStyle())
    }
}
