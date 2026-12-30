package com.puzzles

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import kotlin.random.Random

enum class TabShape(@StringRes val titleRes: Int) {
    SQUARE_SIMPLE(R.string.tab_shape_square_simple),
    TRIANGLE(R.string.tab_shape_triangle),
    SQUARE_TAB(R.string.tab_shape_square),
    SEMICIRCLE(R.string.tab_shape_semicircle),
    TEARDROP(R.string.tab_shape_teardrop)
}

data class PuzzleConfig(
    val bitmap: Bitmap,
    val cols: Int = 4,
    val rows: Int = 6,
    val tabShape: TabShape = TabShape.SQUARE_SIMPLE,
    // Зерно случайности: с ним нарезка деталей одинакова после поворота экрана
    val seed: Long = Random.nextLong()
)

fun loadScaledBitmap(context: Context, uri: Uri, maxDimension: Int = 1200): Bitmap? {
    return try {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val scale = maxOf(width, height).toFloat() / maxDimension
                if (scale > 1f) {
                    decoder.setTargetSize(
                        (width / scale).toInt(),
                        (height / scale).toInt()
                    )
                }
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
        rawBitmap
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}