package com.izimboa.app

import com.izimboa.app.data.Delivery
import com.izimboa.app.data.Stop
import com.izimboa.app.data.Pricing
import com.izimboa.app.ui.DeliveryDetails
import com.izimboa.app.ui.OptionRow
import com.izimboa.app.ui.Banner
import com.izimboa.app.ui.Brand
import com.izimboa.app.ui.Loading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.izimboa.app.data.Api
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.data.DrivenBy
import com.izimboa.app.data.OwnedCar
import com.izimboa.app.data.Rental
import com.izimboa.app.data.RentalCar
import com.izimboa.app.data.RentalPeriod
import com.izimboa.app.data.RentalUnit
import com.izimboa.app.data.Ride
import com.izimboa.app.data.RideConfig
import com.izimboa.app.data.RideDriver
import com.izimboa.app.data.RidePlace
import com.izimboa.app.ui.AccountScreen
import com.izimboa.app.ui.ComingSoonScreen
import com.izimboa.app.ui.HomeScreen
import com.izimboa.app.ui.IzimboaTheme
import com.izimboa.app.ui.LoginScreen
import com.izimboa.app.ui.ParcelScreen
import com.izimboa.app.ui.CarForm
import com.izimboa.app.ui.CarScreen
import com.izimboa.app.ui.CatalogList
import com.izimboa.app.ui.CourseScreen
import com.izimboa.app.ui.NewRideScreen
import com.izimboa.app.ui.OwnedCarScreen
import com.izimboa.app.ui.RentalDetails
import com.izimboa.app.ui.RentalRequestScreen
import com.izimboa.app.ui.RideDetails
import java.time.LocalDate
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

    private val recent = listOf(
        DeliverySummary("d1", "IZ-7K3P9Q", "IN_TRANSIT", "Bonamoussadi, carrefour Kotto", "Awa Ngo", false, 15000, 1725, "2026-12-07T13:05:00Z"),
        DeliverySummary("d2", "IZ-2M8Q1D", "DELIVERED", "Akwa, rue Joss", "Paul Ekwalla", false, 0, 1000, "2026-12-05T09:40:00Z"),
    )

    @Test fun accueil() = shot("1-accueil") {
        HomeScreen("Gilles", recent, course = RideConfig(ridesOpen = false, rentalsOpen = true), activeRide = null, {}, {}, {}, {}, {}, {})
    }

    @Test fun envoyerUnColis() = shot("2-colis") {
        ParcelScreen(Api { null }, "+237600000000", onBack = {}, onCreated = {})
    }

    @Test fun connexion() = shot("3-connexion") {
        LoginScreen("Pour envoyer un colis, connectez-vous une seule fois.", null, onLogin = {}, onBack = {})
    }

    @Test fun courseBientot() = shot("4-course") { ComingSoonScreen("Course", onBack = {}) }

    @Test fun compte() = shot("5-compte") { AccountScreen("Gilles", "+237600000000", signedIn = true, onLogin = {}, onLogout = {}) }

    // Course (décision 83)
    private val api = Api { null }
    private val ride = Ride(
        id = "r1", reference = "CO-7K3P9Q", category = "CAR", status = "ARRIVED", pickup = RidePlace(4.0511, 9.7679, "Rue Joss, Akwa"),
        dropoff = RidePlace(4.088, 9.75, "Bonamoussadi, carrefour Kotto"), distanceMeters = 6200, priceXaf = 2000, startCode = "4821",
        driver = RideDriver("Jean M.", "+237677123456", "Toyota Corolla", "Jaune", "CE 123 AB", 4.8), canCancel = true, createdAt = "2026-12-07T13:05:00Z",
    )
    private val car = RentalCar("v1", "Toyota Prado", "Entretenue, pneus neufs.", "Douala", 7, "suv", 2019, "automatic", true, "OPTIONAL",
        dayPriceXaf = 60000, monthPriceXaf = 1200000, driverDayXaf = 10000, driverMonthXaf = 200000, availableFrom = "2026-12-01", availableTo = "2027-02-28")
    private val period = RentalPeriod(RentalUnit.DAY, 3, LocalDate.of(2027, 1, 4), 8)
    private val rental = Rental("l1", "LO-7K3P9Q", "v1", "Toyota Prado", "DAY", 3, "2027-01-04T07:00:00Z", "2027-01-07T07:00:00Z", true,
        DrivenBy("Jean Mbarga", "LT-12345"), "Hôtel Akwa Palace", null, 210000, "PROPOSED", 200000, 100000, "Carburant à votre charge.")

    @Test fun course() = shot("6-course") {
        CourseScreen(RideConfig(true, true), listOf(ride), listOf(rental), true, {}, {}, {}, {}, {}, {})
    }
    @Test fun commanderUnTrajet() = shot("7-trajet") { NewRideScreen(api, "Gilles", "+237600000000", {}, {}, {}) }
    @Test fun suiviDuTrajet() = shot("8-suivi-trajet") { RideDetails(ride, true, false, null, {}, {}, {}, {}) }
    @Test fun trajetTermine() = shot("8b-trajet-termine") { RideDetails(ride.copy(status = "COMPLETED", canCancel = false), false, false, null, {}, {}, {}, {}) }
    @Test fun catalogue() = shot("9-catalogue") {
        CatalogList(api, listOf(car, car.copy(id = "v2", name = "Toyota Corolla", category = "berline", seats = 5, driverOption = "REQUIRED", driverDayXaf = 0)), null,
            period, {}, null, {}, {}, {})
    }
    @Test fun voiture() = shot("10-voiture") { CarScreen(api, car, period, {}, {}) }
    @Test fun demande() = shot("11-demande") { RentalRequestScreen(api, car, period, "Gilles", "+237600000000", {}, {}) }
    @Test fun offre() = shot("12-offre") { RentalDetails(rental, false, null, {}, {}) }
    @Test fun proposerSaVoiture() = shot("13-proposer") { CarForm(null, "Gilles", "+237600000000", false, null, {}, {}) }
    @Test fun maVoiture() = shot("14-ma-voiture") {
        OwnedCarScreen(OwnedCar("v1", "Toyota Prado", city = "Douala", plate = "LT 123 AB", dayPriceXaf = 60000, availableFrom = "2026-12-01",
            availableTo = "2027-02-28", status = "DRAFT", photos = listOf("VEHICLE"), missingPhotos = listOf("REGISTRATION", "OWNER_ID")), false, null, {}, {}, { _, _ -> }, {}, {})
    }

    private val parcel = Delivery(
        id = "d1", reference = "IZ-7K3P9Q", status = "ASSIGNED", trackingUrl = "https://delivery.izimboa.com/s/x", pickup = Stop(4.0511, 9.7679, "Rue Joss, Akwa", "Face à la pharmacie du Port"),
        dropoff = Stop(4.088, 9.75, "Bonamoussadi, carrefour Kotto", "Portail bleu"), recipientName = "Awa Ngo", recipientPhone = "+237677123456",
        packageDescription = "Une paire de chaussures", pricing = Pricing(basePrice = 1500, codCommission = 225, codAmount = 15000, totalFee = 1725), handoverCode = "4821",
    )
    @Test fun suiviColis() = shot("15-suivi-colis") { DeliveryDetails(parcel, live = true, justCreated = true, busy = false, error = null, {}, {}) }
    @Test fun choixVehicule() = shot("16-choix") {
        Column(Modifier.background(Brand.Cloud).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionRow("MOTO", 800, true) {}
            OptionRow("CAR", 2000, false) {}
            Banner("Le prix a changé. Vérifiez-le avant de commander.") {}
            Loading()
        }
    }
    @Test fun nouveauClient() = shot("17-nouveau-client") {
        HomeScreen(null, null, course = RideConfig(), activeRide = null, {}, {}, {}, {}, {}, {})
    }
    @Test fun compteSupprime() = shot("18b-compte-supprime") {
        AccountScreen(null, null, signedIn = false, onLogin = {}, onLogout = {}, notice = "Votre compte et vos données ont été supprimés.")
    }
    @Test fun nonConnecte() = shot("18-non-connecte") { AccountScreen(null, null, signedIn = false, onLogin = {}, onLogout = {}) }

    // Petit téléphone (5 pouces) avec un texte agrandi dans les réglages.
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitAccueil() = shot("19-petit-accueil") {
        HomeScreen("Gilles", recent, course = RideConfig(ridesOpen = true, rentalsOpen = true), activeRide = ride, {}, {}, {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.15f) fun petitSuivi() = shot("20-petit-suivi") { RideDetails(ride, true, false, null, {}, {}, {}, {}) }
}
