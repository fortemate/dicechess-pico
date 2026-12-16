// SPDX-License-Identifier: AGPL-3.0-only
package com.fortemate.picochess.engine

import dicechess.engine.domain.*
import dicechess.engine.jvmapi.JvmApi.*
import dicechess.engine.search.TurnGenerator
import dicechess.engine.search.{AggressiveSearch, GreedySearch}
import scala.util.Random
import scala.jdk.CollectionConverters.*

/** Expose DFEN positions and UCI moves without leaking Scala collections to Kotlin. */
object DiceEngine:
  def canonical(text: String): String = toDfen(parseDfen(text))
  def activeColor(text: String): Int = if parseDfen(text).activeColor == Color.White then 0 else 1
  def withDice(text: String, faces: Array[Int]): String =
    require(faces.length == 3 && faces.forall(f => f >= 1 && f <= 6))
    toDfen(dicechess.engine.jvmapi.JvmApi.withDice(parseDfen(text), faces.toList.map(Int.box).asJava))
  def remainingDice(text: String): Array[Int] = parseDfen(text).dicePool.toArray
  def endTurn(text: String): String = toDfen(parseDfen(text).endTurn())
  def isGameOver(text: String): Boolean = dicechess.engine.jvmapi.JvmApi.isGameOver(parseDfen(text))
  def winner(text: String): Int = dicechess.engine.jvmapi.JvmApi.winner(parseDfen(text))

  def beginTurn(text: String): RolledTurn =
    val state = parseDfen(text)
    val paths =
      if dicechess.engine.jvmapi.JvmApi.isGameOver(state) then Nil
      else TurnGenerator.generateAllLegalTurnPaths(state)
    new RolledTurn(state, paths)

  def botTurn(text: String, name: String, seed: Long): Array[String] =
    val bot = name match
      case "greedy" => GreedySearch
      case "aggressive" => AggressiveSearch
      case _ => throw new IllegalArgumentException(s"Unknown bot: $name")
    bot.findBestMove(parseDfen(text), new Random(seed)).toList.flatMap(_.moves).map(_.toUci).toArray

/** Preserve turn-start eligibility (notably en passant) while the player spends dice. */
final class RolledTurn private[engine] (state: GameState, paths: List[List[Move]]):
  val position: String = toDfen(state)

  def legalMoves(): Array[String] = paths.flatMap(_.headOption).map(_.toUci).distinct.toArray

  def advance(token: String): RolledTurn =
    val matching = paths.filter(_.headOption.exists(_.toUci == token))
    require(matching.nonEmpty, s"Illegal move: $token")
    val move = matching.head.head
    val next = state.makeMove(move).withDiceSlotsOf(state.diceAfter(move))
    new RolledTurn(next, matching.map(_.tail))
