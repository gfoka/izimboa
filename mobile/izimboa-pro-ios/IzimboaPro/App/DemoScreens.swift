import Foundation

/// Écrans de démonstration, choisis par l'argument de lancement « -demoScreen <nom> ».
@MainActor
enum DemoScreens {
    static func model(_ name: String) -> AppModel {
        let server = DemoServer()
        server.offerDelay = 1.5
        var state = Courier.State()
        switch name {
        // Parcours complets, avec le serveur simulé.
        case "flow-delivery":
            server.offer = Demo.offer
            return .demo(server, frozen: false)
        case "flow-ride":
            server.driver = Demo.driver("APPROVED")
            server.rideOffer = Demo.rideOffer
            return .demo(server, frozen: false)
        case "flow-file":
            server.file = Demo.file("DRAFT", name: false, cni: "MISSING", selfie: "MISSING")
            return .demo(server, courier: false, frozen: false)
        case "flow-driver":
            return .demo(server, frozen: false)
        // Écrans fixes.
        case "login":
            return .demo(server, signedIn: false, frozen: true)
        case "file":
            let m = AppModel.demo(server, courier: false, frozen: true)
            m.file.file = Demo.file("DRAFT", selfie: "MISSING")
            return m
        case "driver":
            let m = AppModel.demo(server, frozen: true)
            m.driver.profile = Demo.driver("NONE")
            m.driver.documents = Demo.driverDocuments
            m.file.file = Demo.file("ACTIVE")
            m.showDriver = true
            return m
        case "online":
            state.online = true
            state.gpsAt = Date()
            state.sentAt = Date()
        case "offer": state.online = true; state.offer = Demo.offer
        case "pickup": state.online = true; state.delivery = Demo.delivery(.assigned)
        case "transit": state.online = true; state.delivery = Demo.delivery(.inTransit)
        case "failed": state.online = true; state.delivery = Demo.delivery(.failed)
        case "delivered": state.online = true; state.delivery = Demo.delivery(.delivered)
        case "rideOffer": state.online = true; state.rideOffer = Demo.rideOffer
        case "rideArrived": state.online = true; state.ride = Demo.ride("ARRIVED")
        case "rideOngoing": state.online = true; state.ride = Demo.ride("ONGOING")
        case "rideDone": state.online = true; state.ride = Demo.ride("COMPLETED")
        default: break
        }
        let m = AppModel.demo(server, frozen: true)
        m.file.file = Demo.file("ACTIVE")
        if name == "home" { m.driver.profile = Demo.driver("NONE") }
        m.courier.show(state)
        return m
    }
}
