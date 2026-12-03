package io.github.boulea7.lampletters.spatial

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.boulea7.lampletters.state.LampLettersController
import java.io.File

/**
 * One-shot gentle seal chime played from the bundled CC0 asset
 * `assets/audio/seal_open.wav` (Freesound 418164, johnnyguitar01, CC0;
 * transcoded to 16-bit 48 kHz mono PCM).
 *
 * The PICO Core [com.pico.spatial.core.ecs.resource.AudioResource] loader only
 * loads resources for ECS audio entities and exposes no one-shot play API in
 * 6.3.4, so the short cue is played with the standard Android [MediaPlayer].
 * The asset is copied to the app cache once (assets may be compressed in the
 * APK, so a direct file descriptor is not guaranteed); each play creates a
 * player that releases itself on completion/error. Every call is defensive:
 * audio failure never blocks the letter flow.
 */
class SealChimePlayer(private val appContext: Context) {

    private var cachedFile: File? = null

    fun play() {
        try {
            val file = ensureCachedFile() ?: return
            val player = MediaPlayer()
            try {
                player.setDataSource(file.absolutePath)
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                player.setVolume(CHIME_VOLUME, CHIME_VOLUME)
                player.setOnCompletionListener { mp -> runCatching { mp.release() } }
                player.setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    true
                }
                player.prepare()
                player.start()
            } catch (t: Throwable) {
                runCatching { player.release() }
            }
        } catch (_: Throwable) {
            // Audio service / asset unavailable (e.g. preview environment).
        }
    }

    private fun ensureCachedFile(): File? {
        cachedFile?.takeIf { it.exists() && it.length() > 0L }?.let { return it }
        return try {
            val out = File(appContext.cacheDir, CACHE_NAME)
            if (!out.exists() || out.length() == 0L) {
                appContext.assets.open(ASSET_PATH).use { input ->
                    out.outputStream().use { output -> input.copyTo(output, bufferSize = 8 * 1024) }
                }
            }
            cachedFile = out
            out
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        const val ASSET_PATH = "audio/seal_open.wav"
        private const val CACHE_NAME = "seal_open.wav"
        private const val CHIME_VOLUME = 0.45f
    }
}

/**
 * Application feedback facade for the lamp app. Haptic pulses follow the SPEC §8
 * event levels and are only emitted on deliberate commits (the root
 * [ZeroHoverBuzzHapticConfiguration] already silences hover/press buzz); every
 * call is additionally gated by the persisted settings switches. System UI
 * sounds go through [SpatialAudioCuePlayer]; the seal event also plays the
 * bundled CC0 chime.
 */
class LampFeedback(
    private val haptic: SpatialHapticFeedback,
    private val cues: SpatialAudioCuePlayer,
    private val appContext: Context,
    private val settingsProvider: () -> io.github.boulea7.lampletters.core.model.AppSettings,
) {
    private val chime = SealChimePlayer(appContext)

    private fun hapticsOn(): Boolean = settingsProvider().hapticsEnabled
    private fun audioOn(): Boolean = settingsProvider().audioEnabled

    /** Envelope seal / reader open: calm deep pulse + gentle chime + success cue. */
    fun sealOpen() {
        if (hapticsOn()) haptic.pulse(level = 55, frequencyHz = 160, durationMs = 26)
        if (audioOn()) {
            cues.playCommitCue()
            chime.play()
        }
    }

    /** Ordinary letter saved to the box. */
    fun saveOrdinary() {
        if (hapticsOn()) haptic.confirmSelection()
        if (audioOn()) cues.playCommitCue()
    }

    /** Future letter sealed with the time lock. */
    fun sealFuture() {
        if (hapticsOn()) haptic.pulse(level = 48, frequencyHz = 140, durationMs = 22)
        if (audioOn()) cues.playCommitCue()
    }

    /** Destructive delete / clear-all confirmation. */
    fun destructive() {
        if (hapticsOn()) haptic.destructiveConfirm()
        if (audioOn()) cues.playCloseCue()
    }

    /** Generic deliberate button / navigation selection (audio only). */
    fun select() {
        if (audioOn()) cues.playSelectionCue()
    }

    /** Panel / window close. */
    fun close() {
        if (audioOn()) cues.playCloseCue()
    }

    /** Soft "a future letter is due" cue on the desk tick. */
    fun due() {
        if (audioOn()) cues.playSelectionCue()
    }
}

/** Remembers the per-window [LampFeedback] bound to the PICO haptic/audio locals. */
@Composable
fun rememberLampFeedback(controller: LampLettersController): LampFeedback {
    val haptic = rememberSpatialHapticFeedback()
    val cues = rememberSpatialAudioCuePlayer()
    val context = LocalContext.current.applicationContext
    val feedback = remember(controller, haptic, cues, context) {
        LampFeedback(
            haptic = haptic,
            cues = cues,
            appContext = context,
            settingsProvider = { controller.settings },
        )
    }
    DisposableEffect(feedback) {
        onDispose {
            // The cue player owns its Core AudioResource release via its own
            // DisposableEffect; the chime player creates self-releasing players.
        }
    }
    return feedback
}
