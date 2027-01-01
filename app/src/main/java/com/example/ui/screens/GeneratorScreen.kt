package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EndingType
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.StoryCharacter
import com.example.data.StoryGenerationRequest
import com.example.data.StoryGenre
import com.example.data.StoryIdea
import com.example.data.StoryLength
import com.example.data.WRITING_STYLES
import com.example.ui.AiTaskState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.LoraFontFamily

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    initialGenre: StoryGenre?,
    prefillIdea: StoryIdea?,
    defaultLanguage: String,
    characters: List<StoryCharacter>,
    aiState: AiTaskState,
    onGenerateStory: (StoryGenerationRequest) -> Unit,
    onCreateBlankStory: (String, StoryGenre, String) -> Unit,
    onOpenIdeas: (StoryGenre?) -> Unit,
    onDismissError: () -> Unit,
    onClearPrefillIdea: () -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var selectedGenre by remember(initialGenre) { mutableStateOf(initialGenre ?: StoryGenre.FANTASY) }
    var mainCharName by remember { mutableStateOf("") }
    var mainCharAge by remember { mutableStateOf("") }
    var secondCharName by remember { mutableStateOf("") }
    var secondCharAge by remember { mutableStateOf("") }
    var storyLength by remember { mutableStateOf(StoryLength.MEDIUM) }
    var language by remember(defaultLanguage) { mutableStateOf(defaultLanguage) }
    var endingType by remember { mutableStateOf(EndingType.HAPPY) }
    var writingStyle by remember { mutableStateOf(WRITING_STYLES.first()) }
    var extraPremise by remember { mutableStateOf("") }
    var langMenuExpanded by remember { mutableStateOf(false) }
    val selectedCharIds = remember { mutableStateListOf<String>() }

    LaunchedEffect(prefillIdea) {
        if (prefillIdea != null) {
            title = prefillIdea.title
            selectedGenre = StoryGenre.fromRaw(prefillIdea.genre)
            extraPremise = listOf(prefillIdea.logline, prefillIdea.twistHint)
                .filter { it.isNotBlank() }
                .joinToString(" Twist idea: ")
            onClearPrefillIdea()
        }
    }

    val isBusy = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Story Generator",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Craft an original tale with Gemini AI",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenIdeas(selectedGenre) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("generator_ideas_button")
                    ) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ideas")
                    }
                }
            }

            // Streaming / Error feedback banner
            item {
                AnimatedVisibility(visible = aiState is AiTaskState.Error) {
                    val msg = (aiState as? AiTaskState.Error)?.message.orEmpty()
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Generation issue",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { onDismissError() }
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Title & Premise
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Story Basics", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Story Title") },
                        placeholder = { Text("e.g., Whispers of the Lavender Sea") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generator_title_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = extraPremise,
                        onValueChange = { extraPremise = it },
                        label = { Text("Premise or Plot Spark (optional)") },
                        placeholder = { Text("What happens first, or any special detail you want included…") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generator_premise_input")
                    )
                }
            }

            // Genre Selector (all 11 categories)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Story Genre", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryGenre.entries.forEach { genre ->
                            FilterChip(
                                selected = selectedGenre == genre,
                                onClick = { selectedGenre = genre },
                                label = { Text("${genre.emoji} ${genre.displayName}") },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            }

            // Characters section
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Characters", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = mainCharName,
                            onValueChange = { mainCharName = it },
                            label = { Text("Main Character") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(2f)
                                .testTag("generator_main_char_input")
                        )
                        OutlinedTextField(
                            value = mainCharAge,
                            onValueChange = { mainCharAge = it },
                            label = { Text("Age") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = secondCharName,
                            onValueChange = { secondCharName = it },
                            label = { Text("Second Character") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = secondCharAge,
                            onValueChange = { secondCharAge = it },
                            label = { Text("Age") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (characters.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Or attach saved characters (${selectedCharIds.size} selected)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            characters.forEach { ch ->
                                val selected = ch.id in selectedCharIds
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (selected) selectedCharIds.remove(ch.id)
                                        else selectedCharIds.add(ch.id)
                                    },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(ch.name) },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Length, Language, Ending, Style
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Style & Tone", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    Text("Story Length", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StoryLength.entries.forEach { len ->
                            val selected = storyLength == len
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { storyLength = len }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = len.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = len.targetWords,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Ending Type", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EndingType.entries.forEach { end ->
                            FilterChip(
                                selected = endingType == end,
                                onClick = { endingType = end },
                                label = { Text(end.displayName) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    ExposedDropdownMenuBox(
                        expanded = langMenuExpanded,
                        onExpandedChange = { langMenuExpanded = !langMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = language,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Language") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langMenuExpanded) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = langMenuExpanded,
                            onDismissRequest = { langMenuExpanded = false }
                        ) {
                            SUPPORTED_LANGUAGES.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        language = lang
                                        langMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("Writing Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WRITING_STYLES.forEach { style ->
                            FilterChip(
                                selected = writingStyle == style,
                                onClick = { writingStyle = style },
                                label = { Text(style) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }
            }

            // Generate + Blank buttons
            item {
                GradientActionButton(
                    text = "Generate Story with AI",
                    onClick = {
                        val attached = characters.filter { it.id in selectedCharIds }
                        onGenerateStory(
                            StoryGenerationRequest(
                                title = title,
                                genre = selectedGenre,
                                mainCharacterName = mainCharName,
                                mainCharacterAge = mainCharAge,
                                secondCharacterName = secondCharName,
                                secondCharacterAge = secondCharAge,
                                storyLength = storyLength,
                                language = language,
                                endingType = endingType,
                                writingStyle = writingStyle,
                                extraPremise = extraPremise,
                                selectedCharacters = attached
                            )
                        )
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    isLoading = isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_story_button")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onCreateBlankStory(title, selectedGenre, language) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("create_blank_story_button")
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start with a Blank Canvas")
                }
            }
        }

        // Full-overlay Streaming Preview while AI is writing
        if (aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming) {
            val label = when (aiState) {
                is AiTaskState.Loading -> aiState.label
                is AiTaskState.Streaming -> aiState.label
                else -> ""
            }
            val preview = (aiState as? AiTaskState.Streaming)?.previewText.orEmpty()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xA6140924))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = preview.ifBlank { "Imagining scenes, characters, and opening lines…" },
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = LoraFontFamily,
                                lineHeight = 25.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
