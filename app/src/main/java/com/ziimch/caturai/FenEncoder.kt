package com.ziimch.caturai

/** Kontrak sama dengan notebook Python: channel * 64 + row * 8 + col, row 0 = baris 8. */
object FenEncoder {
    const val PIECES = "PNBRQKpnbrqk"
    const val SIZE = 768

    val GOLDEN = listOf(
        "A. Posisi awal" to "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        "B. Putih unggul Menteri" to "rnb1kbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        "C. Hitam unggul Menteri" to "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNB1KBNR w KQkq - 0 1",
    )

    /** 64 karakter dari a8 sampai h1; spasi berarti kotak kosong. */
    fun squares(fen: String): CharArray {
        val cells = CharArray(64) { ' ' }
        val ranks = fen.substringBefore(' ').split('/')
        require(ranks.size == 8) { "FEN harus punya 8 baris" }
        ranks.forEachIndexed { row, text ->
            var col = 0
            for (c in text) {
                if (c in '1'..'8') {
                    col += c - '0'
                } else {
                    require(c in PIECES && col < 8) { "FEN tidak valid" }
                    cells[row * 8 + col] = c
                    col++
                }
            }
            require(col == 8) { "Baris FEN harus 8 kolom" }
        }
        return cells
    }

    fun encode(fen: String): FloatArray {
        val out = FloatArray(SIZE)
        squares(fen).forEachIndexed { square, c ->
            if (c != ' ') out[PIECES.indexOf(c) * 64 + square] = 1.0f
        }
        return out
    }

    /** Daftar kegagalan; kosong berarti lulus. */
    fun selfTest(): List<String> {
        val board = encode(GOLDEN[0].second)
        val failures = mutableListOf<String>()
        if (board.sum() != 32.0f) failures.add("Total bidak ${board.sum()}, seharusnya 32")
        listOf(380 to "K e1", 643 to "q d8", 48 to "P a2", 583 to "r h8").forEach { (index, label) ->
            if (board[index] != 1.0f) failures.add("Indeks $index ($label) salah")
        }
        return failures
    }
}
