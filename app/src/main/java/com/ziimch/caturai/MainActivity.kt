package com.ziimch.caturai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val viewModel: ChessViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CaturTheme {
                Surface(Modifier.fillMaxSize()) { ChessScreen(viewModel) }
            }
        }
    }
}

@Composable
private fun ChessScreen(viewModel: ChessViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importModel(uri)
    }

    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(state.status, style = MaterialTheme.typography.titleLarge)
        Text(
            if (!state.vsAi) "Mode 2 Pemain"
            else "AI: ${if (state.useCustomModel) state.modelName else "Evaluasi Bawaan"}, ${state.depth} ply",
        )
        if (state.thinking || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ChessBoard(state, viewModel::tap)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action("Game Baru", onClick = viewModel::newGame)
            Action("Undo", state.history.isNotEmpty(), viewModel::undo)
            Action("Putar", onClick = viewModel::flip)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action("Salin PGN") { clipboard.setText(AnnotatedString(viewModel.pgn())) }
            Action("Salin FEN") { clipboard.setText(AnnotatedString(viewModel.fen())) }
        }
        if (state.thinking) OutlinedButton(onClick = viewModel::cancelAi) { Text("Hentikan AI") }
        if (state.canResumeAi) OutlinedButton(onClick = viewModel::resumeAi) { Text("Lanjutkan AI") }
        Button(onClick = { viewModel.clearMessage(); showSettings = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Pengaturan AI & Model")
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Riwayat langkah", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
            Text(state.history.ifEmpty { "Belum ada langkah" })
        }
    }

    if (showSettings) {
        SettingsDialog(state, viewModel, onUpload = { picker.launch(arrayOf("*/*")) }, onDismiss = { showSettings = false })
    }
    state.diagnostics?.let { report ->
        DiagnosticsDialog(report, { clipboard.setText(AnnotatedString(report)) }, viewModel::closeDiagnostics)
    }
    if (state.promotionPending) PromotionDialog(viewModel::promote)
    val over = state.gameOverText
    if (over != null && state.showGameOver) GameOverDialog(over, viewModel::newGame, viewModel::closeGameOver)
}

@Composable
private fun RowScope.Action(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f)) { Text(label, maxLines = 1) }
}
