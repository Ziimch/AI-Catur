package com.ziimch.caturai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wolfraam.chessgame.board.PieceType

@Composable
fun PromotionDialog(onChoose: (PieceType?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoose(null) },
        title = { Text("Promosi pion") },
        text = {
            Column {
                listOf(
                    "Menteri" to PieceType.QUEEN, "Benteng" to PieceType.ROOK,
                    "Gajah" to PieceType.BISHOP, "Kuda" to PieceType.KNIGHT,
                ).forEach { (label, type) ->
                    Button(onClick = { onChoose(type) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onChoose(null) }) { Text("Batal") } },
    )
}

@Composable
fun SettingsDialog(state: ChessUiState, viewModel: ChessViewModel, onUpload: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan AI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Mode", style = MaterialTheme.typography.titleSmall)
                Choice("Lawan AI, saya Putih", state.vsAi && state.humanWhite) { viewModel.setOpponent(true, true) }
                Choice("Lawan AI, saya Hitam", state.vsAi && !state.humanWhite) { viewModel.setOpponent(true, false) }
                Choice("2 Pemain", !state.vsAi) { viewModel.setOpponent(false, state.humanWhite) }
                Text("Kedalaman", style = MaterialTheme.typography.titleSmall)
                Choice("1 ply (Cepat)", state.depth == 1) { viewModel.setDepth(1) }
                Choice("2 ply (Seimbang)", state.depth == 2) { viewModel.setDepth(2) }
                Choice("3 ply (Dalam, bisa agak lama)", state.depth == 3) { viewModel.setDepth(3) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Acak Sedikit", Modifier.weight(1f))
                    Switch(checked = state.randomize, onCheckedChange = viewModel::setRandomize)
                }
                Text("Sumber AI", style = MaterialTheme.typography.titleSmall)
                Choice("Evaluasi Bawaan", !state.useCustomModel) { viewModel.setUseCustom(false) }
                Choice("Model Kustom", state.useCustomModel, state.modelName != null) { viewModel.setUseCustom(true) }
                Text("Model: ${state.modelName ?: "belum ada"}")
                if (state.busy) Text("Memproses...")
                state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = onUpload, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Unggah Model .onnx") }
                OutlinedButton(onClick = viewModel::runDiagnostics, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Uji Diagnostik Model")
                }
                if (state.modelName != null) {
                    TextButton(onClick = viewModel::deleteModel, enabled = !state.busy) { Text("Hapus Model Kustom") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    FilterChip(selected = selected, enabled = enabled, onClick = onClick, label = { Text(label) })
}

@Composable
fun DiagnosticsDialog(report: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hasil Diagnostik") },
        text = { Text(report, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        dismissButton = { TextButton(onClick = onCopy) { Text("Salin") } },
    )
}

@Composable
fun GameOverDialog(text: String, onAgain: () -> Unit, onView: () -> Unit) {
    AlertDialog(
        onDismissRequest = onView,
        title = { Text("Permainan selesai") },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onAgain) { Text("Main Lagi") } },
        dismissButton = { TextButton(onClick = onView) { Text("Lihat Papan") } },
    )
}
