package com.puzzles

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val MAX_ZOOM = 2f

private fun clampPan(pan: Offset, zoom: Float, boardWidth: Float, boardHeight: Float): Offset {
    if (zoom <= 1f)
        return Offset.Zero
    val maxPanX = boardWidth * (zoom - 1f) / 2f
    val maxPanY = boardHeight * (zoom - 1f) / 2f
    return Offset(pan.x.coerceIn(-maxPanX, maxPanX), pan.y.coerceIn(-maxPanY, maxPanY))
}

@Composable
fun PuzzleGameScreen(
    board: GameBoard?,
    onPrepareBoard: (boardWidth: Float, boardHeight: Float) -> Unit,
    onBoardChanged: () -> Unit,
    onExitClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Системная кнопка/жест "Назад" возвращает на экран настроек
    BackHandler(onBack = onExitClick)

    WoodBackground(modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFB4B4B4))
    ) {
        val boardWidth = constraints.maxWidth.toFloat()
        val boardHeight = constraints.maxHeight.toFloat()


        LaunchedEffect(boardWidth, boardHeight) {
            if (boardWidth > 0f && boardHeight > 0f) {
                onPrepareBoard(boardWidth, boardHeight)
            }
        }

        val pieces = board?.pieces ?: mutableListOf()
        var redrawTrigger by remember { mutableIntStateOf(0) }

        var zoom by remember(board) { mutableFloatStateOf(1f) }
        var pan by remember(board) { mutableStateOf(Offset.Zero) }
        var isZooming by remember(board) { mutableStateOf(false) }

        val isCompleted = pieces.isNotEmpty() && pieces.map { it.groupId }.distinct().size == 1

        val boardCenter = Offset(boardWidth / 2f, boardHeight / 2f)

        fun screenToBoard(screenPos: Offset): Offset {
            return Offset(
                (screenPos.x - pan.x - boardCenter.x) / zoom + boardCenter.x,
                (screenPos.y - pan.y - boardCenter.y) / zoom + boardCenter.y
            )
        }

        // Проверка видимости кусочка на экране с учетом zoom и pan
        fun isPieceVisible(piece: PuzzlePiece): Boolean {
            if (boardWidth <= 0f || boardHeight <= 0f) return true
            val topLeft = screenToBoard(Offset.Zero)
            val bottomRight = screenToBoard(Offset(boardWidth, boardHeight))
            val left = piece.currentX - piece.pad
            val top = piece.currentY - piece.pad
            val right = left + piece.image.width
            val bottom = top + piece.image.height
            return right >= topLeft.x && left <= bottomRight.x &&
                    bottom >= topLeft.y && top <= bottomRight.y
        }

        // Поэтапное фоновое перерисовывание фаски после окончания жеста зума
        LaunchedEffect(board, isZooming, zoom) {
            if (isZooming || pieces.isEmpty()) return@LaunchedEffect

            val targetZoom = zoom
            pieces.forEach { piece ->
                if (abs(piece.renderedZoom - targetZoom) / targetZoom > 0.08f) {
                    piece.needsRedraw = true
                }
            }

            val batchSize = 10
            while (true) {
                val dirtyPieces = pieces.filter { it.needsRedraw }
                if (dirtyPieces.isEmpty()) break

                // В первую очередь перерисовываем детали в видимой зоне экрана
                val batch = dirtyPieces
                    .sortedByDescending { isPieceVisible(it) }
                    .take(batchSize)

                withContext(Dispatchers.Default) {
                    batch.forEach { piece ->
                        piece.bakeBevel(targetZoom)
                    }
                }

                redrawTrigger++
                delay(16L)
            }
        }

        fun bringGroupToFront(offset: Offset): Int? {
            val hit = pieces.lastOrNull { it.contains(offset.x, offset.y) } ?: return null
            val groupId = hit.groupId
            val groupPieces = pieces.filter { it.groupId == groupId }
            pieces.removeAll(groupPieces)
            pieces.addAll(groupPieces)
            redrawTrigger++
            return groupId
        }

        fun moveGroup(groupId: Int, delta: Offset) {
            val groupPieces = pieces.filter { it.groupId == groupId }
            if (groupPieces.isEmpty()) return

            val minX = groupPieces.minOf { it.currentX }
            val minY = groupPieces.minOf { it.currentY }
            val maxX = groupPieces.maxOf { it.currentX + it.baseWidth }
            val maxY = groupPieces.maxOf { it.currentY + it.baseHeight }

            val peekX = minOf(65f, groupPieces.first().baseWidth * 0.4f)
            val peekY = minOf(65f, groupPieces.first().baseHeight * 0.4f)

            val clampedDx = delta.x.coerceIn(peekX - maxX, (boardWidth - peekX) - minX)
            val clampedDy = delta.y.coerceIn(peekY - maxY, (boardHeight - peekY) - minY)

            groupPieces.forEach { piece ->
                piece.currentX += clampedDx
                piece.currentY += clampedDy
            }
        }

        var activeGroupId by remember { mutableStateOf<Int?>(null) }

        val pieceShadowPaint = remember {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.FILL
                color = android.graphics.Color.argb(190, 0, 0, 0)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(board) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startGroupId = bringGroupToFront(screenToBoard(down.position))
                        var dragGroupId = startGroupId
                        activeGroupId = startGroupId

                        var pastSlop = false
                        var prevCentroid: Offset? = null
                        var prevDistance = 0f
                        var lastSingle: Offset? = null
                        // Опорная точка для перемещения поля одним пальцем по пустому месту
                        var singleStartPos: Offset? = if (startGroupId == null) down.position else null
                        var hadMultiTouch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                hadMultiTouch = true
                                isZooming = true
                                // Два пальца: зум и сдвиг. Перетаскивание детали прекращаем
                                if (dragGroupId != null) {
                                    dragGroupId = null
                                    activeGroupId = null
                                }
                                lastSingle = null
                                singleStartPos = null

                                val centroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } /
                                        pressed.size.toFloat()
                                val distance = pressed.fold(0f) { acc, c ->
                                    acc + (c.position - centroid).getDistance()
                                } / pressed.size

                                val prevC = prevCentroid
                                if (prevC != null && prevDistance > 0f) {
                                    val scaleFactor = if (distance > 0f) distance / prevDistance else 1f
                                    val newZoom = (zoom * scaleFactor).coerceIn(1f, MAX_ZOOM)
                                    val ratio = newZoom / zoom
                                    // Точка поля под центром пальцев остаётся на месте
                                    val anchoredPan = Offset(
                                        centroid.x - boardCenter.x -
                                                (prevC.x - boardCenter.x - pan.x) * ratio,
                                        centroid.y - boardCenter.y -
                                                (prevC.y - boardCenter.y - pan.y) * ratio
                                    )
                                    zoom = newZoom
                                    pan = clampPan(anchoredPan, newZoom, boardWidth, boardHeight)
                                }
                                prevCentroid = centroid
                                prevDistance = distance
                                pressed.forEach { it.consume() }
                                redrawTrigger++
                            } else {
                                val change = pressed.first()
                                prevCentroid = null
                                prevDistance = 0f
                                val prev = lastSingle
                                lastSingle = change.position

                                if (dragGroupId != null && prev != null) {
                                    // 1. Перетаскивание группы кусочков пазла
                                    if (!pastSlop &&
                                        (change.position - down.position).getDistance() > touchSlop
                                    ) {
                                        pastSlop = true
                                    }
                                    if (pastSlop) {
                                        moveGroup(dragGroupId, (change.position - prev) / zoom)
                                        change.consume()
                                        redrawTrigger++
                                    }
                                } else if (dragGroupId == null && zoom > 1f && !hadMultiTouch) {
                                    // 2. Перемещение игрового поля одним пальцем по пустому месту при zoom > 1
                                    val anchor = singleStartPos ?: change.position.also { singleStartPos = it }
                                    if (!pastSlop && (change.position - anchor).getDistance() > touchSlop) {
                                        pastSlop = true
                                    }
                                    if (pastSlop && prev != null) {
                                        val delta = change.position - prev
                                        pan = clampPan(pan + delta, zoom, boardWidth, boardHeight)
                                        change.consume()
                                        redrawTrigger++
                                    }
                                }
                            }
                        }

                        if (isZooming) {
                            isZooming = false
                        }

                        if (dragGroupId != null && pastSlop) {
                            val trackedPiece = pieces.firstOrNull { it.groupId == dragGroupId }
                            tryMergeGroups(pieces, dragGroupId)
                            val actualGroupId = trackedPiece?.groupId ?: dragGroupId
                            val finalGroup = pieces.filter { it.groupId == actualGroupId }
                            if (finalGroup.isNotEmpty()) {
                                val anchor = finalGroup.minBy { it.row * 1000 + it.col }
                                val baseX = kotlin.math.round(anchor.currentX)
                                val baseY = kotlin.math.round(anchor.currentY)
                                finalGroup.forEach { p ->
                                    p.currentX = baseX + (p.col - anchor.col) * p.baseWidth
                                    p.currentY = baseY + (p.row - anchor.row) * p.baseHeight
                                }
                            }
                            onBoardChanged()
                        }
                        activeGroupId = null
                        redrawTrigger++
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION")
            redrawTrigger

            if (pieces.isEmpty()) return@Canvas

            pieceShadowPaint.maskFilter = BlurMaskFilter(16f / zoom, BlurMaskFilter.Blur.NORMAL)

            fun drawPieceImage(piece: PuzzlePiece) {
                if (!isPieceVisible(piece)) return
                drawImage(
                    image = piece.image,
                    topLeft = Offset(piece.currentX - piece.pad, piece.currentY - piece.pad)
                )
            }

            fun drawPieceShadow(piece: PuzzlePiece) {
                if (!isPieceVisible(piece)) return
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val save = native.save()
                    native.translate(piece.currentX - piece.pad, piece.currentY - piece.pad)
                    native.drawPath(piece.path, pieceShadowPaint)
                    native.restoreToCount(save)
                }
            }

            withTransform({
                translate(pan.x, pan.y)
                scale(zoom, zoom, pivot = center)
            }) {
                pieces.filter { it.groupId != activeGroupId }.forEach { piece ->
                    drawPieceImage(piece)
                }

                val activePieces = pieces.filter { it.groupId == activeGroupId }
                if (activePieces.isNotEmpty()) {
                    activePieces.forEach { drawPieceShadow(it) }
                    activePieces.forEach { piece ->
                        drawPieceImage(piece)
                    }
                }
            }
        }

        // Плашка победы (появляется только когда все куски объединились в одну группу)
        if (isCompleted) {
            val darkWoodBg = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF4E342E),
                    Color(0xFF3E2723),
                    Color(0xFF2C1810)
                )
            )
            val lightWoodText = Color(0xFFE6CCB2)
            val borderDark = Color(0xFF1B0F0A)

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .shadow(elevation = 14.dp, shape = RectangleShape)
                    .background(brush = darkWoodBg, shape = RectangleShape)
                    .border(width = 2.dp, color = borderDark, shape = RectangleShape)
                    // Объемная фаска по краю таблички
                    .drawWithContent {
                        drawContent()
                        val stroke = 2.dp.toPx()
                        drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, 0f), Offset(size.width, 0f), stroke)
                        drawLine(Color.White.copy(alpha = 0.20f), Offset(0f, 0f), Offset(0f, size.height), stroke)
                        drawLine(Color.Black.copy(alpha = 0.5f), Offset(0f, size.height), Offset(size.width, size.height), stroke)
                        drawLine(Color.Black.copy(alpha = 0.5f), Offset(size.width, 0f), Offset(size.width, size.height), stroke)
                    }
                    .padding(6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = lightWoodText.copy(alpha = 0.4f),
                            shape = RectangleShape
                        )
                        .padding(horizontal = 32.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.victory_title), // "ПАЗЛ СОБРАН!",
                        color = lightWoodText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    WoodPlaqueButton(
                        text = stringResource(R.string.btn_to_menu), // "В меню",
                        icon = stringResource(R.string.icon_to_menu), // "🏠",
                        onClick = onExitClick,
                        isPrimary = true
                    )
                }
            }
        }
    }
}
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PuzzleGamePreview() {
    val board = remember {
        val testBitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.parseColor("#03DAC5"))
        }
        val config = PuzzleConfig(
            bitmap = testBitmap,
            cols = 3,
            rows = 3,
            tabShape = TabShape.TEARDROP
        )
        val pieces = generatePuzzle(config, 1080f, 1920f)
        pieces.forEach { it.groupId = 0 }
        GameBoard(config, 1080f, 1920f, pieces.toMutableList())
    }
    MaterialTheme {
        PuzzleGameScreen(
            board = board,
            onPrepareBoard = { _, _ -> },
            onBoardChanged = {},
            onExitClick = {}
        )
    }
}
