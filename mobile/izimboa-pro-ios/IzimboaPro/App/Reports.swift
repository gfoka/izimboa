import CoreLocation
import Foundation
import MetricKit
import UIKit

/**
 Rapports techniques envoyés au serveur, comme sur Android : au démarrage (modèle, version, réglage de la localisation)
 et après un plantage (iOS nous remet la trace au lancement suivant). Aucune donnée personnelle.
 */
@MainActor
final class Reports: NSObject, MXMetricManagerSubscriber {
    private let api: ProService

    init(_ api: ProService) {
        self.api = api
        super.init()
        MXMetricManager.shared.add(self)
        let status = CLLocationManager().authorizationStatus
        let allowed = status == .authorizedWhenInUse || status == .authorizedAlways
        Task { try? await api.report(Self.report("START", locationEnabled: allowed)) }
    }

    nonisolated func didReceive(_ payloads: [MXDiagnosticPayload]) {
        let traces = payloads.flatMap { $0.crashDiagnostics ?? [] }.map { String(decoding: $0.jsonRepresentation(), as: UTF8.self) }
        Task { @MainActor in for t in traces { try? await api.report(Self.report("CRASH", stack: String(t.prefix(15_000)))) } }
    }

    private static func report(_ kind: String, locationEnabled: Bool? = nil, stack: String? = nil) -> Report {
        var info = utsname()
        uname(&info)
        let model = withUnsafeBytes(of: &info.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
        return Report(kind: kind, version: "\(Config.version).\(Config.build)", device: "Apple \(model), iOS \(UIDevice.current.systemVersion)",
                      locationEnabled: locationEnabled, stack: stack)
    }
}
