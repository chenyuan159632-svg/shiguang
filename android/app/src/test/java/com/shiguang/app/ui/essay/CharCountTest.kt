package com.shiguang.app.ui.essay

import org.junit.Assert.assertEquals
import org.junit.Test

class CharCountTest {
    @Test
    fun countsCharacters_notSpacesOrLineBreaks() {
        assertEquals(0, charCount(" \n\t"))
        assertEquals(4, charCount("今天 下雨\n"))
        assertEquals(5, charCount("hi 🌧️!"))
    }
}
