package com.puzzles

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

enum class AppScreen { START, SETTINGS, GAME }

/**
 * Хранит состояние приложения и игры вне экрана, поэтому оно переживает поворот.
 * Простые данные (URI, настройки, позиции деталей) дополнительно пишутся в
 * SavedStateHandle и переживают пересоздание процесса.
 */
class GameViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {

    var screen by mutableStateOf(loadScreen(savedStateHandle.get<String>(KEY_SCREEN)))
        private set

    var selectedUri by mutableStateOf(savedStateHandle.get<String>(KEY_URI)?.toUri())
        private set

    // Картинку держим в памяти; после пересоздания процесса она грузится заново по URI
    var bitmap by mutableStateOf<Bitmap?>(null)
        private set

    var board by mutableStateOf<GameBoard?>(null)
        private set

    private var cols: Int = savedStateHandle.get<Int>(KEY_COLS) ?: 4
    private var rows: Int = savedStateHandle.get<Int>(KEY_ROWS) ?: 6
    private var tabShape: TabShape = savedStateHandle.get<String>(KEY_SHAPE)
        ?.let { name -> TabShape.entries.find { it.name == name } }
        ?: TabShape.SQUARE_SIMPLE
    private var seed: Long = savedStateHandle.get<Long>(KEY_SEED) ?: 0L

    fun onImagePicked(uri: Uri) {
        selectedUri = uri
        savedStateHandle[KEY_URI] = uri.toString()
        bitmap = null
        board = null
        savedStateHandle.remove<ArrayList<SavedPiece>>(KEY_PIECES)
        updateScreen(AppScreen.SETTINGS)
    }

    fun onBitmapLoaded(loaded: Bitmap?) {
        if (loaded == null) {
            // Не удалось загрузить картинку — возвращаемся на старт, чтобы не висеть на загрузке
            if (screen == AppScreen.GAME) clearImage()
            return
        }
        bitmap = loaded
    }

    fun clearImage() {
        selectedUri = null
        savedStateHandle.remove<String>(KEY_URI)
        bitmap = null
        board = null
        savedStateHandle.remove<ArrayList<SavedPiece>>(KEY_PIECES)
        updateScreen(AppScreen.START)
    }

    fun startGame(config: PuzzleConfig) {
        cols = config.cols
        rows = config.rows
        tabShape = config.tabShape
        seed = config.seed
        savedStateHandle[KEY_COLS] = cols
        savedStateHandle[KEY_ROWS] = rows
        savedStateHandle[KEY_SHAPE] = tabShape.name
        savedStateHandle[KEY_SEED] = seed
        savedStateHandle.remove<ArrayList<SavedPiece>>(KEY_PIECES)
        board = null
        updateScreen(AppScreen.GAME)
    }

    fun exitGame() {
        board = null
        savedStateHandle.remove<ArrayList<SavedPiece>>(KEY_PIECES)
        updateScreen(AppScreen.SETTINGS)
    }

    /**
     * Готовит детали под размер поля. При первом запуске генерирует новый пазл,
     * при повороте — пересобирает картинки деталей под новый размер и возвращает
     * сохранённые позиции, группы и порядок.
     */
    fun prepareBoard(boardWidth: Float, boardHeight: Float) {
        if (boardWidth <= 0f || boardHeight <= 0f) return
        val currentBitmap = bitmap ?: return
        val current = board
        if (current != null && current.boardWidth == boardWidth && current.boardHeight == boardHeight) {
            return
        }

        val config = PuzzleConfig(
            bitmap = currentBitmap,
            cols = cols,
            rows = rows,
            tabShape = tabShape,
            seed = seed
        )

        val snapshot: List<SavedPiece> = if (current != null) {
            snapshotPieces(current.pieces, current.boardWidth, current.boardHeight)
        } else {
            savedStateHandle.get<ArrayList<SavedPiece>>(KEY_PIECES) ?: emptyList()
        }

        val generated = generatePuzzle(config, boardWidth, boardHeight)
        val pieces = if (snapshot.isNotEmpty()) {
            applySnapshot(generated, snapshot, boardWidth, boardHeight)
        } else {
            generated.toMutableList()
        }

        board = GameBoard(config, boardWidth, boardHeight, pieces)
        saveSnapshot()
    }

    fun saveSnapshot() {
        val current = board ?: return
        savedStateHandle[KEY_PIECES] = snapshotPieces(
            current.pieces,
            current.boardWidth,
            current.boardHeight
        )
    }

    private fun updateScreen(value: AppScreen) {
        screen = value
        savedStateHandle[KEY_SCREEN] = value.name
    }

    private fun loadScreen(name: String?): AppScreen =
        AppScreen.entries.find { it.name == name } ?: AppScreen.START

    companion object {
        private const val KEY_SCREEN = "screen"
        private const val KEY_URI = "selected_uri"
        private const val KEY_COLS = "game_cols"
        private const val KEY_ROWS = "game_rows"
        private const val KEY_SHAPE = "game_tab_shape"
        private const val KEY_SEED = "game_seed"
        private const val KEY_PIECES = "game_pieces"
    }
}
