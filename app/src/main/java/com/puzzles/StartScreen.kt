package com.puzzles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

import androidx.compose.ui.res.stringResource

class StartScreen {
}

@Composable
fun PuzzleStartContent(
    isImageSelected: Boolean,
    onOpenImageClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    WoodBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WoodPlaqueButton(
                text = stringResource(R.string.btn_open_image),
                icon = stringResource(R.string.icon_open_image), //"🖼️",
                onClick = onOpenImageClick
            )

            if (isImageSelected) {
                Spacer(modifier = Modifier.height(20.dp))
                CircularProgressIndicator(color = Color(0xFFEFEBE9))
            }
        }
    }
}

@Composable
fun PuzzleLoadingContent(modifier: Modifier = Modifier) {
    WoodBackground(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color(0xFFEFEBE9))
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PuzzleStartScreenPreview() {
    MaterialTheme {
        PuzzleStartContent(
            isImageSelected = false,
            onOpenImageClick = {}
        )
    }
}