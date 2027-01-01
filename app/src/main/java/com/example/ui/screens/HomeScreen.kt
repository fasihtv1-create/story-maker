package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Story
import com.example.data.StoryGenre
import com.example.data.StoryStatus
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GenreArtworkCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalStoryGlassPalette

@Composable
fun HomeScreen(
    displayName: String,
    storiesState: DataUiState<List<Story>>,
    characterCount: Int,
    onCreateStoryClick: (StoryGenre?) -> Unit,
    onOpenIdeasClick: () -> Unit,
    onOpenStory: (Story) -> Unit,
    onToggleFavorite: (Story) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val firstName = displayName.trim().substringBefore(" ").ifBlank { "Writer" }
    val palette = LocalStoryGlassPalette.current

    val stories = (storiesState as? DataUiState.Success)?.data.orEmpty()
    val filteredStories = remember(stories, searchQuery) {
        if (searchQuery.isBlank()) stories
        else stories.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.genreEnum.displayName.contains(searchQuery, ignoreCase = true) ||
                it.synopsis.contains(searchQuery, ignoreCase = true)
        }
    }
    val recentStories = remember(filteredStories) { filteredStories.take(6) }
    val favoriteStories = remember(stories) { stories.filter { it.favorite } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Welcome Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back, $firstName",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stories.size} stories • $characterCount characters synced",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accentBrush)
                        .clickable { onOpenIdeasClick() }
                        .testTag("home_ideas_icon_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = "Generate Story Ideas",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Hero Banner Card with Create New Story CTA
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_home_banner)
            } else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.2f)
                    .clip(RoundedCornerShape(26.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_home_banner,
                    contentDescription = "Writer's sanctuary banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x281B0A33), Color(0xE01A0830))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Surface(
                        color = Color(0x66FFFFFF),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "✨ AI Story Studio",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Turn a spark into your next chapter",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 2
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GradientActionButton(
                            text = stringResource(R.string.home_create_new),
                            onClick = { onCreateStoryClick(null) },
                            icon = Icons.Rounded.AutoAwesome,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_new_story_button")
                        )
                        Surface(
                            color = Color(0x40FFFFFF),
                            border = BorderStroke(1.dp, Color(0x88FFFFFF)),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenIdeasClick() }
                                .testTag("inspire_ideas_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Ideas",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search Stories Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.home_search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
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
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = palette.glassBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input")
            )
        }

        // Trending Story Genres
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(R.string.home_trending_genres)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(StoryGenre.entries, key = { it.name }) { genre ->
                        GenreArtworkCard(
                            genre = genre,
                            onClick = { onCreateStoryClick(genre) }
                        )
                    }
                }
            }
        }

        // Recently Created Stories
        item {
            SectionHeader(
                title = stringResource(R.string.home_recent),
                actionLabel = if (stories.isNotEmpty()) "See all" else null,
                onActionClick = onOpenLibrary
            )
        }

        when (storiesState) {
            is DataUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoStories,
                        title = "Unable to sync stories",
                        message = storiesState.message
                    )
                }
            }
            is DataUiState.Success -> {
                if (recentStories.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoStories,
                            title = if (searchQuery.isBlank()) "Your bookshelf awaits" else "No matching stories",
                            message = if (searchQuery.isBlank()) {
                                "Tap Create New Story to craft your very first AI-powered tale across 11 genres."
                            } else {
                                "Try a different title, genre, or keyword."
                            },
                            ctaLabel = if (searchQuery.isBlank()) "Create First Story" else null,
                            onCtaClick = if (searchQuery.isBlank()) { { onCreateStoryClick(null) } } else null
                        )
                    }
                } else {
                    items(recentStories, key = { "recent_${it.id}" }) { story ->
                        StoryRowCard(
                            story = story,
                            onOpen = { onOpenStory(story) },
                            onToggleFavorite = { onToggleFavorite(story) }
                        )
                    }
                }
            }
        }

        // Favourite Stories Carousel
        item {
            AnimatedVisibility(visible = favoriteStories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = stringResource(R.string.home_favorites))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favoriteStories, key = { "fav_${it.id}" }) { story ->
                            FavoriteMiniCard(
                                story = story,
                                onClick = { onOpenStory(story) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StoryRowCard(
    story: Story,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val genre = story.genreEnum
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("story_card_${story.id}"),
        onClick = onOpen,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(genre.gradientStart, genre.gradientEnd))),
                contentAlignment = Alignment.Center
            ) {
                Text(text = genre.emoji, fontSize = 26.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = story.title.ifBlank { "Untitled Story" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = story.synopsis.ifBlank { "${genre.displayName} • ${story.writingStyle}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = genre.displayName,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    StatusPill(
                        label = if (story.statusEnum == StoryStatus.COMPLETED) "Completed" else "Draft",
                        containerColor = if (story.statusEnum == StoryStatus.COMPLETED) {
                            Color(0x2610B981)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (story.statusEnum == StoryStatus.COMPLETED) {
                            Color(0xFF047857)
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                    Text(
                        text = "${story.chapterCount} ch • ${story.wordCount} w",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (story.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (story.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FavoriteMiniCard(
    story: Story,
    onClick: () -> Unit
) {
    val genre = story.genreEnum
    Box(
        modifier = Modifier
            .width(176.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(genre.gradientStart, genre.gradientEnd)))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = genre.emoji, fontSize = 22.sp)
                Icon(
                    Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = story.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${story.chapterCount} chapters • ${story.language}",
                style = MaterialTheme.typography.labelSmall.copy(color = Color.White.copy(alpha = 0.85f)),
                maxLines = 1
            )
        }
    }
}
