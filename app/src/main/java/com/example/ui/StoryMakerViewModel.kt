package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.friendlyFirestoreMessage
import com.example.data.Chapter
import com.example.data.EndingType
import com.example.data.PreferencesRepository
import com.example.data.Story
import com.example.data.StoryAiService
import com.example.data.StoryCharacter
import com.example.data.StoryGenerationRequest
import com.example.data.StoryGenre
import com.example.data.StoryIdea
import com.example.data.StoryLength
import com.example.data.StoryRepository
import com.example.data.StoryStatus
import com.example.data.UserPreferences
import com.example.data.UserProfile
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StoryMakerVM"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class Streaming(val label: String, val previewText: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

@OptIn(ExperimentalCoroutinesApi::class)
class StoryMakerViewModel(
    private val userId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val repository: StoryRepository,
    private val aiService: StoryAiService,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences()
        )

    val storiesState: StateFlow<DataUiState<List<Story>>> = repository.observeStories()
        .map<List<Story>, DataUiState<List<Story>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(DataUiState.Error(friendlyFirestoreMessage(root, "Failed to load stories.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    val charactersState: StateFlow<DataUiState<List<StoryCharacter>>> = repository.observeCharacters()
        .map<List<StoryCharacter>, DataUiState<List<StoryCharacter>>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(DataUiState.Error(friendlyFirestoreMessage(root, "Failed to load characters.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    val profileState: StateFlow<DataUiState<UserProfile?>> = repository.observeProfile()
        .map<UserProfile?, DataUiState<UserProfile?>> { DataUiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            emit(DataUiState.Error(friendlyFirestoreMessage(root, "Failed to load profile.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    private val _activeStoryId = MutableStateFlow<String?>(null)
    val activeStoryId: StateFlow<String?> = _activeStoryId.asStateFlow()

    val activeChaptersState: StateFlow<DataUiState<List<Chapter>>> = _activeStoryId
        .flatMapLatest { storyId ->
            if (storyId.isNullOrBlank()) {
                flowOf(DataUiState.Success(emptyList()))
            } else {
                repository.observeChapters(storyId)
                    .map<List<Chapter>, DataUiState<List<Chapter>>> { DataUiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        emit(DataUiState.Error(friendlyFirestoreMessage(root, "Failed to load chapters.")))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Success(emptyList())
        )

    private val _aiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiState: StateFlow<AiTaskState> = _aiState.asStateFlow()

    private val _storyIdeas = MutableStateFlow<List<StoryIdea>>(emptyList())
    val storyIdeas: StateFlow<List<StoryIdea>> = _storyIdeas.asStateFlow()

    private val _isLoadingIdeas = MutableStateFlow(false)
    val isLoadingIdeas: StateFlow<Boolean> = _isLoadingIdeas.asStateFlow()

    private val _ideasError = MutableStateFlow<String?>(null)
    val ideasError: StateFlow<String?> = _ideasError.asStateFlow()

    private val _backstoryDraft = MutableStateFlow("")
    val backstoryDraft: StateFlow<String> = _backstoryDraft.asStateFlow()

    private val _isGeneratingBackstory = MutableStateFlow(false)
    val isGeneratingBackstory: StateFlow<Boolean> = _isGeneratingBackstory.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(userDisplayName, userEmail)
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun clearAiState() {
        _aiState.value = AiTaskState.Idle
    }

    fun openStory(storyId: String) {
        _activeStoryId.value = storyId
        viewModelScope.launch {
            repository.markStoryRead(storyId)
        }
    }

    fun closeStory() {
        _activeStoryId.value = null
    }

    // --- Story Generation ---
    fun generateNewStory(
        request: StoryGenerationRequest,
        onStoryCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Weaving Chapter 1…")
            try {
                val prose = aiService.generateStory(request) { partial ->
                    _aiState.value = AiTaskState.Streaming("Writing your story…", partial)
                }
                val finalTitle = request.title.trim().ifBlank {
                    "${request.genre.displayName} Tale"
                }
                val synopsis = prose.replace("\n", " ").trim().take(240)
                val charIds = request.selectedCharacters.map { it.id }.filter { it.isNotBlank() }

                val createResult = repository.createStoryWithFirstChapter(
                    title = finalTitle,
                    genre = request.genre,
                    synopsis = synopsis,
                    language = request.language,
                    writingStyle = request.writingStyle,
                    endingType = request.endingType,
                    storyLength = request.storyLength,
                    characterIds = charIds,
                    firstChapterTitle = "Chapter 1: The Beginning",
                    firstChapterContent = prose,
                    firstChapterSummary = synopsis
                )
                createResult.onSuccess { (storyId, _) ->
                    _aiState.value = AiTaskState.Idle
                    _activeStoryId.value = storyId
                    _snackbarMessage.value = "Story created and saved to cloud!"
                    onStoryCreated(storyId)
                }.onFailure { err ->
                    _aiState.value = AiTaskState.Error(
                        friendlyFirestoreMessage(err, "Generated story could not be saved.")
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Story generation timed out", e)
                _aiState.value = AiTaskState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Story generation failed", e)
                _aiState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Story generation failed. Check your connection."
                )
            }
        }
    }

    fun createBlankStory(
        title: String,
        genre: StoryGenre,
        language: String,
        onStoryCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createStoryWithFirstChapter(
                title = title.ifBlank { "Untitled Story" },
                genre = genre,
                synopsis = "",
                language = language,
                writingStyle = "Cinematic",
                endingType = EndingType.HAPPY,
                storyLength = StoryLength.MEDIUM,
                characterIds = emptyList(),
                firstChapterTitle = "Chapter 1",
                firstChapterContent = ""
            )
            result.onSuccess { (storyId, _) ->
                _activeStoryId.value = storyId
                onStoryCreated(storyId)
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Could not create story.")
            }
        }
    }

    // --- Story Library Operations ---
    fun toggleFavorite(story: Story) {
        viewModelScope.launch {
            repository.toggleStoryFavorite(story.id, !story.favorite)
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not update favourite.") }
        }
    }

    fun renameStory(storyId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameStory(storyId, newTitle)
                .onSuccess { _snackbarMessage.value = "Story renamed." }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not rename story.") }
        }
    }

    fun toggleStoryStatus(story: Story) {
        val next = if (story.statusEnum == StoryStatus.DRAFT) StoryStatus.COMPLETED else StoryStatus.DRAFT
        viewModelScope.launch {
            repository.updateStoryStatus(story.id, next)
                .onSuccess {
                    _snackbarMessage.value = if (next == StoryStatus.COMPLETED) "Marked as completed!" else "Moved back to drafts."
                }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not update status.") }
        }
    }

    fun updateStoryCharacters(storyId: String, characterIds: List<String>) {
        viewModelScope.launch {
            repository.updateStoryFields(storyId, mapOf("characterIds" to characterIds.distinct().take(20)))
                .onSuccess { _snackbarMessage.value = "Story cast updated." }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not update cast.") }
        }
    }

    fun deleteStory(storyId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess {
                    if (_activeStoryId.value == storyId) _activeStoryId.value = null
                    _snackbarMessage.value = "Story deleted."
                    onDeleted()
                }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not delete story.") }
        }
    }

    // --- Chapter Operations ---
    fun saveChapter(
        storyId: String,
        chapterId: String,
        title: String,
        content: String,
        silent: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val summary = content.replace("\n", " ").trim().take(260)
            repository.saveChapter(storyId, chapterId, title, content, summary)
                .onSuccess {
                    if (!silent) _snackbarMessage.value = "Chapter saved to cloud."
                    onSaved()
                }
                .onFailure {
                    _snackbarMessage.value = friendlyFirestoreMessage(it, "Auto-save failed.")
                }
        }
    }

    fun addBlankChapter(
        storyId: String,
        nextNumber: Long,
        title: String,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.addChapter(
                storyId = storyId,
                chapterNumber = nextNumber,
                title = title.ifBlank { "Chapter $nextNumber" },
                content = ""
            ).onSuccess { chapterId ->
                _snackbarMessage.value = "Chapter $nextNumber added."
                onCreated(chapterId)
            }.onFailure {
                _snackbarMessage.value = friendlyFirestoreMessage(it, "Failed to add chapter.")
            }
        }
    }

    fun deleteChapter(storyId: String, chapterId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChapter(storyId, chapterId)
                .onSuccess {
                    _snackbarMessage.value = "Chapter deleted."
                    onDeleted()
                }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not delete chapter.") }
        }
    }

    // --- Editor AI Actions ---
    fun continueCurrentChapter(
        story: Story,
        allChapters: List<Chapter>,
        currentChapter: Chapter,
        characters: List<StoryCharacter>,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Continuing story…", {
        aiService.continueStory(
            story = story,
            previousChapters = allChapters.filter { it.chapterNumber < currentChapter.chapterNumber },
            currentChapter = currentChapter,
            characters = characters,
            onPartial = { partial -> _aiState.value = AiTaskState.Streaming("Continuing story…", partial) }
        )
    }, onResult)

    fun generateAiNextChapter(
        story: Story,
        previousChapters: List<Chapter>,
        characters: List<StoryCharacter>,
        chapterIdea: String,
        onCreated: (String) -> Unit
    ) {
        val nextNum = (previousChapters.maxOfOrNull { it.chapterNumber } ?: 0L) + 1L
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading("Drafting Chapter $nextNum…")
            try {
                val prose = aiService.generateNextChapter(
                    story = story,
                    previousChapters = previousChapters,
                    characters = characters,
                    newChapterNumber = nextNum,
                    chapterIdea = chapterIdea,
                    onPartial = { partial ->
                        _aiState.value = AiTaskState.Streaming("Drafting Chapter $nextNum…", partial)
                    }
                )
                val title = if (chapterIdea.isNotBlank()) {
                    "Chapter $nextNum: ${chapterIdea.trim().take(36)}"
                } else {
                    "Chapter $nextNum"
                }
                repository.addChapter(
                    storyId = story.id,
                    chapterNumber = nextNum,
                    title = title,
                    content = prose,
                    summary = prose.replace("\n", " ").trim().take(260)
                ).onSuccess { newId ->
                    _aiState.value = AiTaskState.Idle
                    _snackbarMessage.value = "Chapter $nextNum generated!"
                    onCreated(newId)
                }.onFailure { err ->
                    _aiState.value = AiTaskState.Error(friendlyFirestoreMessage(err, "Failed to save new chapter."))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Next chapter generation timed out", e)
                _aiState.value = AiTaskState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Next chapter generation failed", e)
                _aiState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate chapter.")
            }
        }
    }

    fun generatePlotTwist(
        story: Story,
        currentChapter: Chapter,
        characters: List<StoryCharacter>,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Crafting a plot twist…", {
        aiService.generatePlotTwist(story, currentChapter, characters) { partial ->
            _aiState.value = AiTaskState.Streaming("Crafting a plot twist…", partial)
        }
    }, onResult)

    fun generateRomanticDialogue(
        story: Story,
        characters: List<StoryCharacter>,
        mood: String,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Writing romantic dialogue…", {
        aiService.generateRomanticDialogue(story, characters, mood) { partial ->
            _aiState.value = AiTaskState.Streaming("Writing romantic dialogue…", partial)
        }
    }, onResult)

    fun improveChapterWriting(
        story: Story,
        text: String,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Polishing prose…", {
        aiService.improveWriting(story, text) { partial ->
            _aiState.value = AiTaskState.Streaming("Polishing prose…", partial)
        }
    }, onResult)

    fun rewritePassage(
        story: Story,
        passage: String,
        instruction: String,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Rewriting passage…", {
        aiService.rewriteParagraph(story, passage, instruction) { partial ->
            _aiState.value = AiTaskState.Streaming("Rewriting passage…", partial)
        }
    }, onResult)

    fun changeStoryEnding(
        story: Story,
        currentChapter: Chapter,
        newEnding: EndingType,
        onResult: (String) -> Unit
    ) = runEditorAiTask("Reimagining ${newEnding.displayName.lowercase()} ending…", {
        val text = aiService.changeEnding(story, currentChapter, newEnding) { partial ->
            _aiState.value = AiTaskState.Streaming("Crafting ${newEnding.displayName} ending…", partial)
        }
        repository.updateStoryEnding(story.id, newEnding)
        text
    }, onResult)

    private fun runEditorAiTask(
        label: String,
        block: suspend () -> String,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            _aiState.value = AiTaskState.Loading(label)
            try {
                val result = block()
                _aiState.value = AiTaskState.Idle
                onResult(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI action timed out: $label", e)
                _aiState.value = AiTaskState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI action failed: $label", e)
                _aiState.value = AiTaskState.Error(e.localizedMessage ?: "AI action failed.")
            }
        }
    }

    // --- Story Ideas ---
    fun fetchStoryIdeas(genre: StoryGenre?, language: String) {
        viewModelScope.launch {
            _isLoadingIdeas.value = true
            _ideasError.value = null
            try {
                _storyIdeas.value = aiService.generateStoryIdeas(genre, language)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Ideas generation timed out", e)
                _ideasError.value = "Request timed out. Try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Ideas generation failed", e)
                _ideasError.value = e.localizedMessage ?: "Could not generate story ideas."
            } finally {
                _isLoadingIdeas.value = false
            }
        }
    }

    // --- Characters ---
    fun saveCharacter(character: StoryCharacter, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCharacter(character)
                .onSuccess {
                    _snackbarMessage.value = if (character.id.isBlank()) "Character added!" else "Character updated!"
                    onSaved()
                }
                .onFailure {
                    _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not save character.")
                }
        }
    }

    fun deleteCharacter(characterId: String) {
        viewModelScope.launch {
            repository.deleteCharacter(characterId)
                .onSuccess { _snackbarMessage.value = "Character removed." }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not delete character.") }
        }
    }

    fun generateBackstory(
        name: String,
        age: String,
        role: String,
        appearance: String,
        personality: String,
        language: String,
        onCompleted: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isGeneratingBackstory.value = true
            _backstoryDraft.value = ""
            try {
                val backstory = aiService.generateCharacterBackstory(
                    name = name,
                    age = age,
                    role = role,
                    appearance = appearance,
                    personality = personality,
                    language = language,
                    onPartial = { _backstoryDraft.value = it }
                )
                onCompleted(backstory)
                _snackbarMessage.value = "Backstory generated!"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Backstory timed out", e)
                _snackbarMessage.value = "Backstory request timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Backstory generation failed", e)
                _snackbarMessage.value = e.localizedMessage ?: "Failed to generate backstory."
            } finally {
                _isGeneratingBackstory.value = false
            }
        }
    }

    // --- Profile & Settings ---
    fun updateProfile(displayName: String, penName: String, bio: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, penName, bio)
                .onSuccess { _snackbarMessage.value = "Profile saved." }
                .onFailure { _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not save profile.") }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDefaultLanguage(language: String) {
        viewModelScope.launch { preferencesRepository.setDefaultLanguage(language) }
    }

    fun setFontSize(size: com.example.data.StoryFontSize) {
        viewModelScope.launch { preferencesRepository.setFontSize(size) }
    }

    fun setAutoSave(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoSaveEnabled(enabled) }
    }

    fun deleteAllCloudData(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAllUserData()
                .onSuccess {
                    _activeStoryId.value = null
                    _snackbarMessage.value = "All cloud stories and characters deleted."
                    onComplete()
                }
                .onFailure {
                    _snackbarMessage.value = friendlyFirestoreMessage(it, "Failed to clear cloud data.")
                }
        }
    }
}
