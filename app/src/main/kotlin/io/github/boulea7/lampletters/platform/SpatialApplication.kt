package io.github.boulea7.lampletters.platform

import android.app.Application
import io.github.boulea7.lampletters.mainApp
import io.github.boulea7.lampletters.state.LampLettersController
import com.pico.spatial.ui.foundation.dsl.launch

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Restore settings synchronously (first frame uses persisted locale,
        // theme and lamp values); load letters/draft/reading state off-thread.
        LampLettersController.shared.bootstrap(this)
        launch(::mainApp)
    }
}
