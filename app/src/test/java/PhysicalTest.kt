package com.fortemate.picochess.ui

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PhysicalTest {
    private val settledRoll = Regex("""settled=\[[1-6], [1-6], [1-6]]""")

    @Test
    fun noDoubleRollOrInvalidDie() {
        val match = Match(42)
        for (bad in listOf(listOf(0, 1, 1), listOf(1, 1, 7), listOf(2, 2))) assertThrows(
            IllegalArgumentException::class.java
        ) {
            match.advance(1, bad)
        }
        val first = match.advance(1, listOf(3, 4, 3))
        assertTrue(first.moves.isEmpty())
        assertThrows(IllegalStateException::class.java) { match.advance(1, listOf(1, 1, 1)) }
        assertEquals(1, match.advance(2, listOf(2, 1, 3)).side)
    }

    @Test
    fun replayFromPhysics() {
        val files =
            File("src/test/resources").listFiles()!!.filter {
                it.name.startsWith("physical") && it.extension == "trace"
            }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val lines = file.readLines().iterator()
            val start = lines.next()
            val seed = start.substringAfter('|').toLong()
            assertEquals("BEGIN|$seed", start)
            val game = Match(seed)
            var number = 0
            do {
                number++
                val settled = lines.next()
                check(settled.matches(settledRoll))
                val dice = settled.filter { it.isDigit() }.map { it.digitToInt() }
                assertEquals("ROLL|$number|" + dice.joinToString(""), lines.next())
                val turn = game.advance(number, dice)
                assertEquals(turn.trace(), lines.next())
                if (turn.result != null) {
                    assertEquals("DONE|$seed|$number|" + turn.result, lines.next())
                    assertThrows(IllegalStateException::class.java) {
                        game.advance(number + 1, dice)
                    }
                    break
                }
            } while (true)
            assertFalse(lines.hasNext())
        }
    }
}
