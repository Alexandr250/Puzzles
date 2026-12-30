package com.puzzles

import java.io.Serializable

/**
 * Сохранённое состояние одной детали. Позиция хранится долей от размера поля,
 * чтобы пережить поворот экрана с другим соотношением сторон.
 */
data class SavedPiece(
    val id: Int,
    val xFrac: Float,
    val yFrac: Float,
    val groupId: Int
) : Serializable

/**
 * Текущее поле игры: параметры, размеры и детали в порядке отрисовки (снизу вверх).
 */
class GameBoard(
    val config: PuzzleConfig,
    val boardWidth: Float,
    val boardHeight: Float,
    val pieces: MutableList<PuzzlePiece>
)

fun snapshotPieces(
    pieces: List<PuzzlePiece>,
    boardWidth: Float,
    boardHeight: Float
): ArrayList<SavedPiece> {
    val result = ArrayList<SavedPiece>(pieces.size)
    if (boardWidth <= 0f || boardHeight <= 0f) return result
    for (piece in pieces) {
        result.add(
            SavedPiece(
                id = piece.id,
                xFrac = piece.currentX / boardWidth,
                yFrac = piece.currentY / boardHeight,
                groupId = piece.groupId
            )
        )
    }
    return result
}

/**
 * Наносит сохранённые позиции, группы и порядок на свежесгенерированные детали.
 */
fun applySnapshot(
    generated: List<PuzzlePiece>,
    snapshot: List<SavedPiece>,
    boardWidth: Float,
    boardHeight: Float
): MutableList<PuzzlePiece> {
    val byId = generated.associateBy { it.id }
    val result = ArrayList<PuzzlePiece>(generated.size)
    val usedIds = HashSet<Int>()
    for (saved in snapshot) {
        val piece = byId[saved.id] ?: continue
        piece.currentX = (saved.xFrac * boardWidth)
            .coerceIn(0f, (boardWidth - piece.baseWidth).coerceAtLeast(0f))
        piece.currentY = (saved.yFrac * boardHeight)
            .coerceIn(0f, (boardHeight - piece.baseHeight).coerceAtLeast(0f))
        piece.groupId = saved.groupId
        result.add(piece)
        usedIds.add(saved.id)
    }
    for (piece in generated) {
        if (piece.id !in usedIds) result.add(piece)
    }
    return result
}
