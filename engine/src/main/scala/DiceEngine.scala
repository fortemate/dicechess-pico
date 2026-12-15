// SPDX-License-Identifier: AGPL-3.0-only
package com.fortemate.picochess.engine

import dicechess.engine.domain.*
import dicechess.engine.jvmapi.JvmApi.*
import dicechess.engine.search.TurnGenerator
import dicechess.engine.search.{AggressiveSearch, GreedySearch}
import scala.util.Random
import scala.jdk.CollectionConverters.*

/** Only immutable DFEN, UCI strings and primitive values cross into Kotlin. */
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

  private def choices(s: GameState) =
    if dicechess.engine.jvmapi.JvmApi.isGameOver(s) then Nil else TurnGenerator.generateAllLegalTurnPaths(s).flatMap(_.headOption).distinct

  def legalNextMoves(text: String): Array[String] =
    choices(parseDfen(text)).map(_.toUci).distinct.toArray

  def applyMicroMove(text: String, token: String): String =
    val state = parseDfen(text)
    val move = choices(state).find(_.toUci == token)
      .getOrElse(throw new IllegalArgumentException(s"Illegal move: $token"))
    toDfen(state.makeMove(move).withDiceSlotsOf(state.diceAfter(move)))

  def botTurn(text: String, name: String, seed: Long): Array[String] =
    val bot = name match
      case "greedy" => GreedySearch
      case "aggressive" => AggressiveSearch
      case _ => throw new IllegalArgumentException(s"Unknown bot: $name")
    bot.findBestMove(parseDfen(text), new Random(seed)).toList.flatMap(_.moves).map(_.toUci).toArray
