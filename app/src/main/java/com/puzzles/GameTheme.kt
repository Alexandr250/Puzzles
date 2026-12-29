package com.puzzles

import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin
import kotlin.random.Random

import androidx.compose.foundation.layout.*
import androidx.compose.ui.text.style.TextOverflow


val WengeWoodColor = Color(0xFF5D4037)


@Composable
fun WoodPlaqueButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    isPrimary: Boolean = true,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val woodGradient = if (isPrimary) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE6CCB2),
                Color(0xFFDDB892),
                Color(0xFFCBA37B)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF8D6E63),
                Color(0xFF795548),
                Color(0xFF6D4C41)
            )
        )
    }

    val textColor = if (isPrimary) Color(0xFF2C1810) else Color(0xFFEFEBE9)
    val innerBorderColor = if (isPrimary) Color(0xFF5D4037).copy(alpha = 0.5f) else Color(0xFFE6CCB2).copy(alpha = 0.35f)

    Box(
        modifier = modifier
            .offset(y = if (isPressed) 2.dp else 0.dp)
            .shadow(
                elevation = if (isPressed) 2.dp else 6.dp,
                shape = RectangleShape
            )
            .background(brush = woodGradient, shape = RectangleShape)
            .border(width = 1.5.dp, color = Color(0xFF2C1810), shape = RectangleShape)
            .drawWithContent {
                drawContent()
                val stroke = 2.dp.toPx()
                drawLine(Color.White.copy(alpha = if (isPrimary) 0.55f else 0.25f), Offset(0f, 0f), Offset(size.width, 0f), stroke)
                drawLine(Color.White.copy(alpha = if (isPrimary) 0.45f else 0.20f), Offset(0f, 0f), Offset(0f, size.height), stroke)
                drawLine(Color.Black.copy(alpha = 0.4f), Offset(0f, size.height), Offset(size.width, size.height), stroke)
                drawLine(Color.Black.copy(alpha = 0.4f), Offset(size.width, 0f), Offset(size.width, size.height), stroke)
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(5.dp)
    ) {
        Row(
            modifier = (if (compact) Modifier.fillMaxWidth() else Modifier)
                .border(width = 1.dp, color = innerBorderColor, shape = RectangleShape)
                .padding(
                    horizontal = if (compact) 12.dp else 28.dp,
                    vertical = if (compact) 12.dp else 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Text(
                    text = icon,
                    fontSize = if (compact) 18.sp else 26.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                color = textColor,
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun rememberWoodBackgroundBrush(
    baseColor: Color = WengeWoodColor
): ShaderBrush {
    return remember(baseColor) {
        val size = 512
        val bitmap = android.graphics.Bitmap.createBitmap(
            size,
            size,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(baseColor.toArgb())

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
        }
        val random = Random(108)

        for (i in 0 until 240) {
            val startX = random.nextFloat() * size
            val isDark = random.nextBoolean()
            val alpha = random.nextInt(14, 38)

            paint.color = if (isDark) {
                android.graphics.Color.argb(alpha, 25, 12, 5)
            } else {
                android.graphics.Color.argb(alpha, 245, 210, 175)
            }
            paint.strokeWidth = random.nextFloat() * 5f + 2f

            val path = android.graphics.Path()
            path.moveTo(startX, 0f)

            val waveFreq = (random.nextInt(1, 3)) * (2.0 * Math.PI / size)
            val waveAmp = random.nextFloat() * 14f + 4f
            val phase = random.nextFloat() * 6.28f

            var y = 0f
            while (y <= size) {
                val xOffset = (sin(y * waveFreq + phase) * waveAmp).toFloat()
                path.lineTo(startX + xOffset, y)
                y += 16f
            }
            canvas.drawPath(path, paint)
        }

        val seamPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(65, 20, 10, 4)
            strokeWidth = 3f
        }
        val highlightSeamPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(25, 255, 230, 200)
            strokeWidth = 2f
        }

        val boardWidth = size / 2f
        for (b in 0..1) {
            val seamX = b * boardWidth
            canvas.drawLine(seamX, 0f, seamX, size.toFloat(), seamPaint)
            canvas.drawLine(seamX + 3f, 0f, seamX + 3f, size.toFloat(), highlightSeamPaint)
        }

        val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        ShaderBrush(shader)
    }
}

@Composable
fun WoodBackground(
    modifier: Modifier = Modifier,
    baseColor: Color = WengeWoodColor,
    content: @Composable BoxScope.() -> Unit
) {
    val woodBrush = rememberWoodBackgroundBrush(baseColor)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = woodBrush)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.4f)
                    ),
                    center = center,
                    radius = maxOf(size.width, size.height) * 0.75f
                )
            )
        }
        content()
    }
}