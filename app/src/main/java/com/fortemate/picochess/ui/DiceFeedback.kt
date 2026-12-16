package com.fortemate.picochess.ui

import com.fortemate.picochess.engine.DiceEngine as Engine

internal enum class DieState {
    READY,
    SELECTED,
    BLOCKED,
    USED
}

internal data class Die(val face: Int, val state: DieState) {
    val name
        get() = listOf("", "Pawn", "Knight", "Bishop", "Rook", "Queen", "King")[face]
}

internal fun pieceFace(piece: Char) = "PNBRQK".indexOf(piece.uppercaseChar()) + 1

// The engine tracks counts. Keep each spent die in its physical slot and consume
// the selected copy first when two or three dice show the same face.
internal fun Turn.feedback(
    choice: Choice? = null,
    nextMove: String? = null,
    previous: List<Die> = emptyList(),
    preferred: Int? = null
): List<Die> {
    val pieces = layout(position)
    fun face(source: String) = pieceFace(pieces.getValue(square(source.take(2))))
    val playable =
        when {
            choice != null -> choice.legal.mapTo(mutableSetOf(), ::face)
            nextMove != null -> {
                // Animation frames need the same turn-start restrictions as actual play.
                val index = frames.indexOf(position)
                val rolled = Engine.beginTurn(frames.firstOrNull() ?: position)
                moves
                    .take(index.coerceAtLeast(0))
                    .fold(rolled) { turn, move -> turn.advance(move) }
                    .legalMoves()
                    .mapTo(mutableSetOf(), ::face)
            }
            else -> emptySet()
        }
    val selected = (choice?.from ?: nextMove)?.let(::face) ?: choice?.filterFace
    val castle =
        nextMove != null && castleRook(pieces.getValue(square(nextMove.take(2))), nextMove) != null
    val slots =
        dice.indices
            .filter { previous.getOrNull(it)?.state != DieState.USED }
            .sortedBy {
                when {
                    it == preferred -> 0
                    previous.getOrNull(it)?.state == DieState.SELECTED -> 1
                    else -> 2
                }
            }
    val remaining = Engine.remainingDice(position).toMutableList()
    val states = MutableList(dice.size) { DieState.USED }
    for (i in slots.asReversed()) {
        val value = dice[i]
        if (remaining.remove(value))
            states[i] =
                when {
                    (value == selected || (castle && value == 4)) && value !in remaining ->
                        DieState.SELECTED
                    value !in playable -> DieState.BLOCKED
                    else -> DieState.READY
                }
    }
    check(remaining.isEmpty())
    return dice.mapIndexed { i, value -> Die(value, states[i]) }
}
