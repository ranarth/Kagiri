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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ranarth.kagiri.ui.components.KagiriBlurSource
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.theme.KagiriDimens
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.theme.LocalKagiriColors

enum class KagiriTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Home", KagiriIcons.Home),
    LIBRARY("Library", KagiriIcons.Library),
    FINDER("Finder", KagiriIcons.Compass),
    SETTINGS("Settings", KagiriIcons.Settings),
}

sealed interface KagiriRoute {
    data class Tab(val tab: KagiriTab) : KagiriRoute
    data class BookDetail(val bookId: String) : KagiriRoute
    data class MangaReader(val bookId: String, val chapterTitle: String) : KagiriRoute
    data class NovelReader(val bookId: String, val chapterTitle: String) : KagiriRoute
    data object SettingsAppearance : KagiriRoute
    data object SettingsLibrary : KagiriRoute
    data object SettingsUpdates : KagiriRoute
    data object SettingsReader : KagiriRoute
    data object SettingsNetwork : KagiriRoute
    data object SettingsDataStorage : KagiriRoute
    data object SettingsBackup : KagiriRoute
    data object SettingsAbout : KagiriRoute
    data object SettingsGlossary : KagiriRoute
    data object SettingsTranslation : KagiriRoute
    data object SettingsTracker : KagiriRoute
    data object Downloads : KagiriRoute
    data object ManageExtensions : KagiriRoute
    data class SourceBrowse(val sourceId: String) : KagiriRoute
    data class AllUpdates(val sourceKey: String?) : KagiriRoute
}

fun originForBookDetail(current: KagiriRoute, previousOrigin: KagiriRoute?): KagiriRoute? =
    when (current) {
        is KagiriRoute.BookDetail,
        is KagiriRoute.MangaReader,
        is KagiriRoute.NovelReader,
        -> previousOrigin
        else -> current
    }

fun bookDetailBackTarget(origin: KagiriRoute?): KagiriRoute =
    origin?.takeUnless {
        it is KagiriRoute.BookDetail ||
            it is KagiriRoute.MangaReader ||
            it is KagiriRoute.NovelReader
    } ?: KagiriRoute.Tab(KagiriTab.LIBRARY)

@Composable
fun KagiriBottomNav(
    activeTab: KagiriTab,
    onSelectTab: (KagiriTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = KagiriDimens.PageMargin, vertical = KagiriDimens.NavBarBottomPadding),
    ) {
        KagiriGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            blurSource = KagiriBlurSource.CONTENT,
            blurRadius = 16.dp,
            tintAlpha = 0.45f,
            frostingAlphaFactor = 0.25f,
            borderWidth = 1.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KagiriTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val tint = if (selected) colors.selectedNavContent else colors.onSurfaceVariant
                    val label = when (tab) {
                        KagiriTab.DASHBOARD -> strings.home
                        KagiriTab.LIBRARY -> strings.library
                        KagiriTab.FINDER -> strings.finder
                        KagiriTab.SETTINGS -> strings.settings
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) {
                                    colors.solidInLight(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.20f),
                                                Color.White.copy(alpha = 0.09f),
                                            ),
                                        ),
                                        colors.selectedNavBackground,
                                    )
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                },
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (selected) {
                                        if (colors.isDark) Color.White.copy(alpha = 0.28f) else colors.activeBorder
                                    } else {
                                        Color.Transparent
                                    },
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = label,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
