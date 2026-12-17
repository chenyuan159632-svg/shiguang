package com.shiguang.app

import org.junit.Assert.assertEquals
import org.junit.Test

class BaselineTest {
    @Test
    fun applicationId_isStable() {
        assertEquals("com.shiguang.app", BuildConfig.APPLICATION_ID)
    }
}
