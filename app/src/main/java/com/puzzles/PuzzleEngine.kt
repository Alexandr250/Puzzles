package com.puzzles

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

class PuzzlePiece(
    val id: Int,
    val row: Int,
    val col: Int,
    val image: ImageBitmap,
    val shadowImage: ImageBitmap,
    val shadowPadding: Float,
    val baseWidth: Float,   // Ширина базовой ячейки (без ушек)
    val baseHeight: Float,  // Высота базовой ячейки (без ушек)
    val pad: Float,         // Запас холста под выступы со всех сторон
    var currentX: Float,    // Координата X базовой ячейки (без учета pad)
    var currentY: Float,    // Координата Y базовой ячейки (без учета pad)
    var groupId: Int = id
)

fun generatePuzzle(
    config: PuzzleConfig,
    boardWidth: Float,
    boardHeight: Float
): List<PuzzlePiece> {
    val maxPuzzleW = boardWidth * 0.92f
    val maxPuzzleH = boardHeight * 0.92f
    val scale = minOf(
        maxPuzzleW / config.bitmap.width,
        maxPuzzleH / config.bitmap.height
    )

    val scaledW = (config.bitmap.width * scale).toInt().coerceAtLeast(config.cols * 20)
    val scaledH = (config.bitmap.height * scale).toInt().coerceAtLeast(config.rows * 20)
    val scaledBitmap = Bitmap.createScaledBitmap(config.bitmap, scaledW, scaledH, true)

    val pieceW = scaledW / config.cols
    val pieceH = scaledH / config.rows

    // Размер выступа ("уха") — 24% от меньшей стороны ячейки, запас холста чуть больше (32%)
    val tabDepth = minOf(pieceW, pieceH) * 0.24f
    val pad = if (config.tabShape == TabShape.SQUARE_SIMPLE) 0 else (minOf(pieceW, pieceH) * 0.34f).toInt()

    // Генерируем случайные направления стыков (+1 выступ, -1 выемка, 0 ровный край)
    // Вертикальные стыки между (row, col) и (row, col + 1)
    val vTabs = Array(config.rows) { IntArray(config.cols - 1) { if (Random.nextBoolean()) 1 else -1 } }
    // Горизонтальные стыки между (row, col) и (row + 1, col)
    val hTabs = Array(config.rows - 1) { IntArray(config.cols) { if (Random.nextBoolean()) 1 else -1 } }

    val pieces = mutableListOf<PuzzlePiece>()
    var idCounter = 0

    for (row in 0 until config.rows) {
        for (col in 0 until config.cols) {
            val topDir = if (row == 0) 0 else -hTabs[row - 1][col]
            val bottomDir = if (row == config.rows - 1) 0 else hTabs[row][col]
            val leftDir = if (col == 0) 0 else -vTabs[row][col - 1]
            val rightDir = if (col == config.cols - 1) 0 else vTabs[row][col]

            val piecePath = buildPiecePath(
                width = pieceW.toFloat(),
                height = pieceH.toFloat(),
                pad = pad.toFloat(),
                tabDepth = tabDepth,
                shape = config.tabShape,
                topDir = topDir,
                rightDir = rightDir,
                bottomDir = bottomDir,
                leftDir = leftDir
            )

            val totalW = pieceW + pad * 2
            val totalH = pieceH + pad * 2
            val srcLeft = col * pieceW - pad
            val srcTop = row * pieceH - pad

            val bevelSize = (minOf(pieceW, pieceH) * 0.025f).coerceIn(2f, 4f)
            val pieceBitmap = cropAndBevelPiece(
                sourceBitmap = scaledBitmap,
                srcLeft = srcLeft,
                srcTop = srcTop,
                pieceWidth = totalW,
                pieceHeight = totalH,
                piecePath = piecePath,
                bevelRadius = bevelSize
            )

            //val (shadowImg, shadowPad) = createPieceShadow(pieceBitmap, blurRadius = 12f)

            val (shadowImg, shadowPad) = createPieceShadow(
                piecePath = piecePath,
                pieceWidth = totalW,
                pieceHeight = totalH,
                blurRadius = 16f
            )

            val margin = 16f
            val maxX = (boardWidth - pieceW - margin).coerceAtLeast(margin)
            val maxY = (boardHeight - pieceH - margin).coerceAtLeast(margin)

            val randomX = margin + Random.nextFloat() * (maxX - margin).coerceAtLeast(1f)
            val randomY = margin + Random.nextFloat() * (maxY - margin).coerceAtLeast(1f)

            pieces.add(
                PuzzlePiece(
                    id = idCounter,
                    row = row,
                    col = col,
                    image = pieceBitmap.asImageBitmap(),
                    shadowImage = shadowImg,
                    shadowPadding = shadowPad,
                    baseWidth = pieceW.toFloat(),
                    baseHeight = pieceH.toFloat(),
                    pad = pad.toFloat(),
                    currentX = randomX,
                    currentY = randomY,
                    groupId = idCounter++
                )
            )
        }
    }

    return pieces.shuffled()
}

/**
 * Строит замкнутый контур кусочка по часовой стрелке с учетом выбранной формы ушек.
 */
private fun buildPiecePath(
    width: Float,
    height: Float,
    pad: Float,
    tabDepth: Float,
    shape: TabShape,
    topDir: Int,
    rightDir: Int,
    bottomDir: Int,
    leftDir: Int
): Path {
    val path = Path()
    val x0 = pad
    val y0 = pad
    val x1 = pad + width
    val y1 = pad + height

    path.moveTo(x0, y0)
    // Верхняя грань: слева направо (нормаль вверх: nx = 0, ny = -1)
    addEdgeToPath(path, x0, y0, x1, y0, 0f, -1f, topDir, tabDepth, shape)
    // Правая грань: сверху вниз (нормаль вправо: nx = 1, ny = 0)
    addEdgeToPath(path, x1, y0, x1, y1, 1f, 0f, rightDir, tabDepth, shape)
    // Нижняя грань: справа налево (нормаль вниз: nx = 0, ny = 1)
    addEdgeToPath(path, x1, y1, x0, y1, 0f, 1f, bottomDir, tabDepth, shape)
    // Левая грань: снизу вверх (нормаль влево: nx = -1, ny = 0)
    addEdgeToPath(path, x0, y1, x0, y0, -1f, 0f, leftDir, tabDepth, shape)
    path.close()

    return path
}

/**
 * Строит одну грань от (sx, sy) до (ex, ey) с нормалью наружу (nx, ny).
 * dir = +1 (выступ наружу), -1 (выемка внутрь), 0 (прямая линия).
 */
private fun addEdgeToPath(
    path: Path,
    sx: Float,
    sy: Float,
    ex: Float,
    ey: Float,
    nx: Float,
    ny: Float,
    dir: Int,
    depth: Float,
    shape: TabShape
) {
    if (dir == 0 || shape == TabShape.SQUARE_SIMPLE) {
        path.lineTo(ex, ey)
        return
    }

    val dx = ex - sx
    val dy = ey - sy
    val len = hypot(dx, dy)
    val ux = dx / len // Единичный вектор вдоль грани
    val uy = dy / len

    // Перевод локальных координат (t вдоль грани, n наружу) в координаты холста
    fun px(t: Float, n: Float) = sx + ux * t + nx * (n * dir)
    fun py(t: Float, n: Float) = sy + uy * t + ny * (n * dir)

    val mid = len * 0.5f

    when (shape) {
        TabShape.TRIANGLE -> {
            val halfBase = depth * 0.85f
            path.lineTo(px(mid - halfBase, 0f), py(mid - halfBase, 0f))
            path.lineTo(px(mid, depth), py(mid, depth))
            path.lineTo(px(mid + halfBase, 0f), py(mid + halfBase, 0f))
            path.lineTo(ex, ey)
        }

        TabShape.SQUARE_TAB -> {
            val halfBase = depth * 0.72f
            path.lineTo(px(mid - halfBase, 0f), py(mid - halfBase, 0f))
            path.lineTo(px(mid - halfBase, depth * 0.9f), py(mid - halfBase, depth * 0.9f))
            path.lineTo(px(mid + halfBase, depth * 0.9f), py(mid + halfBase, depth * 0.9f))
            path.lineTo(px(mid + halfBase, 0f), py(mid + halfBase, 0f))
            path.lineTo(ex, ey)
        }

        TabShape.SEMICIRCLE -> {
            val r = depth * 0.85f
            path.lineTo(px(mid - r, 0f), py(mid - r, 0f))
            // Аппроксимация полукруга двумя симметричными кривыми Безье (k = 0.55228)
            val k = 0.55228f * r
            path.cubicTo(
                px(mid - r, k), py(mid - r, k),
                px(mid - k, r), py(mid - k, r),
                px(mid, r), py(mid, r)
            )
            path.cubicTo(
                px(mid + k, r), py(mid + k, r),
                px(mid + r, k), py(mid + r, k),
                px(mid + r, 0f), py(mid + r, 0f)
            )
            path.lineTo(ex, ey)
        }

        TabShape.TEARDROP -> {
            // Классическое каплевидное ушко с узкой шейкой и широкой головкой
            val neck = depth * 0.42f
            val bulb = depth * 0.88f
            val h = depth * 1.12f

            path.lineTo(px(mid - neck, 0f), py(mid - neck, 0f))
            // Левая сторона шейки и переход в головку
            path.cubicTo(
                px(mid - neck * 0.55f, h * 0.35f), py(mid - neck * 0.55f, h * 0.35f),
                px(mid - bulb, h * 0.45f), py(mid - bulb, h * 0.45f),
                px(mid - bulb, h * 0.78f), py(mid - bulb, h * 0.78f)
            )
            // Верхняя дуга капли
            path.cubicTo(
                px(mid - bulb, h * 1.08f), py(mid - bulb, h * 1.08f),
                px(mid + bulb, h * 1.08f), py(mid + bulb, h * 1.08f),
                px(mid + bulb, h * 0.78f), py(mid + bulb, h * 0.78f)
            )
            // Правая сторона головки обратно в шейку
            path.cubicTo(
                px(mid + bulb, h * 0.45f), py(mid + bulb, h * 0.45f),
                px(mid + neck * 0.55f, h * 0.35f), py(mid + neck * 0.55f, h * 0.35f),
                px(mid + neck, 0f), py(mid + neck, 0f)
            )
            path.lineTo(ex, ey)
        }

        TabShape.SQUARE_SIMPLE -> path.lineTo(ex, ey)
    }
}

fun cropAndBevelPiece(
    sourceBitmap: Bitmap,
    srcLeft: Int,
    srcTop: Int,
    pieceWidth: Int,
    pieceHeight: Int,
    piecePath: Path,
    bevelRadius: Float = 3f
): Bitmap {
    val result = Bitmap.createBitmap(pieceWidth, pieceHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    canvas.drawPath(piecePath, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(sourceBitmap, -srcLeft.toFloat(), -srcTop.toFloat(), paint)
    paint.xfermode = null
    canvas.save()
    canvas.clipPath(piecePath)
    val blur = (bevelRadius * 0.4f).coerceAtLeast(1f)
    val stroke = (bevelRadius * 0.6f).coerceAtLeast(1.5f)
    val shift = bevelRadius * 0.65f
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = Color.argb(170, 255, 255, 255)
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.save()
    canvas.translate(shift, shift)
    canvas.drawPath(piecePath, highlightPaint)
    canvas.restore()
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        color = Color.argb(140, 0, 0, 0)
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.save()
    canvas.translate(-shift, -shift)
    canvas.drawPath(piecePath, shadowPaint)
    canvas.restore()
    canvas.restore()
    return result
}
fun createPieceShadow(
    piecePath: Path,
    pieceWidth: Int,
    pieceHeight: Int,
    blurRadius: Float = 16f
): Pair<ImageBitmap, Float> {
    /*val padding = (blurRadius * 1.5f).toInt()
    val shadowW = pieceBitmap.width + padding * 2
    val shadowH = pieceBitmap.height + padding * 2
    val shadowBitmap = Bitmap.createBitmap(shadowW, shadowH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(shadowBitmap)
    val alphaBitmap = pieceBitmap.extractAlpha()
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 0, 0, 0)
        maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.drawBitmap(alphaBitmap, padding.toFloat(), padding.toFloat(), shadowPaint)
    alphaBitmap.recycle()
    return shadowBitmap.asImageBitmap() to padding.toFloat()*/
    val padding = (blurRadius * 1.6f).toInt()
    val shadowW = pieceWidth + padding * 2
    val shadowH = pieceHeight + padding * 2

    val shadowBitmap = Bitmap.createBitmap(shadowW, shadowH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(shadowBitmap)

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(220, 0, 0, 0)
        maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }

    canvas.save()
    canvas.translate(padding.toFloat(), padding.toFloat())
    canvas.drawPath(piecePath, shadowPaint)
    canvas.restore()

    return shadowBitmap.asImageBitmap() to padding.toFloat()
}
/**
• Точная проверка попадания пальца: учитывает форму ушек и игнорирует прозрачные углы!
 */
fun PuzzlePiece.contains(x: Float, y: Float): Boolean {
    val bmp = image.asAndroidBitmap()
    val localX = (x - (currentX - pad)).toInt()
    val localY = (y - (currentY - pad)).toInt()
    if (localX !in 0 until bmp.width || localY !in 0 until bmp.height) {
        return false
    }
// Проверяем, что пиксель под пальцем не прозрачный
    return Color.alpha(bmp.getPixel(localX, localY)) > 20
}
fun tryMergeGroups(
    pieces: List<PuzzlePiece>,
    movedGroupId: Int,
    threshold: Float = 45f
): Boolean {
    var mergedAny = false
    val movedGroup = pieces.filter { it.groupId == movedGroupId }

    for (piece in movedGroup) {
        val neighbors = pieces.filter { other ->
            other.groupId != piece.groupId &&
                    (abs(other.row - piece.row) + abs(other.col - piece.col) == 1)
        }

        for (neighbor in neighbors) {
            val expectedDx = (neighbor.col - piece.col) * piece.baseWidth
            val expectedDy = (neighbor.row - piece.row) * piece.baseHeight

            val actualDx = neighbor.currentX - piece.currentX
            val actualDy = neighbor.currentY - piece.currentY

            val distanceError = hypot(actualDx - expectedDx, actualDy - expectedDy)

            if (distanceError <= threshold) {
                val targetXForPiece = neighbor.currentX - expectedDx
                val targetYForPiece = neighbor.currentY - expectedDy
                val snapShiftX = targetXForPiece - piece.currentX
                val snapShiftY = targetYForPiece - piece.currentY

                val targetGroupId = neighbor.groupId
                val oldGroupId = piece.groupId

                pieces.filter { it.groupId == oldGroupId }.forEach { p ->
                    p.currentX += snapShiftX
                    p.currentY += snapShiftY
                    p.groupId = targetGroupId
                }

                mergedAny = true
                tryMergeGroups(pieces, targetGroupId, threshold)
                return true
            }
        }
    }
    return mergedAny
}
