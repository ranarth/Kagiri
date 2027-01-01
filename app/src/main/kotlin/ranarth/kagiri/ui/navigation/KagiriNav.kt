package ranarth.kagiri.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.theme.LocalKagiriColors

enum class KagiriTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", KagiriIcons.Home),
    LIBRARY("Library", KagiriIcons.Library),
    FINDER("Finder", KagiriIcons.Compass),
    SETTINGS("Settings", KagiriIcons.Settings),
}

sealed interface KagiriRoute {
    data class Tab(val tab: KagiriTab) : KagiriRoute
    data class BookDetail(val bookId: String) : KagiriRoute
    data class MangaReader(val bookId: String, val chapterTitle: String) : KagiriRoute
    data class NovelReader(val bookId: String, val chapterTitle: String) : KagiriRoute
    data object SettingsNetwork : KagiriRoute
    data object SettingsGlossary : KagiriRoute
    data object SettingsTranslation : KagiriRoute
    data object SettingsTracker : KagiriRoute
    data object Downloads : KagiriRoute
    data object ManageExtensions : KagiriRoute
}

@Composable
fun KagiriBottomNav(
    activeTab: KagiriTab,
    onSelectTab: (KagiriTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin, vertical = KagiriDimens.NavBarBottomPadding),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.glassFallback.copy(alpha = 0.96f),
                            colors.glassFallback.copy(alpha = 0.92f),
                        ),
                    ),
                )
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.specularTop,
                            colors.glassBorder,
                            colors.glassBorder.copy(alpha = colors.glassBorder.alpha * 0.5f),
                        ),
                    ),
                    shape = shape,
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KagiriTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val tint = if (selected) colors.cyan else colors.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
