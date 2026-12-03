package io.github.boulea7.lampletters

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LocalControllerHapticConfiguration
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import io.github.boulea7.lampletters.spatial.ZeroHoverBuzzHapticConfiguration
import io.github.boulea7.lampletters.state.LampLettersController
import io.github.boulea7.lampletters.ui.desk.MainDeskScreen
import io.github.boulea7.lampletters.ui.reader.ReaderWindowScreen
import io.github.boulea7.lampletters.ui.writing.WritingWindowScreen

/**
 * Spatial app graph for 灯下回信 (SPEC §5).
 *
 * - [DefaultWindowContainer] = the LaunchActivity `MainPlanarWindow` desk
 *   (1120x680dp, configured in AndroidManifest metadata);
 * - [LampLettersController.READER_WINDOW_ID] = the vertical letter reader
 *   (880x1180dp), opened at seal time via LocalSpatialNavigator with the
 *   letter id in the Bundle;
 * - [LampLettersController.WRITING_WINDOW_ID] = the writing desk (1120x780dp).
 *
 * All three containers run in one process and share [LampLettersController.shared];
 * every container wraps its content in PicoTheme and the zero-hover-buzz haptic
 * configuration so gaze sweeps never vibrate. Each root carries the container
 * minimum-size constraints via the WindowContainerScope member extension.
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            val deskConstraints = Modifier.windowConstraints(
                minWidth = 1040.dp,
                minHeight = 640.dp,
                minDepth = 0.dp,
                maxWidth = Dp.Infinity,
                maxHeight = Dp.Infinity,
                maxDepth = Dp.Infinity,
            )
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    MainDeskScreen(controller = LampLettersController.shared, rootModifier = deskConstraints)
                }
            }
        }

        WindowContainer(
            id = LampLettersController.READER_WINDOW_ID,
            resizeType = ContainerResizeType.Automatic,
            defaultSize = WindowContainerSize(width = 880.dp, height = 1180.dp, depth = 0.dp),
            form = Form.Planar,
            worldScale = WorldScale.Dynamic,
            enableMaterialBackground = true,
        ) {
            val readerConstraints = Modifier.windowConstraints(
                minWidth = 760.dp,
                minHeight = 1000.dp,
                minDepth = 0.dp,
                maxWidth = Dp.Infinity,
                maxHeight = Dp.Infinity,
                maxDepth = Dp.Infinity,
            )
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    ReaderWindowScreen(
                        bundleLetterId = bundle?.getString(LampLettersController.EXTRA_LETTER_ID),
                        rootModifier = readerConstraints,
                    )
                }
            }
        }

        WindowContainer(
            id = LampLettersController.WRITING_WINDOW_ID,
            resizeType = ContainerResizeType.Automatic,
            defaultSize = WindowContainerSize(width = 1120.dp, height = 780.dp, depth = 0.dp),
            form = Form.Planar,
            worldScale = WorldScale.Dynamic,
            enableMaterialBackground = true,
        ) {
            val writingConstraints = Modifier.windowConstraints(
                minWidth = 1000.dp,
                minHeight = 700.dp,
                minDepth = 0.dp,
                maxWidth = Dp.Infinity,
                maxHeight = Dp.Infinity,
                maxDepth = Dp.Infinity,
            )
            PicoTheme {
                CompositionLocalProvider(
                    LocalControllerHapticConfiguration provides ZeroHoverBuzzHapticConfiguration,
                ) {
                    WritingWindowScreen(rootModifier = writingConstraints)
                }
            }
        }
    }
