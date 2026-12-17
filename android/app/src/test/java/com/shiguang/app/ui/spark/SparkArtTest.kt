package com.shiguang.app.ui.spark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparkArtTest {
    @Test
    fun sameRecord_alwaysGetsTheSameDog_andAllDogsAppear() {
        assertEquals(sparkArt("a-record-id"), sparkArt("a-record-id"))
        val used = (0 until 60).map { sparkArt("id-$it") }.toSet()
        assertTrue(used.size == 3)
    }
}
