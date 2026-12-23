package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine as Engine
import java.util.Random

data class Choice(
    val legal: List<String>,
    val from: String? = null,
    val promotion: String? = null,
    val filterFace: Int? = null,
    private val sources: List<String>? = null
) {
    val options
        get() =
            when {
                promotion != null -> legal.filter { it.startsWith(promotion) }
                from != null ->
                    legal.filter { it.startsWith(from) }.map { it.substring(2, 4) }.distinct()
                else -> sources ?: legal.map { it.take(2) }.distinct()
            }

    fun filterBy(face: Int, position: String): Choice {
        if (promotion != null) return this
        if (filterFace == face) return this
        val pieces = layout(position)
        val matches =
            legal
                .map { it.take(2) }
                .distinct()
                .filter { pieceFace(pieces.getValue(square(it))) == face }
        if (matches.isEmpty()) return this
        return Choice(legal, filterFace = face, sources = matches)
    }

    fun pick(value: String): Pair<Choice, String?> {
        if (value == from) return this to null
        if (value == "Back") return Choice(legal) to null
        if (promotion != null) return this to value.takeIf { it in options }
        if (sources != null && value !in sources) return this to null
        if (value.length != 2) return this to null
        if (legal.any { it.startsWith(value) }) return Choice(legal, value) to null
        if (from == null || value !in options) return this to null
        val moves = legal.filter { it.startsWith(from + value) }
        return if (moves.size == 1) this to moves.single()
        else Choice(legal, from, from + value) to null
    }
}

/** Every prompt belongs to exactly one immutable pre-move position. */
class PlayerGame(seed: Long, start: String = START) {
    private val random = Random(seed)
    private var state = Engine.canonical(start)
    private var number = 0
    private lateinit var rolled: com.fortemate.picochess.engine.RolledTurn
    private var waiting = false
    private var done = false
    private var steps = listOf<String>()
    private var dice = listOf<Int>()
    private var path = listOf<String>()

    fun roll(values: List<Int>): Turn {
        check(!waiting && !done)
        require(values.size == 3 && values.all { it in 1..6 })
        number++
        val side = (number - 1) % 2
        check(Engine.activeColor(state) == side)
        dice = values.toList()
        state = Engine.withDice(state, dice.toIntArray())
        rolled = Engine.beginTurn(state)
        steps = listOf(state)
        path = emptyList()
        if (side == 1) {
            val moves = Engine.botTurn(state, "aggressive", random.nextLong())
            check(moves.size <= 3)
            moves.forEach { apply(it) }
            check(rolled.legalMoves().isEmpty())
        }
        return snapshot()
    }

    fun legal(): List<String> = if (waiting) rolled.legalMoves().toList() else emptyList()

    fun remaining(): List<Int> = if (waiting) Engine.remainingDice(state).toList() else emptyList()

    fun choose(before: String, move: String): Turn {
        check(waiting && before == state)
        apply(move)
        return snapshot()
    }

    private fun apply(move: String) {
        rolled = rolled.advance(move)
        state = rolled.position()
        steps = steps + state
        path = path + move
    }

    private fun snapshot(): Turn {
        done = Engine.isGameOver(state)
        waiting = !done && rolled.legalMoves().isNotEmpty()
        val turn =
            Turn(
                number,
                (number - 1) % 2,
                dice,
                path,
                state,
                if (done) Engine.winner(state) else null,
                steps
            )
        if (!done && !waiting) state = Engine.endTurn(state)
        return turn
    }
}
