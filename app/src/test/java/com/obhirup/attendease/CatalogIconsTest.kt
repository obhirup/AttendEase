package com.obhirup.attendease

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
import com.obhirup.attendease.data.model.Teacher
import com.obhirup.attendease.ui.components.CatalogIcons
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogIconsTest {

    @Test
    fun `all 10 subject icon IDs match v0_2_0-beta keys and labels`() {
        val expectedKeys = listOf(
            "general" to "General",
            "math" to "Math",
            "science" to "Science",
            "coding" to "Coding",
            "language" to "Language",
            "history" to "History",
            "economics" to "Finance",
            "arts" to "Arts",
            "biology" to "Biology",
            "sports" to "Sports",
        )

        assertEquals(10, CatalogIcons.subjectPresets.size)
        assertEquals(expectedKeys, CatalogIcons.subjectPresets.map { it.key to it.label })

        assertEquals(Icons.AutoMirrored.Rounded.MenuBook, CatalogIcons.subjectIconForKey("general"))
        assertEquals(Icons.Rounded.Calculate, CatalogIcons.subjectIconForKey("math"))
        assertEquals(Icons.Rounded.Science, CatalogIcons.subjectIconForKey("science"))
        assertEquals(Icons.Rounded.Computer, CatalogIcons.subjectIconForKey("coding"))
        assertEquals(Icons.Rounded.Translate, CatalogIcons.subjectIconForKey("language"))
        assertEquals(Icons.Rounded.HistoryEdu, CatalogIcons.subjectIconForKey("history"))
        assertEquals(Icons.Rounded.AccountBalance, CatalogIcons.subjectIconForKey("economics"))
        assertEquals(Icons.Rounded.Palette, CatalogIcons.subjectIconForKey("arts"))
        assertEquals(Icons.Rounded.Biotech, CatalogIcons.subjectIconForKey("biology"))
        assertEquals(Icons.Rounded.SportsBasketball, CatalogIcons.subjectIconForKey("sports"))

        // Unknown / null key falls back to general
        assertEquals(Icons.AutoMirrored.Rounded.MenuBook, CatalogIcons.subjectIconForKey(null))
        assertEquals(Icons.AutoMirrored.Rounded.MenuBook, CatalogIcons.subjectIconForKey("unknown_key"))
        assertEquals("General", CatalogIcons.subjectLabelForKey("unknown_key"))
    }

    @Test
    fun `teacher icon keys map male and female cleanly`() {
        assertEquals(Icons.Rounded.Man, CatalogIcons.teacherIconForKey(Teacher.ICON_MALE))
        assertEquals(Icons.Rounded.Woman, CatalogIcons.teacherIconForKey(Teacher.ICON_FEMALE))
        assertEquals(Icons.Rounded.Man, CatalogIcons.teacherIconForKey(null))
        assertEquals(Icons.Rounded.Man, CatalogIcons.teacherIconForKey("legacy_other"))
    }
}
