package com.fortemate.picochess.ui

import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.*
import androidx.core.content.edit
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.audio.DistanceAttenuationMode
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.*

private const val TAG = "FortemateAudio"

// Each clip has a reusable emitter under the board or tray. It follows the table
// transform without adding a component to a moving die or a pooled chess piece.
private class SpatialClip(private val cue: GameCue) {
    private val source = Entity()
    private var resource: AudioResource? = null
    private var player: AudioPlayerController? = null

    suspend fun prepare(parent: Entity) {
        // Keep ownership even if the composition disappears during the load.
        withContext(Dispatchers.IO) {
            resource =
                AudioResource.load(
                    "dc_${cue.file}",
                    "asset://audio/${cue.file}.wav",
                    LoadType.FROM_ASSETS
                )
        }
        parent.addChild(source)
        source.components.set(
            ObjectAudioComponent().apply { distanceAttenuationMode = DistanceAttenuationMode.FIXED }
        )
        if (!cue.onBoard) position(Vector3(0f, TRAY_FELT_Y, 0f))
        player = source.prepareAudio(checkNotNull(resource))
        player?.setLoop(false)
    }

    private fun position(point: Vector3) {
        source.components.get<TransformComponent>()!!.setPosition(point)
    }

    fun play(level: SoundLevel, point: Vector3?) {
        val audio = player ?: return
        if (audio.isPlaying()) audio.stop()
        if (point != null) position(point)
        audio.setVolume(level.gain * cue.gain)
        if (audio.play()) Log.i(TAG, "PLAY|$cue|$level") else Log.w(TAG, "Rejected $cue")
    }

    fun stop() {
        player?.let { if (it.isPlaying()) it.stop() }
    }

    fun close() {
        // A closed SpatialView may have already disposed some of the native handles.
        runCatching { player?.close() }
        runCatching { resource?.close() }
        runCatching { source.removeFromParent() }
        runCatching { source.destroy() }
    }
}

internal class TableSounds(private val prefs: SharedPreferences) {
    private val clips = mutableMapOf<GameCue, SpatialClip>()
    var level by
        mutableStateOf(
            SoundLevel.entries.find { it.name == prefs.getString("level", null) } ?: SoundLevel.ON
        )
        private set

    fun cycle() {
        level = level.next()
        prefs.edit { putString("level", level.name) }
        stop()
        play(GameCue.DIE)
    }

    suspend fun bind(board: Entity, tray: Entity): Unit = coroutineScope {
        try {
            launch { playClock.running.collect { active -> if (!active) stop() } }
            for (cue in GameCue.entries) {
                playClock.awaitActive()
                try {
                    val clip = SpatialClip(cue)
                    clips[cue] = clip
                    clip.prepare(if (cue.onBoard) board else tray)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    clips.remove(cue)?.close()
                    Log.w(TAG, "Cannot load $cue", e)
                }
            }
            Log.i(TAG, "READY|${clips.size}/${GameCue.entries.size}|$level")
            awaitCancellation()
        } finally {
            stop()
            clips.values.forEach { it.close() }
            clips.clear()
        }
    }

    fun play(cue: GameCue, point: Vector3? = null) {
        if (level == SoundLevel.OFF || !playClock.running.value) return
        try {
            // Practice rolls can finish before the recorded rattle ends.
            if (cue == GameCue.LAND) clips[GameCue.ROLL]?.stop()
            clips[cue]?.play(level, point)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Cannot play $cue", e)
        }
    }

    fun stop() {
        clips.values.forEach { runCatching { it.stop() } }
    }
}
