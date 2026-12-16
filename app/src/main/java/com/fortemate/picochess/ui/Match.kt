package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine as Engine
import java.util.Random

const val START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

data class Turn(
    val index: Int,
    val side: Int,
    val dice: List<Int>,
    val moves: List<String>,
    val position: String,
    val result: Int? = null,
    val frames: List<String> = emptyList()
) {
    fun trace() =
        listOf(
                index,
                side,
                dice.joinToString(""),
                moves.joinToString(",").ifEmpty { "-" },
                position,
                result ?: "*"
            )
            .joinToString("|")
}

class Match(seed: Long, private val limit: Int = 300) {
    private val random = Random(seed)
    private var state = Engine.canonical(START)
    private var index = 0
    private var finished = false

    fun advance(number: Int, dice: List<Int>, botSeed: Long? = null): Turn {
        check(!finished && number == index + 1 && number <= limit)
        require(dice.size == 3 && dice.all { it in 1..6 })
        index = number
        val side = Engine.activeColor(state)
        check(side == (index - 1) % 2)

        state = Engine.withDice(state, dice.toIntArray())
        val moves =
            Engine.botTurn(
                    state,
                    if (side == 0) "greedy" else "aggressive",
                    botSeed ?: random.nextLong()
                )
                .toList()
        check(moves.size <= 3)
        var rolled = Engine.beginTurn(state)
        val frames = mutableListOf(state)
        for (move in moves) {
            rolled = rolled.advance(move)
            state = rolled.position()
            frames.add(state)
        }
        check(rolled.legalMoves().isEmpty())
        val done = Engine.isGameOver(state)
        val turn =
            Turn(
                index,
                side,
                dice.toList(),
                moves,
                state,
                if (done) Engine.winner(state) else null,
                frames
            )
        finished = done
        if (!done) state = Engine.endTurn(state)
        return turn
    }
}
