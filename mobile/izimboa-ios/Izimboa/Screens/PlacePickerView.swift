import MapKit
import SwiftUI

/// Lieu choisi : coordonnées et libellé lisible (« Carrefour Kotto, Douala »).
struct Picked: Equatable {
    var at: LatLng
    var label: String
}

/**
 Choix d'un lieu : recherche d'un quartier ou d'un repère (décision 77), « Ma position », localisation collée
 depuis WhatsApp, puis ajustement en déplaçant la carte sous l'épingle.
 */
struct PlacePickerView: View {
    var title: String
    var initial: Picked?
    var pinColor: Color
    var onDone: (Picked) -> Void
    var onBack: () -> Void

    @EnvironmentObject var model: AppModel
    @State private var region: MKCoordinateRegion
    @State private var label: String
    @State private var query = ""
    @State private var results: [Place] = []
    @State private var message: String?
    @State private var busy = false
    @State private var location = OneShotLocation()
    @FocusState private var searching: Bool

    init(title: String, initial: Picked?, pinColor: Color, onDone: @escaping (Picked) -> Void, onBack: @escaping () -> Void) {
        self.title = title; self.initial = initial; self.pinColor = pinColor; self.onDone = onDone; self.onBack = onBack
        let span = initial != nil ? 0.006 : 0.06
        _region = State(initialValue: MKCoordinateRegion(center: (initial?.at ?? douala).coordinate,
                                                         span: MKCoordinateSpan(latitudeDelta: span, longitudeDelta: span)))
        _label = State(initialValue: initial?.label ?? "")
    }

    private var current: LatLng { LatLng(lat: region.center.latitude, lng: region.center.longitude) }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: title, onBack: onBack)
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass").foregroundStyle(Brand.slate)
                    TextField("Quartier, carrefour, commerce… ex. Carrefour Kotto", text: $query)
                        .font(Typo.bodySmall).submitLabel(.search).focused($searching)
                        .onSubmit { Task { await search(quick: false) } }
                }
                .padding(.horizontal, 16).frame(minHeight: 54)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(searching ? Brand.navy : Brand.line, lineWidth: searching ? 2 : 1))
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        Chip(text: "Ma position", icon: "location.fill") { Task { await useMyPosition() } }
                        Chip(text: "Coller une localisation", icon: "doc.on.clipboard") { Task { await paste() } }
                    }
                }
                if let message { Text(message).font(Typo.bodySmall).foregroundStyle(Brand.stop) }
            }
            .padding(.horizontal, 16).padding(.bottom, 12)

            ZStack(alignment: .top) {
                Map(coordinateRegion: $region)
                // Épingle fixe au centre : on déplace la carte dessous.
                Image(systemName: "mappin.circle.fill").font(.system(size: 44)).foregroundStyle(pinColor, .white)
                    .shadow(radius: 2).offset(y: -22).frame(maxWidth: .infinity, maxHeight: .infinity).allowsHitTesting(false)
                if !results.isEmpty {
                    VStack(spacing: 0) {
                        ForEach(results) { p in
                            Button { goTo(LatLng(lat: p.lat, lng: p.lng), placeLabel(p)) } label: {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(p.name).font(Typo.titleSmall).foregroundStyle(Brand.ink).lineLimit(1)
                                    if !p.detail.isEmpty { Text(p.detail).font(Typo.bodySmall).foregroundStyle(Brand.slate).lineLimit(1) }
                                }
                                .frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 16).padding(.vertical, 10)
                            }
                            Divider()
                        }
                    }
                    .background(Color.white, in: RoundedRectangle(cornerRadius: 16)).shadow(radius: 6).padding(12)
                }
            }

            BottomBar {
                Text(label.isEmpty ? "Cherchez le lieu ou déplacez la carte pour placer l'épingle." : "\(label) · glissez la carte pour ajuster")
                    .font(Typo.bodySmall).foregroundStyle(Brand.slate).lineLimit(2).frame(maxWidth: .infinity, alignment: .leading)
                BigButton(title: "Valider ce lieu", loading: busy) { onDone(Picked(at: current, label: label.isEmpty ? "Point sur la carte" : label)) }
            }
        }
        .background(Brand.cloud)
        .task(id: query) {
            // Suggestions pendant la saisie (index local des quartiers et repères), la dernière frappe l'emporte.
            let q = query.trimmingCharacters(in: .whitespaces)
            if q.count < 2 || q == label { results = []; return }
            try? await Task.sleep(nanoseconds: 250_000_000)
            if Task.isCancelled { return }
            await search(quick: true)
        }
    }

    private func goTo(_ at: LatLng, _ name: String) {
        region = MKCoordinateRegion(center: at.coordinate, span: MKCoordinateSpan(latitudeDelta: 0.006, longitudeDelta: 0.006))
        label = name; results = []; query = name; searching = false
    }

    private func search(quick: Bool) async {
        let q = query.trimmingCharacters(in: .whitespaces)
        guard q.count >= 2 else { return }
        message = nil
        if !quick { busy = true }
        do {
            results = try await model.service.places(q, near: current, quick: quick)
            if results.isEmpty && !quick { message = "Aucun lieu trouvé. Essayez un autre nom, ou déplacez la carte." }
        } catch let e as ApiError {
            if !quick { message = e.message }
        } catch {}
        busy = false
    }

    private func useMyPosition() async {
        message = nil; busy = true
        let at = await location.current()
        busy = false
        if let at { goTo(at, "Ma position") } else { message = "Position introuvable. Autorisez la localisation dans les Réglages, ou cherchez le lieu." }
    }

    private func paste() async {
        guard let text = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty else {
            message = "Copiez d'abord la localisation envoyée sur WhatsApp (lien Google Maps), puis touchez « Coller »."
            return
        }
        busy = true
        do { goTo(try await model.service.resolveLocation(text), "Localisation partagée") } catch let e as ApiError { message = e.message } catch {}
        busy = false
    }
}

private struct Chip: View {
    var text: String
    var icon: String
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            Label(text, systemImage: icon).font(Typo.label).foregroundStyle(Brand.navy)
                .padding(.horizontal, 14).frame(minHeight: 44).background(Color.white, in: Capsule())
                .overlay(Capsule().strokeBorder(Brand.line, lineWidth: 1))
        }
    }
}
