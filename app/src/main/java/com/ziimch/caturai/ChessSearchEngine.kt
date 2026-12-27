package com.ziimch.caturai

import io.github.wolfraam.chessgame.ChessGame
import io.github.wolfraam.chessgame.board.PieceType
import io.github.wolfraam.chessgame.board.Side
import io.github.wolfraam.chessgame.move.Move
import io.github.wolfraam.chessgame.result.ChessGameResultType
import kotlin.coroutines.coroutineContext
import kotlin.random.Random
import kotlinx.coroutines.ensureActive

/** Minimax + alpha-beta. Semua skor dari sudut pandang Putih. */
class ChessSearchEngine(private val evaluate: suspend (FloatArray) -> Float) {

    suspend fun findBestMove(game: ChessGame, depth: Int, randomize: Boolean): Move? {
        val white = game.sideToMove == Side.WHITE
        var alpha = -INFINITY
        var beta = INFINITY
        var best: Move? = null
        for (move in ordered(game, randomize)) {
            coroutineContext.ensureActive()
            val score = search(child(game, move), depth - 1, 1, alpha, beta, randomize)
            if (best == null || (white && score > alpha) || (!white && score < beta)) {
                best = move
                if (white) alpha = score else beta = score
            }
        }
        return best
    }

    private suspend fun search(
        game: ChessGame, depth: Int, ply: Int, alphaIn: Float, betaIn: Float, randomize: Boolean,
    ): Float {
        coroutineContext.ensureActive()
        game.gameResult?.let { result ->
            return when (result.chessGameResultType) {
                ChessGameResultType.WHITE_WINS -> MATE - ply * 0.01f
                ChessGameResultType.BLACK_WINS -> -MATE + ply * 0.01f
                else -> 0f
            }
        }
        if (depth <= 0) {
            val noise = if (randomize) (Random.nextFloat() - 0.5f) * 0.03f else 0f
            return evaluate(FenEncoder.encode(game.fen)) + noise
        }
        val white = game.sideToMove == Side.WHITE
        var alpha = alphaIn
        var beta = betaIn
        var best = if (white) -INFINITY else INFINITY
        for (move in ordered(game, randomize)) {
            val score = search(child(game, move), depth - 1, ply + 1, alpha, beta, randomize)
            if (white) {
                best = maxOf(best, score)
                alpha = maxOf(alpha, best)
            } else {
                best = minOf(best, score)
                beta = minOf(beta, best)
            }
            if (alpha >= beta) break
        }
        return best
    }

    private fun child(game: ChessGame, move: Move): ChessGame = game.clone().also { it.playMove(move) }

    /** Tangkapan dan promosi diperiksa lebih dulu agar pemangkasan lebih banyak. */
    private fun ordered(game: ChessGame, randomize: Boolean): List<Move> {
        val moves = game.legalMoves.sortedBy { "${it.from.name}${it.to.name}${it.promotion}" }
        val base = if (randomize) moves.shuffled() else moves
        return base.sortedByDescending { move ->
            val victim = game.getPiece(move.to)
            val capture = if (victim == null) 0 else 10 * rank(victim.pieceType) - rank(game.getPiece(move.from).pieceType)
            capture + (move.promotion?.let { rank(it) * 10 } ?: 0)
        }
    }

    private fun rank(type: PieceType): Int = when (type) {
        PieceType.PAWN -> 1
        PieceType.KNIGHT, PieceType.BISHOP -> 3
        PieceType.ROOK -> 5
        PieceType.QUEEN -> 9
        PieceType.KING -> 10
    }

    private companion object {
        const val MATE = 2f
        const val INFINITY = 100f
    }
}
