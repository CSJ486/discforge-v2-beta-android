package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity renders dashboard switches light mode and opens about creator links`() {
        composeRule.onNodeWithText("DiscForge Studio").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.onNodeWithTag("theme_light").performClick()
        composeRule.onNodeWithTag("settings_open_about_button").performScrollTo().performClick()
        composeRule.onNodeWithText("RiziqMaulana").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("AKA CSJArchive, CSJA, and CSJ486").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("social_github").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.onNodeWithTag("theme_light").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DiscForge", appName)
    }

    @Test
    fun `vcd template archive preserves exact directory hierarchy and builds valid iso`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vcdRoot = VcdAuthoringEngine.loadVcdTemplateTree(
            context = context,
            volumeLabel = "TEST_VCD",
            preserveLegacyAutorunFiles = true
        )

        val topNamesUpper = vcdRoot.children.map { it.name.uppercase() }.toSet()
        assertTrue(
            "Expected core VCD directories, found: $topNamesUpper",
            topNamesUpper.containsAll(setOf("VCD", "EXT", "MPEGAV", "SEGMENT", "CDI"))
        )

        val vcdFolder = vcdRoot.children.filterIsInstance<DiscFolder>()
            .first { it.name.equals("VCD", ignoreCase = true) }
        val vcdFilesUpper = vcdFolder.children.map { it.name.uppercase() }.toSet()
        assertTrue(vcdFilesUpper.containsAll(setOf("ENTRIES.VCD", "INFO.VCD", "LOT.VCD", "PSD.VCD")))

        val extFolder = vcdRoot.children.filterIsInstance<DiscFolder>()
            .first { it.name.equals("EXT", ignoreCase = true) }
        val extFilesUpper = extFolder.children.map { it.name.uppercase() }.toSet()
        assertTrue(extFilesUpper.containsAll(setOf("LOT_X.VCD", "PSD_X.VCD", "SCANDATA.DAT")))

        // Verify toggling legacy autorun files excludes them if present in the archive
        val cleanVcdRoot = VcdAuthoringEngine.loadVcdTemplateTree(
            context = context,
            volumeLabel = "TEST_VCD",
            preserveLegacyAutorunFiles = false
        )
        val cleanTopNamesUpper = cleanVcdRoot.children.map { it.name.uppercase() }.toSet()
        assertFalse(cleanTopNamesUpper.contains("VCD_PLAY.EXE"))
        assertFalse(cleanTopNamesUpper.contains("AUTORUN.INF"))
        assertFalse(cleanTopNamesUpper.contains("DESKTOP.INI"))

        // Build actual VCD ISO image from the template tree
        val outFile = File(tempFolder.root, "vcd_template.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(context))
        FileOutputStream(outFile).use { os ->
            val progress = writer.writeImage(
                root = vcdRoot,
                fsConfig = FileSystemConfig(
                    preset = FileSystemPreset.ISO_9660,
                    isoLevel = Iso9660Level.LEVEL_1,
                    includeJoliet = false
                ),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "TEST_VCD"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        val reader = IsoImageReader()
        reader.openLocalFile(outFile).use { src ->
            val inspected = reader.inspectImage(src, outFile.name, "")
            assertTrue(inspected.integrity.isValid)
            assertTrue(inspected.entries.any { it.path.equals("/VCD/INFO.VCD", ignoreCase = true) })
            assertTrue(inspected.entries.any { it.path.equals("/EXT/SCANDATA.DAT", ignoreCase = true) })
        }
    }

    @Test
    fun `audio cd template loads supported formats banner and opens cue editor`() {
        composeRule.onNodeWithTag("nav_templates").performClick()
        composeRule.onNodeWithTag("templates_list").performScrollToNode(hasTestTag("template_audio_cd"))
        composeRule.onNodeWithTag("template_audio_cd").performClick()
        composeRule.onNodeWithTag("author_content_list").performScrollToNode(hasText("Audio CD (.BIN/.CUE) 16-bit PCM Tracks"))
        composeRule.onNodeWithText("Audio CD (.BIN/.CUE) 16-bit PCM Tracks").assertIsDisplayed()
        composeRule.onNodeWithTag("author_content_list").performScrollToNode(hasTestTag("open_cue_editor_button"))
        composeRule.onNodeWithTag("open_cue_editor_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("cue_sheet_editor_input").performScrollTo().assertIsDisplayed()
    }
}
