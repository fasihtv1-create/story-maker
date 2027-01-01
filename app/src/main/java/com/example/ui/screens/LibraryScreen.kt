package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Story
import com.example.data.StoryStatus
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalStoryGlassPalette

enum class LibraryTab(val label: String) {
    ALL("My Stories"),
    FAVORITES("Favourites"),
    DRAFTS("Drafts"),
    COMPLETED("Completed"),
    RECENT("Recently Read")
}

@Composable
fun LibraryScreen(
    storiesState: DataUiState<List<Story>>,
    onOpenStory: (Story) -> Unit,
    onCreateStory: () -> Unit,
    onToggleFavorite: (Story) -> Unit,
    onRenameStory: (String, String) -> Unit,
    onToggleStatus: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStoryGlassPalette.current
    var activeTab by remember { mutableStateOf(LibraryTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Story?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Story?>(null) }

    val allStories = (storiesState as? DataUiState.Success)?.data.orEmpty()
    val displayedStories = remember(allStories, activeTab, searchQuery) {
        val byTab = when (activeTab) {
            LibraryTab.ALL -> allStories
            LibraryTab.FAVORITES -> allStories.filter { it.favorite }
            LibraryTab.DRAFTS -> allStories.filter { it.statusEnum == StoryStatus.DRAFT }
            LibraryTab.COMPLETED -> allStories.filter { it.statusEnum == StoryStatus.COMPLETED }
            LibraryTab.RECENT -> allStories.sortedByDescending { it.lastReadAt?.seconds ?: 0L }
        }
        if (searchQuery.isBlank()) byTab
        else byTab.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.genreEnum.displayName.contains(searchQuery, ignoreCase = true) ||
                it.synopsis.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Story Library",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Organize, rename, share, and revisit every tale",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter by title or genre…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.glassFill,
                    unfocusedContainerColor = palette.glassFill,
                    unfocusedBorderColor = palette.glassBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }

        when (storiesState) {
            is DataUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoStories,
                        title = "Library unavailable",
                        message = storiesState.message
                    )
                }
            }
            is DataUiState.Success -> {
                if (displayedStories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoStories,
                            title = "No stories in ${activeTab.label}",
                            message = "Start a new AI story or switch library tabs to view your collection.",
                            ctaLabel = "Create Story",
                            onCtaClick = onCreateStory
                        )
                    }
                } else {
                    items(displayedStories, key = { it.id }) { story ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            onClick = { onOpenStory(story) }
                        ) {
                            StoryRowCard(
                                story = story,
                                onOpen = { onOpenStory(story) },
                                onToggleFavorite = { onToggleFavorite(story) }
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                IconButton(
                                    onClick = {
                                        renameTarget = story
                                        renameText = story.title
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.DriveFileRenameOutline,
                                        contentDescription = "Rename story",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleStatus(story) }) {
                                    Icon(
                                        Icons.Rounded.DoneAll,
                                        contentDescription = "Toggle completed status",
                                        tint = if (story.statusEnum == StoryStatus.COMPLETED) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = buildString {
                                            appendLine(story.title)
                                            appendLine("${story.genreEnum.displayName} • ${story.writingStyle}")
                                            if (story.synopsis.isNotBlank()) {
                                                appendLine()
                                                appendLine(story.synopsis)
                                            }
                                            appendLine()
                                            append("Created with Story Maker AI")
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, story.title)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Share Story"))
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.cd_share),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleFavorite(story) }) {
                                    Icon(
                                        if (story.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = stringResource(R.string.cd_favorite),
                                        tint = if (story.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { deleteTarget = story }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        val target = renameTarget!!
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Story") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) onRenameStory(target.id, renameText)
                        renameTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Story?") },
            text = { Text("This will permanently remove \"${target.title}\" and all its chapters from your cloud library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteStory(target.id)
                        deleteTarget = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
