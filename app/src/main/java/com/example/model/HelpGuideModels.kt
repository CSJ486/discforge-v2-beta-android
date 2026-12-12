package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.i18n.HelpGuideStrings
import com.example.ui.viewmodel.AppDestination

enum class HelpCategory(
    val title: String,
    val shortTitle: String,
    val rangeLabel: String,
    val icon: ImageVector
) {
    GETTING_STARTED(
        title = "Getting Started & Workspace",
        shortTitle = "Workspace",
        rangeLabel = "01–08",
        icon = Icons.Filled.RocketLaunch
    ),
    FILESYSTEMS(
        title = "Filesystems & Metadata",
        shortTitle = "Filesystems",
        rangeLabel = "09–16",
        icon = Icons.Filled.Storage
    ),
    BOOTABLE_DISCS(
        title = "Bootable Discs & El Torito",
        shortTitle = "Bootable",
        rangeLabel = "17–24",
        icon = Icons.Filled.Album
    ),
    AUDIO_CD_CDG(
        title = "Audio CD, CD+G & CD-Extra",
        shortTitle = "Audio & CD+G",
        rangeLabel = "25–32",
        icon = Icons.Filled.LibraryMusic
    ),
    MEDIA_TEMPLATES(
        title = "Mixed-Mode, VCD, DVD & BD",
        shortTitle = "Media Discs",
        rangeLabel = "33–40",
        icon = Icons.Filled.BuildCircle
    ),
    CONTAINERS_CONVERTER(
        title = "Containers & CDs Converter",
        shortTitle = "Converter",
        rangeLabel = "41–48",
        icon = Icons.Filled.SwapHoriz
    ),
    EXPLORER_DISCUTILS(
        title = "Explorer, Ripper & DiscUtils",
        shortTitle = "Explorer",
        rangeLabel = "49–56",
        icon = Icons.Filled.FolderOpen
    ),
    PRO_TOOLS_SETTINGS(
        title = "Audio Pro, Capacity & Settings",
        shortTitle = "Tools",
        rangeLabel = "57–64",
        icon = Icons.Filled.GraphicEq
    )
}

data class HelpTopic(
    val number: Int,
    val id: String,
    val category: HelpCategory,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val proTip: String,
    val relatedDestination: AppDestination? = null,
    val tags: List<String> = emptyList()
)

object HelpGuideRepository {

    val allTopics: List<HelpTopic> by lazy {
        (helpTopicsPart1 + helpTopicsPart2).sortedBy { it.number }
    }

    fun topicsForCategory(category: HelpCategory?): List<HelpTopic> {
        return if (category == null) allTopics else allTopics.filter { it.category == category }
    }

    fun searchTopics(
        query: String,
        category: HelpCategory? = null,
        localized: HelpGuideStrings? = null
    ): List<HelpTopic> {
        val base = topicsForCategory(category).map { topic ->
            localized?.resolveTopic(topic) ?: topic
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter { topic ->
            val catTitle = localized?.categoryTitle(topic.category) ?: topic.category.title
            topic.number.toString().padStart(2, '0').contains(q) ||
                topic.title.lowercase().contains(q) ||
                topic.summary.lowercase().contains(q) ||
                topic.proTip.lowercase().contains(q) ||
                catTitle.lowercase().contains(q) ||
                topic.steps.any { it.lowercase().contains(q) } ||
                topic.tags.any { it.lowercase().contains(q) }
        }
    }

    fun findTopicById(id: String?, localized: HelpGuideStrings? = null): HelpTopic? {
        if (id == null) return null
        val raw = allTopics.firstOrNull { it.id == id } ?: return null
        return localized?.resolveTopic(raw) ?: raw
    }
}
