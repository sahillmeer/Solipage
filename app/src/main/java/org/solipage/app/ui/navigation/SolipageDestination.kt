package org.solipage.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.graphics.vector.ImageVector

enum class SolipageDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = "home",
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    LIBRARY(
        route = "library",
        label = "Library",
        selectedIcon = Icons.Rounded.LocalLibrary,
        unselectedIcon = Icons.Outlined.LocalLibrary
    ),
    COLLECTIONS(
        route = "collections",
        label = "Collections",
        selectedIcon = Icons.Rounded.CollectionsBookmark,
        unselectedIcon = Icons.Outlined.CollectionsBookmark
    ),
    NOTES(
        route = "notes",
        label = "Notes",
        selectedIcon = Icons.Rounded.EditNote,
        unselectedIcon = Icons.Outlined.EditNote
    ),
    ACTIVITY(
        route = "activity",
        label = "Activity",
        selectedIcon = Icons.Rounded.Schedule,
        unselectedIcon = Icons.Outlined.Schedule
    );

    companion object {
        const val READER_ROUTE = "reader/{documentId}?highlightId={highlightId}"
        fun readerRoute(documentId: Long, highlightId: Long? = null): String {
            return if (highlightId != null && highlightId > 0L) {
                "reader/$documentId?highlightId=$highlightId"
            } else {
                "reader/$documentId"
            }
        }
        fun fromRoute(route: String?): SolipageDestination? = entries.find { it.route == route }
    }
}
