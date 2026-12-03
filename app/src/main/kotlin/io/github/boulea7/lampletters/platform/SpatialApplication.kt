package io.github.boulea7.lampletters.platform

import android.app.Application
import io.github.boulea7.lampletters.mainApp
import io.github.boulea7.lampletters.state.HelloStarterController
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HelloStarterController.shared.restoreAppearance(
            getSharedPreferences(HelloStarterController.PREFS_NAME, MODE_PRIVATE),
        )
        launch(::mainApp)
    }
}
