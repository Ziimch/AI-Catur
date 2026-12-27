package com.ziimch.caturai

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.wolfraam.chessgame.ChessGame
import io.github.wolfraam.chessgame.board.PieceType
import io.github.wolfraam.chessgame.board.Side
import io.github.wolfraam.chessgame.board.Square
import io.github.wolfraam.chessgame.move.Move
import io.github.wolfraam.chessgame.notation.NotationType
import io.github.wolfraam.chessgame.result.ChessGameResultType
import io.github.wolfraam.chessgame.result.DrawType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChessViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("catur", Context.MODE_PRIVATE)
    private val models = OnnxModelManager(application)
    private val moves = mutableListOf<Move>()
    private var game = ChessGame()
    private var searchJob: Job? = null
    private var pending: Pair<Square, Square>? = null

    private val mutable = MutableStateFlow(
        ChessUiState(
            vsAi = prefs.getBoolean("vsAi", true),
            humanWhite = prefs.getBoolean("humanWhite", true),
            flipped = prefs.getBoolean("vsAi", true) && !prefs.getBoolean("humanWhite", true),
            depth = prefs.getInt("depth", 2),
            randomize = prefs.getBoolean("randomize", true),
            useCustomModel = prefs.getBoolean("custom", false),
            modelName = prefs.getString("modelName", null),
            busy = true,
        )
    )
    val state: StateFlow<ChessUiState> = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                if (!models.loadSaved()) forgetModel()
            } catch (e: ModelException) {
                forgetModel()
                show(e.message)
            }
            mutable.update { it.copy(busy = false) }
            refresh()
            startAi()
        }
    }

    fun tap(index: Int) {
        val current = state.value
        if (current.busy || current.thinking || current.gameOverText != null || current.promotionPending) return
        if (current.vsAi && !isHumanTurn()) return
        val from = current.selected
        if (from != null && index in current.targets) {
            val start = square(from)
            val end = square(index)
            if (game.getPiece(start).pieceType == PieceType.PAWN && (end.y == 0 || end.y == 7)) {
                pending = start to end
                mutable.update { it.copy(promotionPending = true) }
            } else {
                apply(Move(start, end))
            }
            return
        }
        val targets = game.getLegalMoves(square(index)).map { index(it.to) }.toSet()
        mutable.update { it.copy(selected = if (targets.isEmpty()) null else index, targets = targets) }
    }

    fun promote(type: PieceType?) {
        val chosen = pending
        pending = null
        mutable.update { it.copy(promotionPending = false, selected = null, targets = emptySet()) }
        if (chosen != null && type != null) apply(Move(chosen.first, chosen.second, type))
    }

    fun newGame() {
        stopSearch()
        moves.clear()
        game = ChessGame()
        refresh()
        startAi()
    }

    fun undo() {
        if (moves.isEmpty()) return
        stopSearch()
        moves.removeAt(moves.lastIndex)
        rebuild()
        if (state.value.vsAi && !isHumanTurn() && moves.isNotEmpty()) {
            moves.removeAt(moves.lastIndex)
            rebuild()
        }
        refresh()
        startAi()
    }

    fun flip() = mutable.update { it.copy(flipped = !it.flipped) }

    fun cancelAi() {
        stopSearch()
        mutable.update { it.copy(canResumeAi = true, status = "Pencarian AI dihentikan") }
    }

    fun resumeAi() = startAi()

    fun setOpponent(vsAi: Boolean, humanWhite: Boolean) {
        stopSearch()
        prefs.edit().putBoolean("vsAi", vsAi).putBoolean("humanWhite", humanWhite).apply()
        mutable.update { it.copy(vsAi = vsAi, humanWhite = humanWhite, flipped = vsAi && !humanWhite) }
        refresh()
        startAi()
    }

    fun setDepth(depth: Int) = changeSetting { prefs.edit().putInt("depth", depth).apply(); it.copy(depth = depth) }

    fun setRandomize(on: Boolean) = changeSetting { prefs.edit().putBoolean("randomize", on).apply(); it.copy(randomize = on) }

    fun setUseCustom(on: Boolean) = changeSetting { prefs.edit().putBoolean("custom", on).apply(); it.copy(useCustomModel = on) }

    fun importModel(uri: Uri) = modelTask {
        val name = models.import(uri)
        prefs.edit().putString("modelName", name).putBoolean("custom", true).apply()
        mutable.update { it.copy(modelName = name, useCustomModel = true, message = "Model $name berhasil dimuat") }
    }

    fun deleteModel() = modelTask {
        models.delete()
        forgetModel()
        show("Model kustom dihapus, kembali ke evaluasi bawaan")
    }

    fun runDiagnostics() = modelTask {
        val report = models.diagnostics()
        mutable.update { it.copy(diagnostics = report) }
    }

    fun closeDiagnostics() = mutable.update { it.copy(diagnostics = null) }

    fun closeGameOver() = mutable.update { it.copy(showGameOver = false) }

    fun clearMessage() = show(null)

    fun fen(): String = game.fen

    fun pgn(): String {
        val result = when (game.gameResult?.chessGameResultType) {
            ChessGameResultType.WHITE_WINS -> "1-0"
            ChessGameResultType.BLACK_WINS -> "0-1"
            ChessGameResultType.DRAW -> "1/2-1/2"
            null -> "*"
        }
        return "[Event \"Catur AI\"]\n[Result \"$result\"]\n\n${moveText()} $result".trim()
    }

    override fun onCleared() {
        stopSearch()
        models.close()
    }

    private fun changeSetting(change: (ChessUiState) -> ChessUiState) {
        val wasThinking = state.value.thinking
        stopSearch()
        mutable.update(change)
        if (wasThinking) startAi()
    }

    /** Operasi model: hentikan AI dulu, jalankan, lalu lanjutkan bila giliran AI. */
    private fun modelTask(block: suspend () -> Unit) {
        if (state.value.busy) return
        stopSearch()
        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: ModelException) {
                show(e.message)
            }
            mutable.update { it.copy(busy = false) }
            startAi()
        }
    }

    private fun apply(move: Move) {
        game.playMove(move)
        moves.add(move)
        refresh()
        startAi()
    }

    private fun startAi() {
        val current = state.value
        if (!current.vsAi || current.busy || current.thinking || current.gameOverText != null || isHumanTurn()) return
        mutable.update { it.copy(thinking = true, canResumeAi = false, selected = null, targets = emptySet(), status = "AI sedang berpikir...") }
        val snapshot = game.clone()
        val useModel = current.useCustomModel && current.modelName != null
        searchJob = viewModelScope.launch {
            try {
                val engine = ChessSearchEngine { board ->
                    if (useModel) models.evaluate(board) else BuiltInEvaluator.evaluate(board)
                }
                val move = withContext(Dispatchers.Default) {
                    engine.findBestMove(snapshot, current.depth, current.randomize)
                }
                mutable.update { it.copy(thinking = false) }
                if (move != null) apply(move)
            } catch (e: ModelException) {
                mutable.update { it.copy(thinking = false, canResumeAi = true, message = e.message) }
            } catch (e: OutOfMemoryError) {
                mutable.update { it.copy(thinking = false, canResumeAi = true, message = "Memori tidak cukup, kurangi kedalaman AI") }
            }
        }
    }

    private fun stopSearch() {
        searchJob?.cancel()
        searchJob = null
        pending = null
        mutable.update { it.copy(thinking = false, canResumeAi = false, promotionPending = false) }
    }

    private fun rebuild() {
        game = ChessGame()
        moves.forEach { game.playMove(it) }
    }

    private fun isHumanTurn() = (game.sideToMove == Side.WHITE) == state.value.humanWhite

    private fun square(index: Int): Square = Square.fromCoordinates(index % 8, 7 - index / 8)

    private fun index(square: Square): Int = (7 - square.y) * 8 + square.x

    private fun moveText(): String = game.getNotationList(NotationType.SAN)
        .chunked(2)
        .mapIndexed { i, pair -> "${i + 1}. ${pair.joinToString(" ")}" }
        .joinToString(" ")

    private fun refresh() {
        val cells = String(FenEncoder.squares(game.fen))
        val result = game.gameResult
        val white = game.sideToMove == Side.WHITE
        val side = if (white) "Putih" else "Hitam"
        val inCheck = game.isKingAttacked
        val over = result?.let {
            when (it.chessGameResultType) {
                ChessGameResultType.WHITE_WINS -> "Skakmat! Putih menang"
                ChessGameResultType.BLACK_WINS -> "Skakmat! Hitam menang"
                else -> "Remis: " + when (it.drawType) {
                    DrawType.STALE_MATE -> "stalemate"
                    DrawType.THREEFOLD_REPETITION -> "posisi berulang 3 kali"
                    DrawType.FIFTY_MOVE_RULE -> "aturan 50 langkah"
                    DrawType.INSUFFICIENT_MATERIAL -> "materi tidak cukup"
                    null -> "seri"
                }
            }
        }
        val last = moves.lastOrNull()
        mutable.update {
            it.copy(
                cells = cells,
                selected = null,
                targets = emptySet(),
                lastMove = if (last == null) emptySet() else setOf(index(last.from), index(last.to)),
                checkSquare = if (inCheck) cells.indexOf(if (white) 'K' else 'k') else null,
                status = over ?: if (inCheck) "Skak! Giliran $side" else "Giliran $side",
                history = moveText(),
                gameOverText = over,
                showGameOver = over != null,
            )
        }
    }

    private fun forgetModel() {
        prefs.edit().remove("modelName").putBoolean("custom", false).apply()
        mutable.update { it.copy(modelName = null, useCustomModel = false) }
    }

    private fun show(message: String?) = mutable.update { it.copy(message = message) }
}
