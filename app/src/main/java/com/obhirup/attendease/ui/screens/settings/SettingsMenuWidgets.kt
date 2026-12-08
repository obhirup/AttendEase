package com.obhirup.attendease.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.ui.components.AppCard
import com.obhirup.attendease.ui.theme.LocalAppPalette

@Immutable
data class SettingsMenuItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val iconColor: Color? = null,
    val trailingBadge: String? = null,
    val showIndicatorDot: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun SettingsMenuCardList(
    items: List<SettingsMenuItem>,
    modifier: Modifier = Modifier,
    itemSpacing: Dp = 14.dp,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        items.forEach { item ->
            SettingsMenuTileCard(item = item)
        }
    }
}

@Composable
private fun SettingsMenuTileCard(
    item: SettingsMenuItem,
) {
    val palette = LocalAppPalette.current
    val resolvedAccent = if (palette.monochromeMode) {
        palette.accent
    } else {
        item.iconColor ?: palette.accent
    }

    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = item.onClick,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(resolvedAccent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = resolvedAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            val hasSubtitle = !item.subtitle.isNullOrBlank()
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (hasSubtitle) 15.5.sp else 14.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.textPrimary,
                    maxLines = if (hasSubtitle) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hasSubtitle) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.subtitle.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                        ),
                        color = palette.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (item.showIndicatorDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(resolvedAccent),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (item.trailingBadge != null) {
                val badgeShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(resolvedAccent.copy(alpha = 0.12f), badgeShape)
                        .border(1.dp, resolvedAccent.copy(alpha = 0.30f), badgeShape)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = item.trailingBadge,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = resolvedAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.textMuted,
            )
        }
    }
}
