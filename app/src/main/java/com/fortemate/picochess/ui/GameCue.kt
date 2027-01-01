package com.fortemate.picochess.ui

internal enum class SoundLevel(val label: String, val gain: Float) {
    ON("On", 1f),
    LOW("Low", .4f),
    OFF("Off", 0f);

    fun next() = entries[(ordinal + 1) % entries.size]
}

// Explicit filenames survive minification. Relative gains keep UI tones below the dice.
internal enum class GameCue(val file: String, val gain: Float, val onBoard: Boolean = false) {
    ROLL("roll", .94f),
    LAND("land", .58f),
    RETRY("retry", .35f),
    DIE("die", .32f),
    SELECT("select", .65f, true),
    MOVE("move", .88f, true),
    CAPTURE("capture", .91f, true),
    CASTLE("castle", .94f, true),
    TURN("turn", .22f),
    PASS("pass", .18f),
    WIN("win", .22f),
    LOSS("loss", .18f),
    DRAW("draw", .22f)
}

internal fun moveCue(captured: Boolean, castled: Boolean) =
    when {
        captured -> GameCue.CAPTURE
        castled -> GameCue.CASTLE
        else -> GameCue.MOVE
    }

internal fun Turn.endCue(spectating: Boolean = false) =
    when (result) {
        0 -> GameCue.WIN
        1 -> if (spectating) GameCue.WIN else GameCue.LOSS
        null -> if (moves.isEmpty()) GameCue.PASS else null
        else -> GameCue.DRAW
    }
