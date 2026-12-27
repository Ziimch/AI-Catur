package com.ziimch.caturai

/** Kotak diberi indeks 0..63: a8 = 0, h1 = 63. */
data class ChessUiState(
    val cells: String = String(FenEncoder.squares(FenEncoder.GOLDEN[0].second)),
    val selected: Int? = null,
    val targets: Set<Int> = emptySet(),
    val lastMove: Set<Int> = emptySet(),
    val checkSquare: Int? = null,
    val status: String = "Giliran Putih",
    val history: String = "",
    val vsAi: Boolean = true,
    val humanWhite: Boolean = true,
    val flipped: Boolean = false,
    val depth: Int = 2,
    val randomize: Boolean = true,
    val useCustomModel: Boolean = false,
    val modelName: String? = null,
    val thinking: Boolean = false,
    val canResumeAi: Boolean = false,
    val busy: Boolean = false,
    val promotionPending: Boolean = false,
    val gameOverText: String? = null,
    val showGameOver: Boolean = false,
    val message: String? = null,
    val diagnostics: String? = null,
)
