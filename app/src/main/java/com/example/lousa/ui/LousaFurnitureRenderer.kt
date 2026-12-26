package com.example.lousa.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lousa.model.BoardFurnitureUiState
import com.example.lousa.model.FurnitureType

private val CoherentMint = Color(0xFF34D399)
private val PendingAmber = Color(0xFFF59E0B)
private val SelectedTeal = Color(0xFF2DD4BF)

/**
 * Desenha um móvel 2D em planta baixa com acabamento arquitetônico e o nome da tarefa escrito nele.
 */
@Composable
fun LousaFurniturePiece(
    item: BoardFurnitureUiState,
    isSelected: Boolean,
    isUnlockedToMove: Boolean,
    modifier: Modifier = Modifier,
) {
    val borderColor = when {
        item.isCoherent && item.isRevealed -> CoherentMint
        isSelected && item.isRevealed -> SelectedTeal
        item.isRevealed && !isUnlockedToMove -> Color(0xFF475569)
        item.isRevealed -> PendingAmber.copy(alpha = 0.85f)
        else -> Color.Transparent
    }
    val elevation = if (item.isRevealed) (if (isSelected) 14.dp else 6.dp) else 0.dp

    Box(
        modifier = modifier
            .shadow(elevation, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (item.isRevealed) 1.5.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Arte vetorial top-down do móvel
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (item.furnitureType) {
                FurnitureType.SOFA -> drawSofa()
                FurnitureType.TV -> drawTvConsole()
                FurnitureType.TABLE -> drawTable()
                FurnitureType.CHAIR -> drawChair()
                FurnitureType.FRIDGE -> drawFridge()
                FurnitureType.BED -> drawBed()
                FurnitureType.NIGHTSTAND -> drawNightstand()
                FurnitureType.STOVE -> drawStove()
                FurnitureType.DESK -> drawDesk()
                FurnitureType.LAMP -> drawLamp()
            }
        }

        // Nome da tarefa escrito diretamente no móvel
        if (item.isRevealed || item.revealRatio > 0.25f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xC2090D14))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Selo de tarefa concluída (somente quando coerente espacialmente)
        if (item.isCompleted && item.isRevealed) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(CoherentMint),
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Organizado com coerência",
                    tint = Color(0xFF042F2E),
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

/**
 * Renderiza um móvel-tarefa da nova Lousa sem desenho livre:
 * - Quando concluída, fica levemente apagada (alpha reduzido) + selo verde V.
 * - Quando o cronômetro está rodando, exibe o tempo ao vivo EM CIMA do móvel.
 * - Quando parada (não iniciada e não concluída), exibe o tempo negativo parado discreto.
 * - Quando faz parte de uma área coerente, recebe borda verde/teal destacada.
 */
@Composable
fun FurnitureTaskPiece(
    item: com.example.lousa.model.FurnitureTaskState,
    isCoherent: Boolean,
    isSelected: Boolean,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val contentAlpha = if (item.isCompleted) 0.46f else 1f
    val borderColor = when {
        isSelected && item.isRevealed -> SelectedTeal
        item.isTimerRunning && item.isRevealed -> Color(0xFF22C55E)
        isCoherent && item.isRevealed -> CoherentMint
        item.isRevealed && !item.isCompleted -> PendingAmber.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val elevation = if (item.isRevealed) {
        when {
            isSelected -> 16.dp
            item.isCompleted -> 2.dp
            else -> 7.dp
        }
    } else {
        0.dp
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        // Cronômetro ativo em cima do móvel (ou selo negativo quando parado)
        if (item.isRevealed) {
            if (item.isTimerRunning) {
                val elapsed = item.currentElapsedMs(nowMs)
                Box(
                    modifier = Modifier
                        .padding(bottom = 2.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xE6065F46))
                        .border(1.dp, Color(0xFF34D399), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = com.example.lousa.model.formatLousaDuration(elapsed),
                        color = Color(0xFFECFDF5),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else if (!item.isCompleted) {
                val idleMs = item.idleDurationMs(nowMs)
                if (idleMs >= 1_000L) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 2.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xD9450A0A))
                            .border(1.dp, Color(0xFFF87171).copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = com.example.lousa.model.formatShortNegativeIdle(idleMs),
                            color = Color(0xFFFECACA),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Corpo visual do móvel
        Box(
            modifier = Modifier
                .size(
                    width = item.furnitureType.widthDp.dp,
                    height = item.furnitureType.heightDp.dp,
                )
                .shadow(elevation, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (item.isRevealed) (if (isSelected || item.isTimerRunning) 2.2.dp else 1.5.dp) else 0.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(12.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier.fillMaxSize(),
            ) {
                when (item.furnitureType) {
                    FurnitureType.SOFA -> drawSofa()
                    FurnitureType.TV -> drawTvConsole()
                    FurnitureType.TABLE -> drawTable()
                    FurnitureType.CHAIR -> drawChair()
                    FurnitureType.FRIDGE -> drawFridge()
                    FurnitureType.BED -> drawBed()
                    FurnitureType.NIGHTSTAND -> drawNightstand()
                    FurnitureType.STOVE -> drawStove()
                    FurnitureType.DESK -> drawDesk()
                    FurnitureType.LAMP -> drawLamp()
                }
            }

            // Véu sutil quando concluída para dar visual "um pouco apagado"
            if (item.isCompleted && item.isRevealed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x880B1120)),
                )
            }

            // Nome da tarefa escrito no móvel
            if (item.isRevealed || item.revealRatio > 0.2f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xC9090D14).copy(alpha = 0.78f * contentAlpha))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = item.title,
                        color = Color.White.copy(alpha = contentAlpha),
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Check discreto no canto quando concluída
            if (item.isCompleted && item.isRevealed) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(CoherentMint.copy(alpha = 0.9f)),
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Tarefa concluída",
                        tint = Color(0xFF042F2E),
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSofa() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF0F766E), Color(0xFF0B524E))),
        cornerRadius = CornerRadius(12f, 12f),
    )
    // Encosto traseiro
    drawRoundRect(
        color = Color(0xFF14B8A6).copy(alpha = 0.55f),
        topLeft = Offset(w * 0.06f, h * 0.06f),
        size = Size(w * 0.88f, h * 0.24f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Braços laterais
    drawRoundRect(
        color = Color(0xFF115E59),
        topLeft = Offset(w * 0.03f, h * 0.14f),
        size = Size(w * 0.12f, h * 0.78f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    drawRoundRect(
        color = Color(0xFF115E59),
        topLeft = Offset(w * 0.85f, h * 0.14f),
        size = Size(w * 0.12f, h * 0.78f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Divisórias das almofadas
    drawLine(Color(0x66042F2E), Offset(w * 0.39f, h * 0.32f), Offset(w * 0.39f, h * 0.92f), 2f)
    drawLine(Color(0x66042F2E), Offset(w * 0.61f, h * 0.32f), Offset(w * 0.61f, h * 0.92f), 2f)
}

private fun DrawScope.drawTvConsole() {
    val w = size.width
    val h = size.height
    // Rack
    drawRoundRect(
        color = Color(0xFF1E293B),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Tela da TV widescreen
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF0284C7))),
        topLeft = Offset(w * 0.08f, h * 0.18f),
        size = Size(w * 0.84f, h * 0.28f),
        cornerRadius = CornerRadius(5f, 5f),
    )
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(w * 0.10f, h * 0.22f),
        size = Size(w * 0.80f, h * 0.20f),
        cornerRadius = CornerRadius(3f, 3f),
    )
    // LED discreto
    drawCircle(Color(0xFF7DD3FC), radius = 3.5f, center = Offset(w * 0.50f, h * 0.76f))
}

private fun DrawScope.drawTable() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF9A5B25), Color(0xFFC27C3A), Color(0xFF8C4F1E))),
        cornerRadius = CornerRadius(14f, 14f),
    )
    drawRoundRect(
        color = Color(0x33FDE68A),
        topLeft = Offset(w * 0.08f, h * 0.12f),
        size = Size(w * 0.84f, h * 0.76f),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2f),
    )
    // Veios sutis de madeira
    drawLine(Color(0x28451A03), Offset(w * 0.06f, h * 0.35f), Offset(w * 0.94f, h * 0.35f), 2f)
    drawLine(Color(0x28451A03), Offset(w * 0.06f, h * 0.65f), Offset(w * 0.94f, h * 0.65f), 2f)
}

private fun DrawScope.drawChair() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF78350F),
        cornerRadius = CornerRadius(12f, 12f),
    )
    // Assento
    drawRoundRect(
        color = Color(0xFFE0A458),
        topLeft = Offset(w * 0.14f, h * 0.24f),
        size = Size(w * 0.72f, h * 0.62f),
        cornerRadius = CornerRadius(10f, 10f),
    )
    // Encosto curvo
    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(w * 0.12f, h * 0.08f),
        size = Size(w * 0.76f, h * 0.20f),
        cornerRadius = CornerRadius(8f, 8f),
    )
}

private fun DrawScope.drawFridge() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFF475569))),
        cornerRadius = CornerRadius(10f, 10f),
    )
    // Divisória das portas
    drawLine(Color(0xFF1E293B), Offset(w * 0.08f, h * 0.42f), Offset(w * 0.92f, h * 0.42f), 2.5f)
    // Puxadores
    drawLine(Color(0xFFE2E8F0), Offset(w * 0.80f, h * 0.14f), Offset(w * 0.80f, h * 0.34f), 4f)
    drawLine(Color(0xFFE2E8F0), Offset(w * 0.80f, h * 0.50f), Offset(w * 0.80f, h * 0.82f), 4f)
}

private fun DrawScope.drawBed() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF3B0764),
        cornerRadius = CornerRadius(12f, 12f),
    )
    // Cabeceira
    drawRoundRect(
        color = Color(0xFF5B21B6),
        topLeft = Offset(w * 0.04f, h * 0.04f),
        size = Size(w * 0.92f, h * 0.16f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    // Travesseiros
    drawRoundRect(
        color = Color(0xFFEDE9FE),
        topLeft = Offset(w * 0.12f, h * 0.22f),
        size = Size(w * 0.34f, h * 0.22f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    drawRoundRect(
        color = Color(0xFFEDE9FE),
        topLeft = Offset(w * 0.54f, h * 0.22f),
        size = Size(w * 0.34f, h * 0.22f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Edredom
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))),
        topLeft = Offset(w * 0.08f, h * 0.48f),
        size = Size(w * 0.84f, h * 0.46f),
        cornerRadius = CornerRadius(10f, 10f),
    )
}

private fun DrawScope.drawNightstand() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF5B21B6),
        cornerRadius = CornerRadius(10f, 10f),
    )
    drawRoundRect(
        color = Color(0xFFA78BFA).copy(alpha = 0.35f),
        topLeft = Offset(w * 0.12f, h * 0.14f),
        size = Size(w * 0.76f, h * 0.72f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    // Abajur topo
    drawCircle(
        color = Color(0xFFFDE68A),
        radius = minOf(w, h) * 0.18f,
        center = Offset(w * 0.50f, h * 0.50f),
    )
}

private fun DrawScope.drawStove() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        color = Color(0xFF1F2937),
        cornerRadius = CornerRadius(10f, 10f),
    )
    // 4 bocas
    val centers = listOf(
        Offset(w * 0.28f, h * 0.30f),
        Offset(w * 0.72f, h * 0.30f),
        Offset(w * 0.28f, h * 0.70f),
        Offset(w * 0.72f, h * 0.70f),
    )
    centers.forEachIndexed { idx, c ->
        drawCircle(
            color = if (idx == 0) Color(0xFFF4695A) else Color(0xFF64748B),
            radius = minOf(w, h) * 0.14f,
            center = c,
            style = Stroke(width = 4f),
        )
    }
}

private fun DrawScope.drawDesk() {
    val w = size.width
    val h = size.height
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF0F766E), Color(0xFF115E59))),
        cornerRadius = CornerRadius(10f, 10f),
    )
    // Monitor
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(w * 0.30f, h * 0.14f),
        size = Size(w * 0.40f, h * 0.24f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    // Caderno / teclado
    drawRoundRect(
        color = Color(0xFFCBD5E1).copy(alpha = 0.75f),
        topLeft = Offset(w * 0.32f, h * 0.56f),
        size = Size(w * 0.36f, h * 0.20f),
        cornerRadius = CornerRadius(4f, 4f),
    )
}

private fun DrawScope.drawLamp() {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = minOf(size.width, size.height) * 0.46f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE047), Color(0xFFEAB308).copy(alpha = 0.55f), Color.Transparent),
            center = c,
            radius = r,
        ),
        radius = r,
        center = c,
    )
    drawCircle(color = Color(0xFFFEF08A), radius = r * 0.45f, center = c)
}
