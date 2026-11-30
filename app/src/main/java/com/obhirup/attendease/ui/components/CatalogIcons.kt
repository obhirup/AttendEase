package com.obhirup.attendease.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Man
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.ui.graphics.vector.ImageVector
import com.obhirup.attendease.data.model.Teacher

data class SubjectIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Maps v0.2.0-beta subject icon IDs (`general`, `math`, ..., `sports`) and teacher icon keys
 * (`male` / `female`) to Material Icons so existing Flutter JSON backups map cleanly.
 */
object CatalogIcons {

    const val ICON_KEY_GENERAL = "general"
    const val ICON_KEY_MATH = "math"
    const val ICON_KEY_SCIENCE = "science"
    const val ICON_KEY_CODING = "coding"
    const val ICON_KEY_LANGUAGE = "language"
    const val ICON_KEY_HISTORY = "history"
    const val ICON_KEY_ECONOMICS = "economics"
    const val ICON_KEY_ARTS = "arts"
    const val ICON_KEY_BIOLOGY = "biology"
    const val ICON_KEY_SPORTS = "sports"

    val subjectPresets: List<SubjectIconOption> = listOf(
        SubjectIconOption(ICON_KEY_GENERAL, "General", Icons.AutoMirrored.Rounded.MenuBook),
        SubjectIconOption(ICON_KEY_MATH, "Math", Icons.Rounded.Calculate),
        SubjectIconOption(ICON_KEY_SCIENCE, "Science", Icons.Rounded.Science),
        SubjectIconOption(ICON_KEY_CODING, "Coding", Icons.Rounded.Computer),
        SubjectIconOption(ICON_KEY_LANGUAGE, "Language", Icons.Rounded.Translate),
        SubjectIconOption(ICON_KEY_HISTORY, "History", Icons.Rounded.HistoryEdu),
        SubjectIconOption(ICON_KEY_ECONOMICS, "Finance", Icons.Rounded.AccountBalance),
        SubjectIconOption(ICON_KEY_ARTS, "Arts", Icons.Rounded.Palette),
        SubjectIconOption(ICON_KEY_BIOLOGY, "Biology", Icons.Rounded.Biotech),
        SubjectIconOption(ICON_KEY_SPORTS, "Sports", Icons.Rounded.SportsBasketball),
    )

    private val subjectMap: Map<String, SubjectIconOption> =
        subjectPresets.associateBy { it.key }

    fun subjectIconForKey(key: String?): ImageVector =
        (subjectMap[key] ?: subjectPresets.first()).icon

    fun subjectLabelForKey(key: String?): String =
        (subjectMap[key] ?: subjectPresets.first()).label

    fun teacherIconForKey(key: String?): ImageVector =
        if (key == Teacher.ICON_FEMALE) Icons.Rounded.Woman else Icons.Rounded.Man
}
