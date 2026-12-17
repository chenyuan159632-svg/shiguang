package com.shiguang.app.ui.components

import com.shiguang.app.R
import com.shiguang.app.domain.record.Moods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MoodArtTest {
    @Test
    fun everyPreset_hasItsOwnArt() {
        val arts = Moods.PRESETS.map(::moodArt)
        assertEquals(Moods.PRESETS.size, arts.toSet().size)
        assertFalse(R.drawable.mood_custom in arts)
    }

    @Test
    fun customLabels_shareOneArt() {
        assertEquals(R.drawable.mood_custom, moodArt("想家"))
        assertEquals(R.drawable.mood_custom, moodArt(""))
    }
}
