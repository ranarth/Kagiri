package ranarth.kagiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ranarth.kagiri.core.AppUpdateAvailable
import ranarth.kagiri.core.appUpdateWhatsNew
import ranarth.kagiri.core.formatUpdateSize
import ranarth.kagiri.ui.LocalKagiriStrings
import ranarth.kagiri.ui.theme.LocalKagiriColors

/**
 * Update modal like Yomika's: app icon top-left, version/size badge
 * top-right, title, concise message, What's-new box with up to three real
 * release-note lines, and exactly two pill actions (Cancel / Update).
 */
@Composable
fun AppUpdateOverlay(
    update: AppUpdateAvailable,
    currentVersion: String,
    onCancel: () -> Unit,
    onUpdate: () -> Unit,
) {
    val colors = LocalKagiriColors.current
    val strings = LocalKagiriStrings.current
    val notes = appUpdateWhatsNew(update.body)
    val shape = RoundedCornerShape(26.dp)
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.glassFallback.copy(alpha = 0.97f),
                            colors.glassFallback.copy(alpha = 0.94f),
                        ),
                    ),
                )
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        listOf(colors.specularTop, colors.glassBorder),
                    ),
                    shape = shape,
                )
                .padding(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    KagiriLogo(size = 44.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.16f))
                            .border(0.75.dp, colors.activeBorder, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.cyan),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (update.sizeBytes != null) {
                                update.version + " · " +
                                    formatUpdateSize(update.sizeBytes)
                            } else {
                                update.version
                            },
                            color = if (colors.isDark) colors.cyan
                            else colors.primaryAction,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.updateAvailableTitle,
                        color = colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = strings.updateAvailableMessage.format(
                            update.version,
                            currentVersion.removeSuffix("-lite"),
                        ),
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    )
                }
                if (notes.isNotEmpty()) {
                    val boxShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(boxShape)
                            .background(colors.primary.copy(alpha = 0.08f))
                            .border(0.75.dp, colors.glassBorder, boxShape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = strings.whatsNew,
                            color = if (colors.isDark) colors.cyan
                            else colors.primaryAction,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        notes.forEach { line ->
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    Modifier
                                        .padding(top = 7.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(colors.cyan.copy(alpha = 0.7f)),
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(
                                    text = line,
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KagiriSecondaryButton(
                        text = strings.cancel,
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(44.dp),
                    )
                    KagiriPrimaryButton(
                        text = strings.updateAction,
                        onClick = onUpdate,
                        modifier = Modifier.weight(1f).height(44.dp),
                    )
                }
            }
        }
    }
}
