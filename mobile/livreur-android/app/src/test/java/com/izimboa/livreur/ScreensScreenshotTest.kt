package com.izimboa.livreur

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.izimboa.livreur.data.Delivery
import com.izimboa.livreur.data.MyFile
import com.izimboa.livreur.data.Offer
import com.izimboa.livreur.data.OfferDelivery
import com.izimboa.livreur.data.Pricing
import com.izimboa.livreur.data.Stop
import com.izimboa.livreur.data.DocPage
import com.izimboa.livreur.data.DocRequirement
import com.izimboa.livreur.data.DocType
import com.izimboa.livreur.data.DriverProfile
import com.izimboa.livreur.data.Ride
import com.izimboa.livreur.data.RideOffer
import com.izimboa.livreur.data.RidePlace
import com.izimboa.livreur.ui.AccountDialogs
import com.izimboa.livreur.ui.AccountStep
import com.izimboa.livreur.ui.DriverActions
import com.izimboa.livreur.ui.DriverFileScreen
import com.izimboa.livreur.ui.DriverReminder
import com.izimboa.livreur.ui.RideActions
import com.izimboa.livreur.ui.RideOfferScreen
import com.izimboa.livreur.ui.RideScreen
import com.izimboa.livreur.domain.Status
import com.izimboa.livreur.ui.DeliveryScreen
import com.izimboa.livreur.ui.NotCourierScreen
import com.izimboa.livreur.ui.CourierFileScreen
import com.izimboa.livreur.ui.DocumentStep
import com.izimboa.livreur.ui.FileActions
import com.izimboa.livreur.ui.FileReminder
import com.izimboa.livreur.ui.GpsStatus
import com.izimboa.livreur.ui.HomeScreen
import com.izimboa.livreur.ui.IzimboaTheme
import com.izimboa.livreur.ui.LoginScreen
import com.izimboa.livreur.ui.OfferScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rendu des écrans principaux (téléphone 6,5"), pour relire l'interface sans appareil. Images dans build/screens/. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class ScreensScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent { IzimboaTheme(content) }
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private val delivery = Delivery(
        id = "d1", reference = "IZ-7K3P9Q", status = Status.ASSIGNED,
        pickup = Stop(4.0511, 9.7679, "Rue Joss, Akwa", "Face à la pharmacie du Port"), pickupPhone = "+237699000001",
        dropoff = Stop(4.088, 9.75, "Bonamoussadi, carrefour Kotto", "Derrière la boulangerie, portail bleu"),
        recipientName = "Awa Ngo", recipientPhone = "+237677123456", packageDescription = "Une paire de chaussures",
        express = true, distanceKm = 6.2, pricing = Pricing(15000, 2225, "DEDUCTED_FROM_COD"),
    )

    @Test fun connexion() = shot("1-connexion") { LoginScreen(onLogin = {}, message = null) }
    @Test fun nonActive() = shot("1b-non-active") { NotCourierScreen(name = null, onAccount = {}, onRetry = {}, phone = "+237699123456") }
    @Test fun horsLigne() = shot("2-hors-ligne") { HomeScreen("Jean", false, false, null, {}, {}, {}) }
    @Test fun enLigne() = shot("3-en-ligne") { HomeScreen("Jean", true, false, null, {}, {}, {}, gps = position()) }

    @Test fun compte() = dialog("23-compte", AccountStep.MENU)
    @Test fun supprimerCompte() = dialog("24-supprimer-compte", AccountStep.CONFIRM)
    private fun dialog(name: String, step: AccountStep) {
        compose.setContent { IzimboaTheme { AccountDialogs(step, "Jean · +237699123456", null, {}, {}, {}, {}, {}) } }
        compose.onNode(isDialog()).captureRoboImage("build/screens/$name.png")
    }

    private fun position() = System.currentTimeMillis().let { GpsStatus(true, it - 4000, it - 6000, null) }

    @Test fun course() = shot("4-course-proposee") {
        OfferScreen(
            Offer("o1", 24, 450, 975, OfferDelivery("d1", "IZ-7K3P9Q", true, 4.05, 9.76, "Rue Joss, Akwa",
                "Face à la pharmacie du Port", "Bonamoussadi, carrefour Kotto", "Derrière la boulangerie", 6200, 1500, 15000)),
            receivedAt = System.currentTimeMillis(), busy = false, onAccept = {}, onDecline = {}, onExpired = {},
        )
    }

    @Test fun ramassage() = shot("5-ramassage") { DeliveryScreen(delivery, false, null, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun enRoute() = shot("6-en-route") { DeliveryScreen(delivery.copy(status = Status.IN_TRANSIT), false, null, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun livree() = shot("7-livree") { DeliveryScreen(delivery.copy(status = Status.DELIVERED), false, null, {}, {}, {}, {}, {}, {}, {}, {}) }

    // Passagers (décision 83)
    private val ride = Ride(
        id = "r1", reference = "CO-7K3P9Q", category = "CAR", status = "ACCEPTED", pickup = RidePlace(4.0511, 9.7679, "Rue Joss, Akwa"),
        dropoff = RidePlace(4.088, 9.75, "Bonamoussadi, carrefour Kotto"), note = "Devant la pharmacie du Port", distanceMeters = 6200,
        priceXaf = 2000, driverEarningXaf = 1600, clientName = "Awa Ngo", clientPhone = "+237677123456",
    )
    private val rideActions = RideActions({}, {}, {}, {}, {}, {})
    private fun doc(code: String, name: String, state: String) =
        DocRequirement(DocType(1, code, name, null, true, "REQUIRED", true, listOf(DocPage(1, "Recto", "BACK"))), null, state)
    private val documents = listOf(
        doc("COURSE_PERMIS", "Permis de conduire", "OK"), doc("COURSE_CARTE_GRISE", "Carte grise", "OK"),
        doc("COURSE_ASSURANCE", "Assurance du véhicule", "MISSING"), doc("COURSE_VEHICULE", "Photos du véhicule", "MISSING"),
    )
    private fun profile(status: String) = DriverProfile(true, status, null, "CAR", "Toyota Corolla", "Jaune", "CE 123 AB", status == "APPROVED", status == "APPROVED")

    @Test fun passagerPropose() = shot("8-passager-propose") {
        RideOfferScreen(RideOffer("o1", 24, 450, "CO-7K3P9Q", "CAR", ride.pickup, ride.dropoff, ride.note, 6200, 2000, 1600),
            System.currentTimeMillis(), false, {}, {}, {})
    }
    @Test fun versLeClient() = shot("9-vers-le-client") { RideScreen(ride, false, null, rideActions) }
    @Test fun clientAttendu() = shot("9b-client-attendu") { RideScreen(ride.copy(status = "ARRIVED"), false, null, rideActions) }
    @Test fun trajetEnCours() = shot("10-trajet-en-cours") { RideScreen(ride.copy(status = "ONGOING"), false, null, rideActions) }
    @Test fun trajetTermine() = shot("11-trajet-termine") { RideScreen(ride.copy(status = "COMPLETED"), false, null, rideActions) }
    @Test fun dossierChauffeur() = shot("12-dossier-chauffeur") {
        DriverFileScreen(profile("NONE"), documents, true, false, null, DriverActions({ _, _, _, _ -> true }, { true }, {}), {}, {})
    }
    @Test fun inviteChauffeur() = shot("2b-hors-ligne-chauffeur") {
        HomeScreen("Jean", false, false, null, {}, {}, {}, reminder = { DriverReminder(profile("NONE")) {} })
    }

    // Dossier du livreur
    private val file = MyFile("DRAFT", firstName = "Jean", lastName = "Mbarga", documents = listOf(doc("CNI", "Carte d'identité", "MISSING")),
        complete = false, canWork = false)
    private val fileActions = FileActions({ _, _, _, _ -> true }, { _, _, _, _ -> true }, { true }, {}, {}, {})
    @Test fun dossier() = shot("13-dossier") { CourierFileScreen(file, false, null, fileActions, null) }
    @Test fun dossierEnvoye() = shot("14-dossier-envoye") { CourierFileScreen(file.copy(status = "PENDING"), false, null, fileActions, null) }
    private val countries = listOf(com.izimboa.livreur.data.Country("CM", "Cameroun"), com.izimboa.livreur.data.Country("GA", "Gabon"))
    @Test fun identite() = shot("25-identite") {
        CourierFileScreen(file.copy(firstName = null, lastName = null, countries = countries.take(1)), false, null, fileActions, null)
    }
    @Test fun choixDuPays() {
        compose.setContent { IzimboaTheme { CourierFileScreen(file.copy(firstName = null, lastName = null, countries = countries), false, null, fileActions, null) } }
        compose.onNodeWithText("Choisir votre pays").performClick()
        compose.onNode(androidx.compose.ui.test.isDialog()).captureRoboImage("build/screens/25-pays.png")
        compose.onNodeWithText("Gabon", substring = true).performClick()
        compose.onNodeWithText("Choisir votre pays").assertDoesNotExist()
        compose.onNodeWithText("Gabon", substring = true).assertExists()
    }
    @Test fun document() = shot("15-document") { DocumentStep(documents[0], false, null, {}, {}, { _, _, _ -> }) }

    // Écrans ouverts par un appui
    @Test fun codeClient() = tap("16-code", "Arrivé : saisir le code") { DeliveryScreen(delivery.copy(status = Status.IN_TRANSIT), false, null, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun probleme() = tap("17-probleme", "Signaler un problème") { DeliveryScreen(delivery.copy(status = Status.IN_TRANSIT), false, null, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun clientAbsent() = tap("18-client-absent", "Signaler un problème") { RideScreen(ride.copy(status = "ARRIVED"), false, null, rideActions) }
    @Test fun vehicule() = tap("19-vehicule", "Votre véhicule") {
        DriverFileScreen(profile("NONE"), documents, true, false, null, DriverActions({ _, _, _, _ -> true }, { true }, {}), {}, {})
    }

    // Petit téléphone (5 pouces) avec un texte agrandi dans les réglages : tout doit rester lisible et accessible.
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitEnLigne() = shot("20-petit-en-ligne") { HomeScreen("Jean", true, false, null, {}, {}, {}, gps = position()) }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitHorsLigne() = shot("21-petit-hors-ligne") {
        HomeScreen("Jean", false, false, null, {}, {}, {}, reminder = { FileReminder(file) {}; DriverReminder(profile("NONE")) {} })
    }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitCourse() = shot("22-petit-course") {
        OfferScreen(
            Offer("o1", 8, 450, 12975, OfferDelivery("d1", "IZ-7K3P9Q", true, 4.05, 9.76, "Rue Joss, Akwa",
                "Face à la pharmacie du Port", "Bonamoussadi, carrefour Kotto", "Derrière la boulangerie", 6200, 1500, 15000)),
            receivedAt = System.currentTimeMillis(), busy = false, onAccept = {}, onDecline = {}, onExpired = {},
        )
    }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitCode() = tap("23-petit-code", "Arrivé : saisir le code") { DeliveryScreen(delivery.copy(status = Status.IN_TRANSIT), false, null, {}, {}, {}, {}, {}, {}, {}, {}) }

    private fun tap(name: String, on: String, content: @Composable () -> Unit) {
        compose.setContent { IzimboaTheme(content) }
        compose.onNodeWithText(on).performClick()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }
}
