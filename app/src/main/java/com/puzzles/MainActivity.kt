package com.puzzles

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import androidx.compose.runtime.saveable.rememberSaveable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    PuzzleApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun PuzzleApp(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var selectedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeConfig by remember { mutableStateOf<PuzzleConfig?>(null) } // <-- Добавили состояние игры

    // Сохраняем параметры запущенной игры в примитивах, чтобы поворот не сбрасывал игру
    var isGameActive by rememberSaveable { mutableStateOf(false) }
    var gameCols by rememberSaveable { mutableIntStateOf(4) }
    var gameRows by rememberSaveable { mutableIntStateOf(6) }
    var gameTabShapeName by rememberSaveable { mutableStateOf(TabShape.SQUARE_SIMPLE.name) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                selectedUri = uri
                isGameActive = false
            }
        }
    )

    LaunchedEffect(selectedUri) {
        val uri = selectedUri
        loadedBitmap = if (uri != null) {
            withContext(Dispatchers.IO) {
                loadScaledBitmap(context, uri)
            }
        } else {
            null
        }
    }

    val currentConfig = activeConfig
    val currentBitmap = loadedBitmap

    when {
        isGameActive && currentBitmap != null -> {
            val shape = TabShape.entries.find { it.name == gameTabShapeName } ?: TabShape.SQUARE_SIMPLE
            PuzzleGameScreen(
                config = PuzzleConfig(
                    bitmap = currentBitmap,
                    cols = gameCols,
                    rows = gameRows,
                    tabShape = shape
                ),
                onExitClick = { isGameActive = false },
                modifier = Modifier.fillMaxSize()
            )
        }
        currentConfig != null -> {
            PuzzleGameScreen(
                config = currentConfig,
                onExitClick = { activeConfig = null }, // Возврат в настройки
                modifier = Modifier.fillMaxSize()
            )
        }
        currentBitmap != null -> {
            PuzzleSettingsScreen(
                bitmap = currentBitmap,
                onBackClick = {
                    selectedUri = null
                    loadedBitmap = null
                },
                onStartGameClick = { config ->
                    activeConfig = config // Запуск игры
                    gameCols = config.cols
                    gameRows = config.rows
                    gameTabShapeName = config.tabShape.name
                    isGameActive = true
                },
                modifier = modifier
            )
        }
        else -> {
            PuzzleStartContent(
                isImageSelected = selectedUri != null,
                onOpenImageClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = modifier
            )
        }
    }
}
