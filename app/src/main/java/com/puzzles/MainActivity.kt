package com.puzzles

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val viewModel: GameViewModel = viewModel()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.onImagePicked(uri)
            }
        }
    )

    val selectedUri = viewModel.selectedUri
    val bitmap = viewModel.bitmap

    // Картинка грузится, если её нет в памяти (первый выбор или пересоздание процесса)
    LaunchedEffect(selectedUri) {
        if (selectedUri != null && bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                loadScaledBitmap(context, selectedUri)
            }
            viewModel.onBitmapLoaded(loaded)
        }
    }

    when {
        viewModel.screen == AppScreen.GAME && bitmap != null -> {
            PuzzleGameScreen(
                board = viewModel.board,
                onPrepareBoard = viewModel::prepareBoard,
                onBoardChanged = viewModel::saveSnapshot,
                onExitClick = viewModel::exitGame,
                modifier = modifier.fillMaxSize()
            )
        }
        viewModel.screen == AppScreen.GAME -> {
            // Игра идёт, но картинка ещё грузится — не показываем стартовый экран
            PuzzleLoadingContent(modifier = modifier)
        }
        bitmap != null -> {
            PuzzleSettingsScreen(
                bitmap = bitmap,
                onBackClick = viewModel::clearImage,
                onStartGameClick = viewModel::startGame,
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
