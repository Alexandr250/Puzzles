package com.puzzles

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PuzzleSettingsScreen(
    bitmap: Bitmap,
    onBackClick: () -> Unit,
    onStartGameClick: (PuzzleConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences = remember(context) { PuzzlePreferences(context) }

    // 1. Вычисляем реальное соотношение сторон картинки
    val imageAspect = remember(bitmap) {
        (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.35f, 2.8f)
    }

    // 2. Рассчитываем стартовое количество кусков так, чтобы каждый кусочек был близок к квадрату
    val initialCols = if (imageAspect >= 1f) 5 else 4
    val initialRows = remember(bitmap) {
        (initialCols / imageAspect).roundToInt().coerceIn(2, 20)
    }

    //var cols by remember(bitmap) { mutableIntStateOf(initialCols) }
    //var rows by remember(bitmap) { mutableIntStateOf(initialRows) }
    var cols by rememberSaveable(bitmap.width, bitmap.height) { mutableIntStateOf(initialCols) }
    var rows by rememberSaveable(bitmap.width, bitmap.height) { mutableIntStateOf(initialRows) }
    var selectedShape by remember { mutableStateOf(preferences.getSavedTabShape()) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    // Палитра в тон деревянному столу
    val lightWood = Color(0xFFE6CCB2)
    val mediumWood = Color(0xFFCBA37B)
    val darkWood = Color(0xFF2C1810)

    WoodBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Превью выбранного изображения на затемненной подложке
            Box(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .aspectRatio(imageAspect)
                    .background(Color.Black.copy(alpha = 0.35f), shape = RectangleShape)
                    .border(2.dp, darkWood, RectangleShape)
                    .padding(6.dp)
                    .border(1.dp, lightWood.copy(alpha = 0.35f), RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_puzzle_preview), // "Превью пазла",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }

            // 2. Бегунок по горизонтали с прямоугольным деревянным ползунком
            WoodSliderBlock(
                label = stringResource(R.string.label_cols_count, cols), // "Кусков по горизонтали: $cols",
                value = cols,
                range = 2..15,
                onValueChange = { cols = it }
            )

            // 3. Бегунок по вертикали
            WoodSliderBlock(
                label = stringResource(R.string.label_rows_count, rows), // "Кусков по вертикали: $rows",
                value = rows,
                range = 2..20,
                onValueChange = { rows = it }
            )

            // 4. Прямоугольный комбобокс выбора типа ушек
            ExposedDropdownMenuBox(
                expanded = dropdownExpanded,
                onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = stringResource(selectedShape.titleRes), // selectedShape.title,
                    onValueChange = {},
                    readOnly = true,
                    shape = RectangleShape, // Без скругления углов
                    label = { Text(stringResource(R.string.label_tab_shape)) },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = lightWood,
                        unfocusedTextColor = lightWood,
                        focusedBorderColor = lightWood,
                        unfocusedBorderColor = mediumWood.copy(alpha = 0.7f),
                        focusedLabelColor = lightWood,
                        unfocusedLabelColor = mediumWood,
                        focusedTrailingIconColor = lightWood,
                        unfocusedTrailingIconColor = mediumWood,
                        focusedContainerColor = Color.Black.copy(alpha = 0.3f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    shape = RectangleShape,
                    containerColor = Color(0xFF3E2723),
                    border = BorderStroke(1.5.dp, lightWood.copy(alpha = 0.6f))
                ) {
                    TabShape.entries.forEach { shape ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(shape.titleRes), // shape.title,
                                    color = if (shape == selectedShape) lightWood else Color(0xFFD7CCC8),
                                    fontWeight = if (shape == selectedShape) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                selectedShape = shape
                                preferences.saveTabShape(shape)
                                dropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 5. Прямоугольные деревянные кнопки внизу
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WoodPlaqueButton(
                    text = stringResource(R.string.btn_other_photo), // "Другое фото",
                    icon = stringResource(R.string.icon_other_photo), // "🔄",
                    onClick = onBackClick,
                    isPrimary = false,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                WoodPlaqueButton(
                    text = stringResource(R.string.btn_start_game, cols * rows), // "Начать (${cols * rows})",
                    icon = stringResource(R.string.icon_start_game), // "🧩",
                    onClick = {
                        onStartGameClick(
                            PuzzleConfig(
                                bitmap = bitmap,
                                cols = cols,
                                rows = rows,
                                tabShape = selectedShape
                            )
                        )
                    },
                    isPrimary = true,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WoodSliderBlock(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    val lightWood = Color(0xFFE6CCB2)
    val darkWood = Color(0xFF2C1810)

    val sliderState = remember(range) {
        SliderState(
            value = value.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            trackRange = range.first.toFloat()..range.last.toFloat() // <-- Исправлено на trackRange
        )
    }

    // Синхронизируем внешнее значение с состоянием слайдера
    LaunchedEffect(value) {
        if (sliderState.value.roundToInt() != value) {
            sliderState.value = value.toFloat()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            color = lightWood
        )
        Spacer(modifier = Modifier.height(4.dp))
        Slider(
            state = sliderState,
            onValueChange = { newValue ->
                sliderState.value = newValue
                onValueChange(newValue.roundToInt())
            },
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 18.dp, height = 26.dp)
                        .background(lightWood, RectangleShape)
                        .border(1.5.dp, darkWood, RectangleShape)
                )
            },
            // Кастомный прямоугольный трек без скруглений
            track = { state ->
                val fraction = ((state.value - state.trackRange.start) /
                        (state.trackRange.endInclusive - state.trackRange.start))
                    .coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .background(Color.Black.copy(alpha = 0.35f), RectangleShape)
                        .border(1.dp, darkWood, RectangleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(lightWood, RectangleShape)
                    )
                }
            }
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PuzzleSettingsPreview() {
    // Создаем тестовый градиентный Bitmap для @Preview
    val previewBitmap = remember {
        Bitmap.createBitmap(400, 700, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.parseColor("#6200EE"))
        }
    }
    MaterialTheme {
        PuzzleSettingsScreen(
            bitmap = previewBitmap,
            onBackClick = {},
            onStartGameClick = {}
        )
    }
}