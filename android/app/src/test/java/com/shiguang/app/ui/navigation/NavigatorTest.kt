package com.shiguang.app.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {
    @Test
    fun startsAtHome_andCannotGoBack() {
        val nav = Navigator()
        assertEquals(Destination.Home, nav.current)
        assertFalse(nav.canGoBack)
        assertFalse(nav.back())
    }

    @Test
    fun openAndBack_followStackOrder() {
        val nav = Navigator()
        nav.open(Destination.Today)
        nav.open(Destination.Spark)
        assertEquals(Destination.Spark, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.Today, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.Home, nav.current)
    }

    @Test
    fun openingCurrentPageTwice_doesNotDuplicate() {
        val nav = Navigator()
        nav.open(Destination.Quote)
        nav.open(Destination.Quote)
        assertEquals(listOf(Destination.Home, Destination.Quote), nav.backStack)
    }

    @Test
    fun openingHome_clearsStack() {
        val nav = Navigator()
        nav.open(Destination.Mood)
        nav.open(Destination.Essay)
        nav.open(Destination.Home)
        assertEquals(listOf(Destination.Home), nav.backStack)
    }

    @Test
    fun restoredStack_alwaysStartsAtHome() {
        assertEquals(listOf(Destination.Home, Destination.Review), Navigator(listOf(Destination.Review)).backStack)
        assertEquals(listOf(Destination.Home), Navigator(emptyList()).backStack)
    }

    @Test
    fun switchingTabs_keepsOnlyHomeBelow() {
        val nav = Navigator()
        nav.open(Destination.Search)
        nav.switchTo(Destination.Records)
        assertEquals(listOf(Destination.Home, Destination.Records), nav.backStack)
        nav.open(Destination.Spark)
        nav.switchTo(Destination.Review)
        assertEquals(listOf(Destination.Home, Destination.Review), nav.backStack)
        nav.switchTo(Destination.Home)
        assertEquals(listOf(Destination.Home), nav.backStack)
    }
}
