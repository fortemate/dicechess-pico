package com.fortemate.picochess.ui

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class GameCueTest {
    @Test
    fun everyCueHasAShortMonoPcmClip() {
        for (cue in GameCue.entries) {
            val file = File("src/main/assets/audio/${cue.file}.wav")
            val bytes = file.readBytes()
            val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(file.name, "RIFF", bytes.decodeToString(0, 4))
            assertEquals(file.name, "WAVEfmt ", bytes.decodeToString(8, 16))
            assertEquals(file.name, 1, header.getShort(20).toInt())
            assertEquals(file.name, 1, header.getShort(22).toInt())
            assertEquals(file.name, 48000, header.getInt(24))
            assertEquals(file.name, 16, header.getShort(34).toInt())
            assertEquals(file.name, "data", bytes.decodeToString(36, 40))
            assertEquals(file.name, bytes.size - 44, header.getInt(40))
            assertTrue(file.name, bytes.size in 46..96044 && bytes.size % 2 == 0)
            assertTrue(
                file.name,
                (44 until bytes.size step 2).any { header.getShort(it).toInt() != 0 }
            )
            assertTrue(file.name, cue.gain > 0f && cue.gain <= 1f)
        }
    }

    @Test
    fun volumeCyclesBackToNormal() {
        assertEquals(SoundLevel.LOW, SoundLevel.ON.next())
        assertEquals(SoundLevel.OFF, SoundLevel.LOW.next())
        assertEquals(SoundLevel.ON, SoundLevel.OFF.next())
        assertTrue(SoundLevel.LOW.gain in 0.01f..0.99f)
        assertEquals(0f, SoundLevel.OFF.gain, 0f)
    }

    @Test
    fun moveHasASingleLandingSound() {
        assertEquals(GameCue.MOVE, moveCue(captured = false, castled = false))
        assertEquals(GameCue.CAPTURE, moveCue(captured = true, castled = false))
        assertEquals(GameCue.CASTLE, moveCue(captured = false, castled = true))
    }

    @Test
    fun noPassOrTurnSoundOnTopOfAResult() {
        val pass = Lesson.PASS.newGame().roll(Lesson.PASS.dice)
        assertEquals(GameCue.PASS, pass.endCue())
        assertEquals(GameCue.DRAW, pass.copy(result = 2).endCue())
        val capture = Lesson.KING.newGame()
        val before = capture.roll(Lesson.KING.dice)
        val win = capture.choose(before.position, "a1a8")
        assertEquals(GameCue.WIN, win.endCue())
        assertEquals(GameCue.LOSS, win.copy(result = 1).endCue())
        assertEquals(GameCue.WIN, win.copy(result = 1).endCue(spectating = true))
        assertEquals(GameCue.DRAW, win.copy(result = 2).endCue(spectating = true))
        assertNull(win.copy(result = null).endCue())
    }
}
