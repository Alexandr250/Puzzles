package com.puzzles

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource

@Composable
fun PuzzleGameScreen(
    config: PuzzleConfig,
    onExitClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialSelectedIndex: Int? = null,
    initialCompleted: Boolean = false
) {
    // Системная кнопка/жест "Назад" возвращает на экран настроек
    BackHandler(onBack = onExitClick)

    val pieces = remember { mutableStateListOf<PuzzlePiece>() }
    var activeGroupId by remember { mutableStateOf<Int?>(null) }
    var redrawTrigger by remember { mutableIntStateOf(0) }

    // Пазл собран, когда все кусочки принадлежат одной общей группе
    val isCompleted = pieces.isNotEmpty() && pieces.map { it.groupId }.distinct().size == 1

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFB4B4B4))
    ) {
        val boardWidth = constraints.maxWidth.toFloat()
        val boardHeight = constraints.maxHeight.toFloat()

        LaunchedEffect(config, boardWidth, boardHeight) {
            if (boardWidth > 0 && boardHeight > 0 && pieces.isEmpty()) {
                pieces.addAll(generatePuzzle(config, boardWidth, boardHeight))

                // Если передан индекс для превью — выделяем этот кусочек и поднимаем наверх
                if (initialSelectedIndex != null && initialSelectedIndex in pieces.indices) {
                    val targetPiece = pieces[initialSelectedIndex]
                    activeGroupId = targetPiece.groupId
                    pieces.remove(targetPiece)
                    pieces.add(targetPiece)
                    redrawTrigger++
                }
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

        val woodBrush = rememberWoodBackgroundBrush()

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { offset ->
                            bringGroupToFront(offset)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            activeGroupId = bringGroupToFront(offset)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val currentGroupId = activeGroupId ?: return@detectDragGestures
                            val groupPieces = pieces.filter { it.groupId == currentGroupId }
                            if (groupPieces.isEmpty()) return@detectDragGestures

                            // Вычисляем границы всей группы, чтобы не вытащить её за пределы экрана
                            val minX = groupPieces.minOf { it.currentX }
                            val minY = groupPieces.minOf { it.currentY }
                            val maxX = groupPieces.maxOf { it.currentX + it.baseWidth }
                            val maxY = groupPieces.maxOf { it.currentY + it.baseHeight }

                            val singlePiece = groupPieces.first()
                            val peekX = minOf(65f, singlePiece.baseWidth * 0.4f)
                            val peekY = minOf(65f, singlePiece.baseHeight * 0.4f)

                            val minAllowedDx = peekX - maxX
                            val maxAllowedDx = (boardWidth - peekX) - minX

                            val minAllowedDy = peekY - maxY
                            val maxAllowedDy = (boardHeight - peekY) - minY

                            val clampedDx = dragAmount.x.coerceIn(minAllowedDx, maxAllowedDx)
                            val clampedDy = dragAmount.y.coerceIn(minAllowedDy, maxAllowedDy)

                            groupPieces.forEach { piece ->
                                piece.currentX += clampedDx
                                piece.currentY += clampedDy
                            }
                            redrawTrigger++
                        },
                        onDragEnd = {
                            val currentGroupId = activeGroupId
                            if (currentGroupId != null) {
                                val merged = tryMergeGroups(pieces, currentGroupId)
                                if (merged) {
                                    val groupSizes = pieces.groupingBy { it.groupId }.eachCount()
                                    /*val sorted = pieces.sortedByDescending { groupSizes[it.groupId] ?: 1 }
                                    pieces.clear()
                                    pieces.addAll(sorted)*/
                                }
                            }
                            activeGroupId = null
                            redrawTrigger++
                        },
                        onDragCancel = {
                            activeGroupId = null
                            redrawTrigger++
                        }
                    )
                }
        ) {
            // 1. Рисуем фактуру коврика на весь экран
            drawRect(brush = woodBrush)

            // 2. Добавляем мягкий эффект "настольной лампы" (светлее в центре, темнее по краям)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.35f)
                    ),
                    center = center,
                    radius = maxOf(size.width, size.height) * 0.75f
                )
            )

            @Suppress("UNUSED_EXPRESSION")
            redrawTrigger

            if (pieces.isNotEmpty()) {
                // Словарь для быстрой проверки, есть ли у кусочка склеенный сосед со стороны
                val pieceMap = pieces.associateBy { it.row to it.col }

                // 1. Сначала рисуем все НЕАКТИВНЫЕ кусочки и их тонкие внешние границы
                pieces.filter { it.groupId != activeGroupId }.forEach { piece ->
                    drawImage(
                        image = piece.image,
                        dstOffset = IntOffset(
                            (piece.currentX - piece.pad).roundToInt(),
                            (piece.currentY - piece.pad).roundToInt()
                        )
                    )
                }

                val activePieces = pieces.filter { it.groupId == activeGroupId }
                if (activePieces.isNotEmpty()) {
                    val shadowOffsetX = 10f
                    val shadowOffsetY = 14f

                    activePieces.forEach { piece ->
                        drawImage(
                            image = piece.shadowImage,
                            dstOffset = IntOffset(
                                (piece.currentX - piece.pad - piece.shadowPadding).roundToInt(),
                                (piece.currentY - piece.pad - piece.shadowPadding).roundToInt()
                            )
                        )
                    }
                    activePieces.forEach { piece ->
                        drawImage(
                            image = piece.image,
                            dstOffset = IntOffset(
                                (piece.currentX - piece.pad).roundToInt(),
                                (piece.currentY - piece.pad).roundToInt()
                            )
                        )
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PuzzleGamePreview() {
    val testBitmap = remember {
        Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.parseColor("#03DAC5"))
        }
    }
    MaterialTheme {
        PuzzleGameScreen(
            config = PuzzleConfig(
                bitmap = testBitmap,
                cols = 3,
                rows = 3,
                tabShape = TabShape.TEARDROP // <-- Укажите любую форму: TRIANGLE, SQUARE_TAB, SEMICIRCLE или TEARDROP
            ),
            onExitClick = {},
            initialSelectedIndex = 0,
            initialCompleted = true
        )
    }
}