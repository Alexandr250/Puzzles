package com.puzzles

import android.content.Context

class PuzzlePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("puzzle_settings", Context.MODE_PRIVATE)

    fun getSavedTabShape(): TabShape {
        val savedName = prefs.getString(KEY_TAB_SHAPE, null) ?: return TabShape.SQUARE_SIMPLE
        return TabShape.entries.find { it.name == savedName } ?: TabShape.SQUARE_SIMPLE
    }

    fun saveTabShape(shape: TabShape) {
        prefs.edit().putString(KEY_TAB_SHAPE, shape.name).apply()
    }

    companion object {
        private const val KEY_TAB_SHAPE = "selected_tab_shape"
    }
}