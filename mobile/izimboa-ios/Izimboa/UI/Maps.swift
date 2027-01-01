import CoreLocation
import MapKit
import SwiftUI

let douala = LatLng(lat: 4.0511, lng: 9.7679)

extension LatLng {
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}

/// Point affiché sur la carte de suivi.
struct MapPin: Identifiable {
    var id: String
    var at: LatLng
    var color: Color
    var label: String
}

/// Carte de suivi : ramassage, livraison et livreur en direct, cadrés ensemble.
struct TrackingMap: View {
    var pins: [MapPin]

    var body: some View {
        Map(coordinateRegion: .constant(region), interactionModes: [.pan, .zoom], annotationItems: pins) { pin in
            MapAnnotation(coordinate: pin.at.coordinate) {
                // Le point est exactement sur le lieu. Livreur ou chauffeur : libellé au-dessus, pour rester lisible près du départ.
                let moving = pin.id == "c"
                Circle().fill(pin.color).frame(width: 18, height: 18).overlay(Circle().stroke(.white, lineWidth: 3))
                    .overlay(alignment: moving ? .bottom : .top) {
                        Text(pin.label).font(Typo.label).foregroundStyle(Brand.ink)
                            .padding(.horizontal, 6).padding(.vertical, 2).background(.white.opacity(0.9), in: Capsule())
                            .fixedSize().offset(y: moving ? -23 : 23)
                    }
            }
        }
    }

    private var region: MKCoordinateRegion {
        let lats = pins.map(\.at.lat), lngs = pins.map(\.at.lng)
        guard let minLat = lats.min(), let maxLat = lats.max(), let minLng = lngs.min(), let maxLng = lngs.max() else {
            return MKCoordinateRegion(center: douala.coordinate, span: MKCoordinateSpan(latitudeDelta: 0.08, longitudeDelta: 0.08))
        }
        return MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: (minLat + maxLat) / 2, longitude: (minLng + maxLng) / 2),
            span: MKCoordinateSpan(latitudeDelta: max(0.01, (maxLat - minLat) * 1.6), longitudeDelta: max(0.01, (maxLng - minLng) * 1.6)))
    }
}

/// Position actuelle, une seule fois, avec la demande d'autorisation si besoin.
@MainActor
final class OneShotLocation: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var continuation: CheckedContinuation<LatLng?, Never>?

    func current() async -> LatLng? {
        guard CLLocationManager.locationServicesEnabled() else { return nil }
        return await withCheckedContinuation { cont in
            continuation = cont
            manager.delegate = self
            manager.desiredAccuracy = kCLLocationAccuracyBest
            switch manager.authorizationStatus {
            case .notDetermined: manager.requestWhenInUseAuthorization()
            case .authorizedAlways, .authorizedWhenInUse: manager.requestLocation()
            default: finish(nil)
            }
        }
    }

    private func finish(_ value: LatLng?) {
        continuation?.resume(returning: value)
        continuation = nil
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            switch status {
            case .authorizedAlways, .authorizedWhenInUse: self.manager.requestLocation()
            case .notDetermined: break
            default: self.finish(nil)
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let at = locations.last.map { LatLng(lat: $0.coordinate.latitude, lng: $0.coordinate.longitude) }
        Task { @MainActor in self.finish(at) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in self.finish(nil) }
    }
}
