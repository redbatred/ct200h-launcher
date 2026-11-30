package com.ct200h.launcher.launch

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentsTest {
    @Test fun theNewestAppComesFirst() = assertEquals(listOf("b", "a"), noteOpened(listOf("a"), "b"))
    @Test fun openingAnAppAgainMovesItToTheFront() = assertEquals(listOf("a", "c", "b"), noteOpened(listOf("c", "b", "a"), "a"))
    @Test fun onlyTheLastFewAreKept() = assertEquals(listOf("f", "e", "d", "c", "b"), noteOpened(listOf("e", "d", "c", "b", "a"), "f"))
}
