package com.homelab.household.app.testing

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilExactlyOneExists
import com.homelab.household.app.theme.DayColors

/**
 * How many outlines are crossed going from the screen's left edge to [words], read from the pixels:
 * a border isn't in the semantics tree. Only for the day theme, where the outline's colour is no
 * other surface's.
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.outlinesLeftOf(words: String): Int {
    waitUntilExactlyOneExists(hasText(words), timeoutMillis = 5_000L)
    val bounds = onNodeWithText(words).performScrollTo().fetchSemanticsNode().boundsInRoot
    val pixels = onRoot().captureToImage().toPixelMap()
    val y = bounds.center.y.toInt()
    val outline = DayColors.outlineSoft.toArgb()
    val onOutline = (0 until bounds.left.toInt()).map { x -> pixels[x, y].toArgb() == outline }
    return onOutline.withIndex().count { (x, isOutline) -> isOutline && (x == 0 || !onOutline[x - 1]) }
}
