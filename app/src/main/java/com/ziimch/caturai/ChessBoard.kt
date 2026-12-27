package com.ziimch.caturai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ChessBoard(state: ChessUiState, onTap: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val cell = maxWidth / 8
        Column {
            for (viewRow in 0..7) {
                Row {
                    for (viewCol in 0..7) {
                        val index = if (state.flipped) 63 - (viewRow * 8 + viewCol) else viewRow * 8 + viewCol
                        BoardSquare(state, index, cell, viewRow == 7, viewCol == 0, onTap)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardSquare(
    state: ChessUiState, index: Int, cell: Dp, showFile: Boolean, showRank: Boolean, onTap: (Int) -> Unit,
) {
    val light = (index / 8 + index % 8) % 2 == 0
    val labelColor = if (light) DarkSquare else LightSquare
    val labelSize = with(LocalDensity.current) { (cell * 0.22f).toSp() }
    val piece = state.cells[index]
    Box(
        Modifier.size(cell)
            .background(if (light) LightSquare else DarkSquare)
            .background(if (index in state.lastMove) LastMoveColor else Color.Transparent)
            .background(if (index == state.selected) SelectedColor else Color.Transparent)
            .background(if (index == state.checkSquare) CheckColor else Color.Transparent)
            .clickable { onTap(index) },
        contentAlignment = Alignment.Center,
    ) {
        if (piece != ' ') PieceGlyph(piece, cell)
        if (index in state.targets) {
            if (piece == ' ') {
                Box(Modifier.size(cell * 0.3f).background(Color(0x99205020), CircleShape))
            } else {
                Box(Modifier.fillMaxSize().padding(2.dp).border(3.dp, Color(0xCC205020), CircleShape))
            }
        }
        if (showRank) {
            Text("${8 - index / 8}", color = labelColor, fontSize = labelSize, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp))
        }
        if (showFile) {
            Text("${'a' + index % 8}", color = labelColor, fontSize = labelSize, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp))
        }
    }
}

@Composable
private fun PieceGlyph(piece: Char, cell: Dp) {
    // \uFE0E meminta tampilan teks, bukan emoji
    val glyph = when (piece.lowercaseChar()) {
        'k' -> "♚"
        'q' -> "♛"
        'r' -> "♜"
        'b' -> "♝"
        'n' -> "♞"
        else -> "♟"
    } + "\uFE0E"
    val white = piece.isUpperCase()
    val size = with(LocalDensity.current) { (cell * 0.72f).toSp() }
    Box(contentAlignment = Alignment.Center) {
        Text(
            glyph,
            style = TextStyle(
                color = if (white) Color(0xFFFFFFFF) else Color(0xFF151515),
                fontSize = size,
                shadow = Shadow(if (white) Color.Black else Color(0x66FFFFFF), Offset(1f, 2f), 4f),
            ),
        )
        if (white) {
            Text(glyph, style = TextStyle(color = Color(0xFF222222), fontSize = size, drawStyle = Stroke(width = 2f)))
        }
    }
}
