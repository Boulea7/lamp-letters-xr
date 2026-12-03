package io.github.boulea7.lampletters.platform

import android.os.Build
import android.os.Bundle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.boulea7.lampletters.state.LampLettersController
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

/**
 * Spatial entry Activity wired with Android 13+/16 [OnBackInvokedCallback]
 * so PICO 6DoF controller Y/B Back dismisses the open confirmation /
 * settings About level / Subwindow (settings or locked-letter info) or the
 * onboarding card before the root finishes the activity (SPEC §5/§9).
 */
class LaunchActivity : SpatialLaunchActivity() {
    private var backCallback: OnBackInvokedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback {
                val handled = LampLettersController.shared.handleBackNavigation()
                if (!handled) {
                    finish()
                }
            }
            backCallback = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback,
            )
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = backCallback
            if (callback != null) {
                try {
                    onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                } catch (_: Throwable) {
                    // Ignore if dispatcher already detached.
                }
            }
            backCallback = null
        }
        super.onDestroy()
    }
}
