package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Chapter
import com.example.data.EndingType
import com.example.data.Story
import com.example.data.StoryCharacter
import com.example.data.StoryFontSize
import com.example.data.countWords
import com.example.ui.AiTaskState
import com.example.ui.DataUiState
import com.example.ui.components.GlassBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalStoryGlassPalette
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoryEditorScreen(
    story: Story,
    chaptersState: DataUiState<List<Chapter>>,
    allCharacters: List<StoryCharacter>,
    fontSize: StoryFontSize,
    autoSaveEnabled: Boolean,
    aiState: AiTaskState,
    onBack: () -> Unit,
    onToggleFavorite: (Story) -> Unit,
    onRenameStory: (String, String) -> Unit,
    onUpdateCharacters: (String, List<String>) -> Unit,
    onSaveChapter: (storyId: String, chapterId: String, title: String, content: String, silent: Boolean) -> Unit,
    onAddBlankChapter: (storyId: String, nextNumber: Long, title: String, onCreated: (String) -> Unit) -> Unit,
    onGenerateAiChapter: (story: Story, prev: List<Chapter>, chars: List<StoryCharacter>, idea: String, onCreated: (String) -> Unit) -> Unit,
    onDeleteChapter: (storyId: String, chapterId: String) -> Unit,
    onContinueStory: (Story, List<Chapter>, Chapter, List<StoryCharacter>, (String) -> Unit) -> Unit,
    onPlotTwist: (Story, Chapter, List<StoryCharacter>, (String) -> Unit) -> Unit,
    onRomanticDialogue: (Story, List<StoryCharacter>, String, (String) -> Unit) -> Unit,
    onImproveWriting: (Story, String, (String) -> Unit) -> Unit,
    onRewritePassage: (Story, String, String, (String) -> Unit) -> Unit,
    onChangeEnding: (Story, Chapter, EndingType, (String) -> Unit) -> Unit,
    onDismissAiError: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val palette = LocalStoryGlassPalette.current
    val chapters = (chaptersState as? DataUiState.Success)?.data.orEmpty()
    val linkedChars = remember(allCharacters, story.characterIds) {
        allCharacters.filter { it.id in story.characterIds }
    }

    var selectedChapterId by remember { mutableStateOf<String?>(null) }
    val activeChapter = remember(chapters, selectedChapterId) {
        chapters.firstOrNull { it.id == selectedChapterId } ?: chapters.firstOrNull()
    }

    var chapterTitle by remember(activeChapter?.id) { mutableStateOf(activeChapter?.title.orEmpty()) }
    var chapterContent by remember(activeChapter?.id) { mutableStateOf(activeChapter?.content.orEmpty()) }
    var saveStatus by remember(activeChapter?.id) { mutableStateOf("Saved") }

    // Pending AI proposal so user can Append, Replace, or Discard
    var pendingAiLabel by remember { mutableStateOf<String?>(null) }
    var pendingAiText by remember { mutableStateOf<String?>(null) }
    var pendingReplaceDefault by remember { mutableStateOf(false) }

    // Dialogs & sheets
    var showAiStudio by remember { mutableStateOf(false) }
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var newChapterIdea by remember { mutableStateOf("") }
    var showCastDialog by remember { mutableStateOf(false) }
    var showRewriteDialog by remember { mutableStateOf(false) }
    var rewritePassageText by remember { mutableStateOf("") }
    var rewriteInstruction by remember { mutableStateOf("") }
    var showEndingDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember(story.title) { mutableStateOf(story.title) }
    var showDeleteChapterDialog by remember { mutableStateOf(false) }

    // Keep local state in sync when chapter changes from Firestore initially
    LaunchedEffect(activeChapter?.id) {
        if (activeChapter != null && selectedChapterId != activeChapter.id) {
            selectedChapterId = activeChapter.id
        }
    }

    // Debounced auto-save
    LaunchedEffect(activeChapter?.id, chapterTitle, chapterContent, autoSaveEnabled) {
        val chap = activeChapter ?: return@LaunchedEffect
        val isDirty = chapterTitle != chap.title || chapterContent != chap.content
        if (!isDirty) {
            saveStatus = "Saved"
            return@LaunchedEffect
        }
        saveStatus = "Unsaved"
        if (autoSaveEnabled) {
            delay(1800L)
            saveStatus = "Saving…"
            onSaveChapter(story.id, chap.id, chapterTitle, chapterContent, true)
            saveStatus = "Saved"
        }
    }

    GlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            renameInput = story.title
                            showRenameDialog = true
                        }
                ) {
                    Text(
                        text = story.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (saveStatus == "Saved") Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$saveStatus • ${countWords(chapterContent)} words",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { showCastDialog = true }) {
                    Icon(Icons.Rounded.Groups, contentDescription = "Manage story characters")
                }
                IconButton(onClick = { onToggleFavorite(story) }) {
                    Icon(
                        if (story.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (story.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText(story.title, "$chapterTitle\n\n$chapterContent"))
                        onNotify("Chapter copied to clipboard!")
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy))
                }
                IconButton(
                    onClick = {
                        val fullText = buildString {
                            appendLine(story.title)
                            appendLine()
                            chapters.forEach { ch ->
                                appendLine(ch.title)
                                appendLine(if (ch.id == activeChapter?.id) chapterContent else ch.content)
                                appendLine()
                            }
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, story.title)
                            putExtra(Intent.EXTRA_TEXT, fullText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Story"))
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.cd_share))
                }
            }

            // Chapter Tabs Strip
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(chapters, key = { it.id }) { chap ->
                    val selected = chap.id == activeChapter?.id
                    FilterChip(
                        selected = selected,
                        onClick = { selectedChapterId = chap.id },
                        label = { Text("Ch ${chap.chapterNumber}") },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .clickable {
                                newChapterIdea = ""
                                showAddChapterDialog = true
                            }
                            .testTag("add_chapter_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Chapter",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Main Editor Scroll Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (chaptersState is DataUiState.Loading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (activeChapter != null) {
                    // Chapter title + delete icon
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = chapterTitle,
                            onValueChange = { chapterTitle = it },
                            label = { Text("Chapter Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_chapter_title_input")
                        )
                        if (chapters.size > 1) {
                            IconButton(onClick = { showDeleteChapterDialog = true }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete chapter",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // Active AI streaming status
                    AnimatedVisibility(visible = aiState is AiTaskState.Loading || aiState is AiTaskState.Streaming) {
                        val statusLabel = when (aiState) {
                            is AiTaskState.Loading -> aiState.label
                            is AiTaskState.Streaming -> aiState.label
                            else -> ""
                        }
                        val streamText = (aiState as? AiTaskState.Streaming)?.previewText.orEmpty()
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(statusLabel, style = MaterialTheme.typography.titleSmall)
                            }
                            if (streamText.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = streamText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = LoraFontFamily,
                                        lineHeight = 23.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // AI error card
                    AnimatedVisibility(visible = aiState is AiTaskState.Error) {
                        val msg = (aiState as? AiTaskState.Error)?.message.orEmpty()
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onDismissAiError) { Text("OK") }
                            }
                        }
                    }

                    // Pending AI Result Proposal Card (Append / Replace / Discard)
                    AnimatedVisibility(visible = pendingAiText != null) {
                        val suggestion = pendingAiText.orEmpty()
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = pendingAiLabel ?: "AI Suggestion",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = LoraFontFamily,
                                        lineHeight = 23.sp
                                    )
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        chapterContent = if (pendingReplaceDefault) {
                                            suggestion
                                        } else {
                                            if (chapterContent.isBlank()) suggestion else "$chapterContent\n\n$suggestion"
                                        }
                                        pendingAiText = null
                                        pendingAiLabel = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (pendingReplaceDefault) "Replace" else "Append")
                                }
                                if (!pendingReplaceDefault) {
                                    OutlinedButton(
                                        onClick = {
                                            chapterContent = suggestion
                                            pendingAiText = null
                                            pendingAiLabel = null
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Replace") }
                                }
                                TextButton(onClick = {
                                    pendingAiText = null
                                    pendingAiLabel = null
                                }) { Text("Discard") }
                            }
                        }
                    }

                    // Main Chapter Writing Surface
                    OutlinedTextField(
                        value = chapterContent,
                        onValueChange = { chapterContent = it },
                        placeholder = {
                            Text(
                                "Begin writing your scene, or tap AI Studio below to continue, add a twist, or craft dialogue…",
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFontFamily)
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = LoraFontFamily,
                            fontSize = fontSize.editorSp.sp,
                            lineHeight = fontSize.lineHeightSp.sp
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 320.dp)
                            .testTag("editor_content_input")
                    )

                    Spacer(Modifier.height(12.dp))
                }
            }

            // Bottom Action Bar (Save + AI Writing Studio)
            Surface(
                color = palette.navBarFill,
                border = BorderStroke(1.dp, palette.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            activeChapter?.let { chap ->
                                saveStatus = "Saving…"
                                onSaveChapter(story.id, chap.id, chapterTitle, chapterContent, false)
                                saveStatus = "Saved"
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                    GradientActionButton(
                        text = "AI Writing Studio",
                        onClick = { showAiStudio = true },
                        icon = Icons.Rounded.AutoAwesome,
                        enabled = activeChapter != null && aiState !is AiTaskState.Loading && aiState !is AiTaskState.Streaming,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_ai_studio_button")
                    )
                }
            }
        }
    }

    // AI Writing Studio Bottom Sheet
    if (showAiStudio && activeChapter != null) {
        ModalBottomSheet(onDismissRequest = { showAiStudio = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("AI Writing Studio", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Enhance this chapter using Gemini AI — you approve every change.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AiToolRow(
                    icon = Icons.Rounded.FastForward,
                    title = "Continue My Story",
                    subtitle = "Seamlessly add 2–4 new paragraphs with continuity"
                ) {
                    showAiStudio = false
                    onContinueStory(story, chapters, activeChapter.copy(title = chapterTitle, content = chapterContent), linkedChars) { result ->
                        pendingAiLabel = "Story Continuation"
                        pendingReplaceDefault = false
                        pendingAiText = result
                    }
                }
                AiToolRow(
                    icon = Icons.Rounded.Psychology,
                    title = "Generate a Plot Twist",
                    subtitle = "Introduce an unexpected, believable turn"
                ) {
                    showAiStudio = false
                    onPlotTwist(story, activeChapter.copy(title = chapterTitle, content = chapterContent), linkedChars) { result ->
                        pendingAiLabel = "Plot Twist"
                        pendingReplaceDefault = false
                        pendingAiText = result
                    }
                }
                AiToolRow(
                    icon = Icons.Rounded.VolunteerActivism,
                    title = "Create Romantic Dialogue",
                    subtitle = "Write a tender, cinematic exchange between leads"
                ) {
                    showAiStudio = false
                    onRomanticDialogue(story, linkedChars, "tender and heartfelt") { result ->
                        pendingAiLabel = "Romantic Dialogue"
                        pendingReplaceDefault = false
                        pendingAiText = result
                    }
                }
                AiToolRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Improve Writing",
                    subtitle = "Polish imagery, pacing, and dialogue clarity"
                ) {
                    showAiStudio = false
                    onImproveWriting(story, chapterContent) { result ->
                        pendingAiLabel = "Polished Chapter"
                        pendingReplaceDefault = true
                        pendingAiText = result
                    }
                }
                AiToolRow(
                    icon = Icons.Rounded.Edit,
                    title = "Rewrite a Paragraph",
                    subtitle = "Paste any passage and specify your tone"
                ) {
                    showAiStudio = false
                    rewritePassageText = chapterContent.split("\n\n").lastOrNull().orEmpty()
                    rewriteInstruction = ""
                    showRewriteDialog = true
                }
                AiToolRow(
                    icon = Icons.Rounded.TheaterComedy,
                    title = "Change Story Ending",
                    subtitle = "Craft a Happy, Sad, or Unexpected finale"
                ) {
                    showAiStudio = false
                    showEndingDialog = true
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Add Chapter Dialog (Blank or AI Generated)
    if (showAddChapterDialog) {
        val nextNum = (chapters.maxOfOrNull { it.chapterNumber } ?: 0L) + 1L
        AlertDialog(
            onDismissRequest = { showAddChapterDialog = false },
            title = { Text("Add Chapter $nextNum") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Create a blank chapter or let AI write Chapter $nextNum continuing your existing plot & cast.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newChapterIdea,
                        onValueChange = { newChapterIdea = it },
                        label = { Text("Chapter title or direction (optional)") },
                        placeholder = { Text("e.g., The secret behind the tower") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddChapterDialog = false
                        onGenerateAiChapter(story, chapters, linkedChars, newChapterIdea) { newId ->
                            selectedChapterId = newId
                        }
                    }
                ) { Text("AI Write") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddChapterDialog = false
                        onAddBlankChapter(
                            story.id,
                            nextNum,
                            newChapterIdea.ifBlank { "Chapter $nextNum" }
                        ) { newId -> selectedChapterId = newId }
                    }
                ) { Text("Blank Chapter") }
            }
        )
    }

    // Rewrite Passage Dialog
    if (showRewriteDialog && activeChapter != null) {
        AlertDialog(
            onDismissRequest = { showRewriteDialog = false },
            title = { Text("Rewrite Paragraph") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rewritePassageText,
                        onValueChange = { rewritePassageText = it },
                        label = { Text("Passage to rewrite") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rewriteInstruction,
                        onValueChange = { rewriteInstruction = it },
                        label = { Text("How should it feel?") },
                        placeholder = { Text("More poetic, tense, funnier, shorter…") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val original = rewritePassageText
                        showRewriteDialog = false
                        if (original.isNotBlank()) {
                            onRewritePassage(story, original, rewriteInstruction) { rewritten ->
                                pendingAiLabel = "Rewritten Passage"
                                pendingReplaceDefault = false
                                pendingAiText = rewritten
                            }
                        }
                    }
                ) { Text("Rewrite") }
            },
            dismissButton = {
                TextButton(onClick = { showRewriteDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Change Ending Dialog
    if (showEndingDialog && activeChapter != null) {
        AlertDialog(
            onDismissRequest = { showEndingDialog = false },
            title = { Text("Choose New Ending") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EndingType.entries.forEach { ending ->
                        GlassCard(
                            onClick = {
                                showEndingDialog = false
                                onChangeEnding(
                                    story,
                                    activeChapter.copy(title = chapterTitle, content = chapterContent),
                                    ending
                                ) { newEndingText ->
                                    pendingAiLabel = "${ending.displayName} Ending"
                                    pendingReplaceDefault = false
                                    pendingAiText = newEndingText
                                }
                            },
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(ending.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(ending.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEndingDialog = false }) { Text("Close") }
            }
        )
    }

    // Manage Story Cast Dialog
    if (showCastDialog) {
        val tempSelected = remember(story.characterIds) { mutableStateListOf(*story.characterIds.toTypedArray()) }
        AlertDialog(
            onDismissRequest = { showCastDialog = false },
            title = { Text("Story Cast") },
            text = {
                if (allCharacters.isEmpty()) {
                    Text("No characters created yet. Add characters in the Cast tab to link them here.")
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allCharacters.forEach { ch ->
                            val selected = ch.id in tempSelected
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) tempSelected.remove(ch.id) else tempSelected.add(ch.id)
                                },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                label = { Text(ch.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateCharacters(story.id, tempSelected.toList())
                    showCastDialog = false
                }) { Text("Save Cast") }
            },
            dismissButton = {
                TextButton(onClick = { showCastDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Story") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameInput.isNotBlank()) onRenameStory(story.id, renameInput)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteChapterDialog && activeChapter != null) {
        AlertDialog(
            onDismissRequest = { showDeleteChapterDialog = false },
            title = { Text("Delete Chapter ${activeChapter.chapterNumber}?") },
            text = { Text("This chapter will be permanently removed and remaining chapters will renumber automatically.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteChapter(story.id, activeChapter.id)
                    selectedChapterId = null
                    showDeleteChapterDialog = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChapterDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AiToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(
                label = "AI",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
