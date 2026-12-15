package com.tuxy.airo.feature.shell

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.HingePolicy
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.ui.geometry.Rect
import androidx.window.core.layout.WindowSizeClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
class HingeDirectiveTest {

    @Test
    fun alwaysAvoidExcludesFlatCrease() {
        val crease = Rect(420f, 0f, 440f, 800f)
        val info = WindowAdaptiveInfo(
            WindowSizeClass(880, 800),
            Posture(
                false,
                listOf(HingeInfo(crease, isFlat = true, isVertical = true, isSeparating = false, isOccluding = false)),
            ),
        )

        val directive = calculatePaneScaffoldDirective(info, HingePolicy.AlwaysAvoid)

        assertEquals(listOf(crease), directive.excludedBounds)
        assertTrue(calculatePaneScaffoldDirective(info).excludedBounds.isEmpty())
    }
}
