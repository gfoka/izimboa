package com.izimboa.app

import android.app.Application
import com.izimboa.app.auth.Auth
import com.izimboa.app.data.Api
import org.osmdroid.config.Configuration

/** Point d'entrée : une seule connexion et un seul client d'API pour toute l'application. */
class App : Application() {

    lateinit var auth: Auth
        private set
    lateinit var api: Api
        private set

    override fun onCreate() {
        super.onCreate()
        auth = Auth(this)
        api = Api { auth.accessToken() }
        // Tuiles OpenStreetMap : identifiant exigé par leurs règles d'usage, cache dans le dossier privé de l'application.
        Configuration.getInstance().apply {
            userAgentValue = "Izimboa/${BuildConfig.VERSION_NAME} (com.izimboa.app; contact@izimboa.com)"
            osmdroidBasePath = cacheDir.resolve("osmdroid")
            osmdroidTileCache = cacheDir.resolve("osmdroid/tiles")
        }
    }
}
