package com.obhirup.attendease.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obhirup.attendease.data.model.ClassSession
import com.obhirup.attendease.data.model.Subject
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.domain.formatTeacherInitials
import com.obhirup.attendease.ui.theme.AppColors
import com.obhirup.attendease.ui.theme.LocalAppPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object AvatarBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(64) {}

    fun get(path: String): Bitmap? = cache.get(path)

    fun put(path: String, bitmap: Bitmap) {
        cache.put(path, bitmap)
    }
}

@Composable
private fun rememberLocalBitmap(imagePath: String?): Bitmap? {
    val cached = remember(imagePath) {
        if (imagePath.isNullOrBlank()) null else AvatarBitmapCache.get(imagePath)
    }
    val bitmap by produceState(initialValue = cached, key1 = imagePath) {
        if (imagePath.isNullOrBlank()) {
            value = null
            return@produceState
        }
        AvatarBitmapCache.get(imagePath)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(imagePath)
                if (!file.exists()) return@runCatching null
                BitmapFactory.decodeFile(file.absolutePath)?.also { decoded ->
                    AvatarBitmapCache.put(imagePath, decoded)
                }
            }.getOrNull()
        }
    }
    return bitmap
}

@Composable
fun SubjectAvatar(
    subject: Subject,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    tintColorOverride: Color? = null,
) {
    val palette = LocalAppPalette.current
    val badgeColor = if (palette.monochromeMode) {
        palette.accent
    } else {
        tintColorOverride ?: subject.colorValue?.let { Color(it.toInt()) } ?: palette.accent
    }
    val bitmap = rememberLocalBitmap(subject.imagePath)
    val shape = RoundedCornerShape(cornerRadius)

    if (bitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(width = 1.5.dp, color = badgeColor.copy(alpha = 0.45f), shape = shape),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = subject.name,
                contentScale = ContentScale.Crop,
                colorFilter = FocusModeMedia.colorFilterFor(palette.monochromeMode),
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(color = badgeColor.copy(alpha = 0.14f), shape = shape)
                .border(width = 1.dp, color = badgeColor.copy(alpha = 0.35f), shape = shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CatalogIcons.subjectIconForKey(subject.iconKey),
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
fun TeacherAvatar(
    teacher: Teacher,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val palette = LocalAppPalette.current
    val bitmap = rememberLocalBitmap(teacher.imagePath)

    if (bitmap != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(width = 1.5.dp, color = palette.accent.copy(alpha = 0.45f), shape = CircleShape),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = teacher.name,
                contentScale = ContentScale.Crop,
                colorFilter = FocusModeMedia.colorFilterFor(palette.monochromeMode),
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        val isFemale = teacher.normalizedIcon == Teacher.ICON_FEMALE
        val badgeColor = if (!palette.monochromeMode && isFemale) {
            AppColors.FemaleTeacherBadge
        } else {
            palette.accent
        }
        val iconColor = if (!palette.monochromeMode && isFemale) {
            if (palette.isDark) AppColors.FemaleTeacherIconDark else AppColors.FemaleTeacherIconLight
        } else {
            palette.accent
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(color = badgeColor.copy(alpha = 0.16f), shape = CircleShape)
                .border(width = 1.dp, color = badgeColor.copy(alpha = 0.40f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CatalogIcons.teacherIconForKey(teacher.normalizedIcon),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}

@Composable
fun SessionSubjectAvatar(
    session: ClassSession,
    resolvedSubject: Subject?,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    cornerRadius: Dp = 10.dp,
    tintColorOverride: Color? = null,
) {
    val displaySubject = resolvedSubject ?: Subject(
        id = session.subjectId.orEmpty(),
        name = session.subject,
        iconKey = CatalogIcons.ICON_KEY_GENERAL,
        colorValue = session.colorValue,
    )
    SubjectAvatar(
        subject = displaySubject,
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        tintColorOverride = tintColorOverride,
    )
}

@Composable
fun SessionTeacherBadge(
    session: ClassSession,
    resolvedTeacher: Teacher?,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 38.dp,
    maxWidth: Dp = 76.dp,
    useInitials: Boolean = false,
) {
    val palette = LocalAppPalette.current
    val teacherName = resolvedTeacher?.name
        ?: session.teacherName?.trim()?.takeIf { it.isNotEmpty() }
        ?: return
    val displayLabel = if (useInitials) {
        formatTeacherInitials(teacherName).ifEmpty { teacherName }
    } else {
        teacherName
    }

    Column(
        modifier = modifier.widthIn(min = avatarSize, max = maxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (resolvedTeacher != null) {
            val shadowModifier = if (palette.amoledMode || palette.monochromeMode || palette.disableTranslucency) {
                Modifier
            } else {
                Modifier.shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = palette.navBarShadowColor,
                    spotColor = palette.navBarShadowColor,
                )
            }
            Box(modifier = shadowModifier) {
                TeacherAvatar(teacher = resolvedTeacher, size = avatarSize)
            }
        } else {
            Box(
                modifier = Modifier
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(color = palette.accent.copy(alpha = 0.10f), shape = CircleShape)
                    .border(width = 1.5.dp, color = palette.accent.copy(alpha = 0.38f), shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(avatarSize * 0.54f),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = displayLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.textSecondary,
        )
    }
}

@Composable
fun SessionTimeRoomRow(
    session: ClassSession,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 11.5.sp,
) {
    val palette = LocalAppPalette.current
    val text = if (session.room.isNotBlank()) {
        "${session.timeFormatted}  •  ${session.room}"
    } else {
        session.timeFormatted
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.AccessTime,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
            ),
            color = palette.textSecondary,
        )
    }
}

/**
 * Collapsible single-row subject icon selector showing 3 presets + a "More" toggle by default,
 * expanding cleanly to all 10 presets + a "Less" toggle.
 */
@Composable
fun SubjectIconPicker(
    selectedIconKey: String,
    colorValue: Long?,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val collapsedCount = 3
    val columns = 4
    var expanded by remember(selectedIconKey) {
        val idx = CatalogIcons.subjectPresets.indexOfFirst { it.key == selectedIconKey }
        mutableStateOf(idx >= collapsedCount)
    }
    val accent = if (palette.monochromeMode) {
        palette.accent
    } else {
        colorValue?.let { Color(it.toInt()) } ?: palette.accent
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = AppTransitions.tweenSpec(
                    disableAnimations = palette.disableAnimations,
                    normalMillis = 220,
                ),
            ),
    ) {
        if (!expanded) {
            val firstThree = CatalogIcons.subjectPresets.take(collapsedCount)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                firstThree.forEach { opt ->
                    IconPresetTile(
                        option = opt,
                        isSelected = selectedIconKey == opt.key,
                        accent = accent,
                        onClick = { onSelected(opt.key) },
                        modifier = Modifier.weight(1f),
                    )
                }
                IconToggleTile(
                    icon = Icons.Rounded.ExpandMore,
                    label = "More",
                    accent = palette.accent,
                    onClick = { expanded = true },
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            val tiles: List<@Composable (Modifier) -> Unit> = buildList {
                CatalogIcons.subjectPresets.forEach { opt ->
                    add { mod ->
                        IconPresetTile(
                            option = opt,
                            isSelected = selectedIconKey == opt.key,
                            accent = accent,
                            onClick = { onSelected(opt.key) },
                            modifier = mod,
                        )
                    }
                }
                add { mod ->
                    IconToggleTile(
                        icon = Icons.Rounded.ExpandLess,
                        label = "Less",
                        accent = palette.accent,
                        onClick = { expanded = false },
                        modifier = mod,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tiles.chunked(columns).forEach { rowTiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (col in 0 until columns) {
                            if (col < rowTiles.size) {
                                rowTiles[col](Modifier.weight(1f))
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconPresetTile(
    option: SubjectIconOption,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = if (isSelected) accent.copy(alpha = 0.16f) else palette.surfaceSubtle,
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) accent else palette.border,
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = option.icon,
                contentDescription = option.label,
                tint = if (isSelected) accent else palette.textPrimary,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = option.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = palette.textPrimary,
            )
        }
    }
}

@Composable
private fun IconToggleTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = accent.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
        border = BorderStroke(width = 1.dp, color = accent.copy(alpha = 0.40f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
        }
    }
}
