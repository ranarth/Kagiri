package ranarth.kagiri.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

@Composable
fun kagiriSwitchColors(): SwitchColors {
    val colors = LocalKagiriColors.current
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = colors.switchCheckedTrack,
        checkedBorderColor = if (colors.isDark) colors.cyan.copy(alpha = 0.45f) else colors.switchCheckedTrack,
        uncheckedThumbColor = if (colors.isDark) colors.onSurfaceVariant else colors.switchUncheckedThumb,
        uncheckedTrackColor = colors.switchUncheckedTrack,
        uncheckedBorderColor = colors.switchUncheckedBorder,
        disabledCheckedThumbColor = Color.White.copy(alpha = 0.7f),
        disabledCheckedTrackColor = colors.switchCheckedTrack.copy(alpha = 0.45f),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = colors.switchUncheckedThumb.copy(alpha = 0.55f),
        disabledUncheckedTrackColor = colors.switchUncheckedTrack.copy(alpha = 0.6f),
        disabledUncheckedBorderColor = colors.switchUncheckedBorder.copy(alpha = 0.6f),
    )
}

@Composable
fun kagiriSliderColors(): SliderColors {
    val colors = LocalKagiriColors.current
    return SliderDefaults.colors(
        thumbColor = colors.primaryAction,
        activeTrackColor = colors.primaryAction,
        inactiveTrackColor = colors.onSurface.copy(alpha = 0.18f),
        activeTickColor = Color.White.copy(alpha = 0.55f),
        inactiveTickColor = colors.onSurface.copy(alpha = 0.30f),
    )
}

@Composable
fun KagiriSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val colors = LocalKagiriColors.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        label = "kagiriSwitchThumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color.White else colors.switchUncheckedThumb,
        label = "kagiriSwitchThumbColor",
    )
    val trackBrush = if (checked) {
        colors.primaryActionBrush(listOf(colors.primaryAction, colors.primaryAction))
    } else {
        SolidColor(colors.switchUncheckedTrack)
    }
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(999.dp))
            .background(trackBrush)
            .border(
                width = 1.dp,
                color = if (checked) Color.Transparent else colors.switchUncheckedBorder,
                shape = RoundedCornerShape(999.dp),
            )
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) tr("On") else tr("Off")
                if (contentDescription != null) this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset, y = 2.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}
