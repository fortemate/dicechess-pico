package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine as Engine
import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class PlayerReplayTest {
    @Test
    fun selectedDiceTrackTheEngineThroughCompleteGames() {
        val games = System.getenv("PICO_REPLAY_GAMES")?.toInt() ?: 4
        require(games in 1..10000)
        var turns = 0
        var moves = 0
        repeat(games) { seed ->
            val game = PlayerGame(seed.toLong())
            val random = Random(seed.toLong())
            for (number in 1..300) {
                turns++
                var turn = game.roll(List(3) { 1 + random.nextInt(6) })
                var states = emptyList<Die>()
                while (game.legal().isNotEmpty()) {
                    val choice = Choice(game.legal())
                    val dice = turn.feedback(choice, previous = states)
                    val ready = dice.indices.filter { dice[it].state == DieState.READY }
                    val slot = ready[random.nextInt(ready.size)]
                    val filter = choice.filterBy(dice[slot].face, turn.position)
                    val aimed = turn.feedback(filter, previous = dice, preferred = slot)
                    val src = filter.options[random.nextInt(filter.options.size)]
                    val piece = filter.pick(src).first
                    val dst = piece.options[random.nextInt(piece.options.size)]
                    val (next, chosen) = piece.pick(dst)
                    val move = chosen ?: next.pick(next.options.first()).second!!
                    val active = turn.feedback(piece, nextMove = move, previous = aimed)
                    assertEquals(DieState.SELECTED, active[slot].state)
                    turn = game.choose(turn.position, move)
                    moves++
                    states = turn.feedback(previous = active)
                    assertSpentDice(active, states, turn)
                }
                if (turn.result != null) break
                assertTrue("Game seed $seed exceeded turn limit", number < 300)
            }
        }
        println("Replay games=$games turns=$turns whiteMoves=$moves")
    }

    private fun assertSpentDice(active: List<Die>, states: List<Die>, turn: Turn) {
        for (i in active.indices) {
            if (active[i].state in listOf(DieState.USED, DieState.SELECTED))
                assertEquals(DieState.USED, states[i].state)
        }
        assertEquals(
            Engine.remainingDice(turn.position).sorted(),
            states.filter { it.state != DieState.USED }.map { it.face }.sorted()
        )
    }
}
