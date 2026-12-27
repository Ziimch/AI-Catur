package com.ziimch.caturai

import kotlin.math.tanh

/** Material + Piece-Square Table, rumus yang sama dengan label data sintetis di notebook. */
object BuiltInEvaluator {
    private val values = intArrayOf(100, 320, 330, 500, 900, 0)

    private fun table(text: String): IntArray =
        text.trim().split(Regex("\\s+")).map { it.toInt() }.toIntArray()

    private val tables = listOf(
        table("""
            0 0 0 0 0 0 0 0   50 50 50 50 50 50 50 50   10 10 20 30 30 20 10 10   5 5 10 25 25 10 5 5
            0 0 0 20 20 0 0 0   5 -5 -10 0 0 -10 -5 5   5 10 10 -20 -20 10 10 5   0 0 0 0 0 0 0 0"""),
        table("""
            -50 -40 -30 -30 -30 -30 -40 -50   -40 -20 0 0 0 0 -20 -40   -30 0 10 15 15 10 0 -30
            -30 5 15 20 20 15 5 -30   -30 0 15 20 20 15 0 -30   -30 5 10 15 15 10 5 -30
            -40 -20 0 5 5 0 -20 -40   -50 -40 -30 -30 -30 -30 -40 -50"""),
        table("""
            -20 -10 -10 -10 -10 -10 -10 -20   -10 0 0 0 0 0 0 -10   -10 0 5 10 10 5 0 -10
            -10 5 5 10 10 5 5 -10   -10 0 10 10 10 10 0 -10   -10 10 10 10 10 10 10 -10
            -10 5 0 0 0 0 5 -10   -20 -10 -10 -10 -10 -10 -10 -20"""),
        table("""
            0 0 0 0 0 0 0 0   5 10 10 10 10 10 10 5   -5 0 0 0 0 0 0 -5   -5 0 0 0 0 0 0 -5
            -5 0 0 0 0 0 0 -5   -5 0 0 0 0 0 0 -5   -5 0 0 0 0 0 0 -5   0 0 0 5 5 0 0 0"""),
        table("""
            -20 -10 -10 -5 -5 -10 -10 -20   -10 0 0 0 0 0 0 -10   -10 0 5 5 5 5 0 -10
            -5 0 5 5 5 5 0 -5   0 0 5 5 5 5 0 -5   -10 5 5 5 5 5 0 -10
            -10 0 5 0 0 0 0 -10   -20 -10 -10 -5 -5 -10 -10 -20"""),
        table("""
            -30 -40 -40 -50 -50 -40 -40 -30   -30 -40 -40 -50 -50 -40 -40 -30
            -30 -40 -40 -50 -50 -40 -40 -30   -30 -40 -40 -50 -50 -40 -40 -30
            -20 -30 -30 -40 -40 -30 -30 -20   -10 -20 -20 -20 -20 -20 -20 -10
            20 20 0 0 0 0 20 20   20 30 10 0 0 10 30 20"""),
    )

    fun evaluate(board: FloatArray): Float {
        var score = 0
        for (index in board.indices) {
            if (board[index] == 0f) continue
            val channel = index / 64
            val square = index % 64
            val type = channel % 6
            score += if (channel < 6) {
                values[type] + tables[type][square]
            } else {
                -(values[type] + tables[type][(7 - square / 8) * 8 + square % 8])
            }
        }
        return tanh(score / 400.0).toFloat()
    }
}
