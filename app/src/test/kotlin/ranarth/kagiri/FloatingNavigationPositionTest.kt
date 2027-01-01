package ranarth.kagiri

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.screens.floatingNavigationBottomPadding

class FloatingNavigationPositionTest {
    @Test
    fun hiddenOverlayKeepsPillAtBottomRightInset() {
        assertEquals(
            24.dp,
            floatingNavigationBottomPadding(
                showOverlay = false,
                hasPageSlider = true,
                hasChapterNavigation = true,
            ),
        )
    }

    @Test
    fun visibleOverlayLiftsPillAboveBottomPanel() {
        assertEquals(
            210.dp,
            floatingNavigationBottomPadding(
                showOverlay = true,
                hasPageSlider = true,
                hasChapterNavigation = true,
            ),
        )
        assertEquals(
            138.dp,
            floatingNavigationBottomPadding(
                showOverlay = true,
                hasPageSlider = true,
                hasChapterNavigation = false,
            ),
        )
        assertEquals(
            100.dp,
            floatingNavigationBottomPadding(
                showOverlay = true,
                hasPageSlider = false,
                hasChapterNavigation = false,
            ),
        )
    }
}
