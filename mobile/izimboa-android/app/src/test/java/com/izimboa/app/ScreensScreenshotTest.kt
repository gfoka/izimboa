package com.izimboa.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.izimboa.app.data.Api
import com.izimboa.app.data.DeliverySummary
import com.izimboa.app.ui.AccountScreen
import com.izimboa.app.ui.ComingSoonScreen
import com.izimboa.app.ui.HomeScreen
import com.izimboa.app.ui.IzimboaTheme
import com.izimboa.app.ui.LoginScreen
import com.izimboa.app.ui.ParcelScreen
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
        HomeScreen("Gilles", recent, ridesOpen = false, {}, {}, {}, {}, {})
    }

    @Test fun envoyerUnColis() = shot("2-colis") {
        ParcelScreen(Api { null }, "+237699786514", onBack = {}, onCreated = {})
    }

    @Test fun connexion() = shot("3-connexion") {
        LoginScreen("Pour envoyer un colis, connectez-vous une seule fois.", null, onLogin = {}, onBack = {})
    }

    @Test fun courseBientot() = shot("4-course") { ComingSoonScreen("Course", onBack = {}) }

    @Test fun compte() = shot("5-compte") { AccountScreen("Gilles", "+237699786514", signedIn = true, onLogin = {}, onLogout = {}) }
}
