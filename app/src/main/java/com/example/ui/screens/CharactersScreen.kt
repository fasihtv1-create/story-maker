package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CHARACTER_ACCENT_SWATCHES
import com.example.data.StoryCharacter
import com.example.data.parseHexColor
import com.example.ui.DataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharactersScreen(
    charactersState: DataUiState<List<StoryCharacter>>,
    defaultLanguage: String,
    isGeneratingBackstory: Boolean,
    backstoryDraft: String,
    onSaveCharacter: (StoryCharacter, () -> Unit) -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onGenerateBackstory: (
        name: String,
        age: String,
        role: String,
        appearance: String,
        personality: String,
        language: String,
        onCompleted: (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingCharacter by remember { mutableStateOf<StoryCharacter?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<StoryCharacter?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Character Creator",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Design memorable casts with AI backstories",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        editingCharacter = StoryCharacter()
                        showSheet = true
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("add_character_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create character", tint = Color.White)
                }
            }
        }

        when (charactersState) {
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
                        icon = Icons.Rounded.Groups,
                        title = "Couldn't load characters",
                        message = charactersState.message
                    )
                }
            }
            is DataUiState.Success -> {
                val chars = charactersState.data
                if (chars.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "No characters yet",
                            message = "Create your protagonists, rivals, and mentors here — then attach multiple characters to any story.",
                            ctaLabel = "Create First Character",
                            onCtaClick = {
                                editingCharacter = StoryCharacter()
                                showSheet = true
                            }
                        )
                    }
                } else {
                    items(chars, key = { it.id }) { character ->
                        val accent = parseHexColor(character.accentHex)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("character_card_${character.id}"),
                            onClick = {
                                editingCharacter = character
                                showSheet = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(accent, Color(0xFFEC4899)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = character.name.take(2).uppercase().ifBlank { "?" },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = character.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (character.role.isNotBlank()) {
                                            StatusPill(
                                                label = character.role,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        if (character.age.isNotBlank()) {
                                            StatusPill(
                                                label = "Age ${character.age}",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingCharacter = character
                                        showSheet = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit character")
                                }
                                IconButton(onClick = { deleteTarget = character }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete character",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (character.personality.isNotBlank() || character.background.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = character.background.ifBlank { character.personality },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val traits = listOfNotNull(
                                character.hairColor.takeIf { it.isNotBlank() }?.let { "Hair: $it" },
                                character.eyeColor.takeIf { it.isNotBlank() }?.let { "Eyes: $it" }
                            )
                            if (traits.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    traits.forEach { t ->
                                        StatusPill(
                                            label = t,
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSheet && editingCharacter != null) {
        val initial = editingCharacter!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var name by remember(initial.id) { mutableStateOf(initial.name) }
        var age by remember(initial.id) { mutableStateOf(initial.age) }
        var role by remember(initial.id) { mutableStateOf(initial.role.ifBlank { "Protagonist" }) }
        var appearance by remember(initial.id) { mutableStateOf(initial.appearance) }
        var personality by remember(initial.id) { mutableStateOf(initial.personality) }
        var hairColor by remember(initial.id) { mutableStateOf(initial.hairColor) }
        var eyeColor by remember(initial.id) { mutableStateOf(initial.eyeColor) }
        var clothing by remember(initial.id) { mutableStateOf(initial.clothing) }
        var background by remember(initial.id) { mutableStateOf(initial.background) }
        var relationships by remember(initial.id) { mutableStateOf(initial.relationships) }
        var accentHex by remember(initial.id) { mutableStateOf(initial.accentHex.ifBlank { CHARACTER_ACCENT_SWATCHES.first() }) }

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (initial.id.isBlank()) "Create Character" else "Edit Character",
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name *") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(2f)
                            .testTag("char_name_input")
                    )
                    OutlinedTextField(
                        value = age,
                        onValueChange = { age = it },
                        label = { Text("Age") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Role (Protagonist, Rival, Mentor…)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hairColor,
                        onValueChange = { hairColor = it },
                        label = { Text("Hair Color") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = eyeColor,
                        onValueChange = { eyeColor = it },
                        label = { Text("Eye Color") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    label = { Text("Appearance") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    label = { Text("Personality") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clothing,
                    onValueChange = { clothing = it },
                    label = { Text("Signature Clothing") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relationships,
                    onValueChange = { relationships = it },
                    label = { Text("Relationships") },
                    placeholder = { Text("e.g., Sister to Amina, secret rival to Leo") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Backstory", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            onGenerateBackstory(
                                name.ifBlank { "Unnamed Hero" },
                                age.ifBlank { "20" },
                                role.ifBlank { "Protagonist" },
                                appearance,
                                personality,
                                defaultLanguage
                            ) { generated ->
                                background = generated
                            }
                        },
                        enabled = !isGeneratingBackstory,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("generate_backstory_button")
                    ) {
                        if (isGeneratingBackstory) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isGeneratingBackstory) "Writing…" else "AI Backstory")
                    }
                }
                OutlinedTextField(
                    value = if (isGeneratingBackstory && backstoryDraft.isNotBlank()) backstoryDraft else background,
                    onValueChange = { background = it },
                    placeholder = { Text("Write or generate an unforgettable character backstory…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Avatar Accent", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CHARACTER_ACCENT_SWATCHES.forEach { hex ->
                        val color = parseHexColor(hex)
                        val selected = accentHex == hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    BorderStroke(
                                        if (selected) 3.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f)
                                    ),
                                    CircleShape
                                )
                                .clickable { accentHex = hex }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                GradientActionButton(
                    text = if (initial.id.isBlank()) "Save Character" else "Update Character",
                    onClick = {
                        onSaveCharacter(
                            initial.copy(
                                name = name,
                                age = age,
                                role = role,
                                appearance = appearance,
                                personality = personality,
                                hairColor = hairColor,
                                eyeColor = eyeColor,
                                clothing = clothing,
                                background = background,
                                relationships = relationships,
                                accentHex = accentHex
                            )
                        ) { showSheet = false }
                    },
                    enabled = name.isNotBlank() && !isGeneratingBackstory,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_character_button")
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove Character?") },
            text = { Text("Delete \"${target.name}\" from your character roster?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCharacter(target.id)
                    deleteTarget = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
