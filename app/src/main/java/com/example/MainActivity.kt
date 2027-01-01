package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.PreferencesRepository
import com.example.data.StoryAiService
import com.example.data.StoryGenre
import com.example.data.StoryIdea
import com.example.data.StoryRepository
import com.example.data.UserPreferences
import com.example.ui.DataUiState
import com.example.ui.StoryMakerViewModel
import com.example.ui.components.GlassBackdrop
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharactersScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IdeasBottomSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryEditorScreen
import com.example.ui.theme.LocalStoryGlassPalette
import com.example.ui.theme.StoryMakerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    LIBRARY("library", "Library", Icons.Rounded.Book, Icons.Outlined.Book),
    CREATE("create", "Create", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    CHARACTERS("characters", "Cast", Icons.Rounded.Groups, Icons.Outlined.Groups),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent BEFORE Compose UI / ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val context = applicationContext
            val preferencesRepo = remember(context) { PreferencesRepository(context) }
            val prefs by preferencesRepo.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())

            StoryMakerTheme(themeMode = prefs.themeMode) {
                StoryMakerRoot(preferencesRepository = preferencesRepo)
            }
        }
    }
}

@Composable
private fun StoryMakerRoot(
    preferencesRepository: PreferencesRepository
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val user = currentUser!!
        val uid = user.uid
        key(uid) {
            AuthenticatedStoryApp(
                uid = uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                preferencesRepository = preferencesRepository,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedStoryApp(
    uid: String,
    displayName: String,
    email: String,
    preferencesRepository: PreferencesRepository,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: StoryMakerViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                StoryMakerViewModel(
                    userId = uid,
                    userDisplayName = displayName,
                    userEmail = email,
                    repository = StoryRepository(db),
                    aiService = StoryAiService(),
                    preferencesRepository = preferencesRepository
                )
            }
        }
    )

    val storiesState by vm.storiesState.collectAsStateWithLifecycle()
    val charactersState by vm.charactersState.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val activeStoryId by vm.activeStoryId.collectAsStateWithLifecycle()
    val activeChaptersState by vm.activeChaptersState.collectAsStateWithLifecycle()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val storyIdeas by vm.storyIdeas.collectAsStateWithLifecycle()
    val isLoadingIdeas by vm.isLoadingIdeas.collectAsStateWithLifecycle()
    val ideasError by vm.ideasError.collectAsStateWithLifecycle()
    val backstoryDraft by vm.backstoryDraft.collectAsStateWithLifecycle()
    val isGeneratingBackstory by vm.isGeneratingBackstory.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearSnackbar()
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var generatorInitialGenre by remember { mutableStateOf<StoryGenre?>(null) }
    var prefillIdea by remember { mutableStateOf<StoryIdea?>(null) }
    var showIdeasSheet by remember { mutableStateOf(false) }
    var ideasInitialGenre by remember { mutableStateOf<StoryGenre?>(null) }

    val stories = (storiesState as? DataUiState.Success)?.data.orEmpty()
    val characters = (charactersState as? DataUiState.Success)?.data.orEmpty()
    val profile = (profileState as? DataUiState.Success)?.data
    val activeStory = remember(stories, activeStoryId) {
        stories.firstOrNull { it.id == activeStoryId }
    }

    if (activeStory != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            StoryEditorScreen(
                story = activeStory,
                chaptersState = activeChaptersState,
                allCharacters = characters,
                fontSize = preferences.fontSize,
                autoSaveEnabled = preferences.autoSaveEnabled,
                aiState = aiState,
                onBack = { vm.closeStory() },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onRenameStory = { id, newTitle -> vm.renameStory(id, newTitle) },
                onUpdateCharacters = { id, charIds -> vm.updateStoryCharacters(id, charIds) },
                onSaveChapter = { sId, cId, t, content, silent ->
                    vm.saveChapter(sId, cId, t, content, silent)
                },
                onAddBlankChapter = { sId, num, t, cb -> vm.addBlankChapter(sId, num, t, cb) },
                onGenerateAiChapter = { s, prev, chars, idea, cb ->
                    vm.generateAiNextChapter(s, prev, chars, idea, cb)
                },
                onDeleteChapter = { sId, cId -> vm.deleteChapter(sId, cId) },
                onContinueStory = { s, allCh, curr, chars, cb ->
                    vm.continueCurrentChapter(s, allCh, curr, chars, cb)
                },
                onPlotTwist = { s, curr, chars, cb -> vm.generatePlotTwist(s, curr, chars, cb) },
                onRomanticDialogue = { s, chars, mood, cb ->
                    vm.generateRomanticDialogue(s, chars, mood, cb)
                },
                onImproveWriting = { s, text, cb -> vm.improveChapterWriting(s, text, cb) },
                onRewritePassage = { s, passage, instruction, cb ->
                    vm.rewritePassage(s, passage, instruction, cb)
                },
                onChangeEnding = { s, curr, ending, cb ->
                    vm.changeStoryEnding(s, curr, ending, cb)
                },
                onDismissAiError = { vm.clearAiState() },
                onNotify = { vm.showMessage(it) }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 72.dp, start = 16.dp, end = 16.dp)
            )
        }
        return
    }

    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val palette = LocalStoryGlassPalette.current
    GlassBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                Surface(
                    color = palette.navBarFill,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(durationMillis = 220),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                label = "main_tab_crossfade"
            ) { tab ->
                when (tab) {
                    AppTab.HOME -> HomeScreen(
                        displayName = profile?.displayName?.ifBlank { displayName } ?: displayName,
                        storiesState = storiesState,
                        characterCount = characters.size,
                        onCreateStoryClick = { genre ->
                            generatorInitialGenre = genre
                            currentTab = AppTab.CREATE
                        },
                        onOpenIdeasClick = {
                            ideasInitialGenre = null
                            showIdeasSheet = true
                        },
                        onOpenStory = { vm.openStory(it.id) },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onOpenLibrary = { currentTab = AppTab.LIBRARY }
                    )

                    AppTab.LIBRARY -> LibraryScreen(
                        storiesState = storiesState,
                        onOpenStory = { vm.openStory(it.id) },
                        onCreateStory = { currentTab = AppTab.CREATE },
                        onToggleFavorite = { vm.toggleFavorite(it) },
                        onRenameStory = { id, title -> vm.renameStory(id, title) },
                        onToggleStatus = { vm.toggleStoryStatus(it) },
                        onDeleteStory = { vm.deleteStory(it) }
                    )

                    AppTab.CREATE -> GeneratorScreen(
                        initialGenre = generatorInitialGenre,
                        prefillIdea = prefillIdea,
                        defaultLanguage = preferences.defaultLanguage,
                        characters = characters,
                        aiState = aiState,
                        onGenerateStory = { request ->
                            vm.generateNewStory(request) { _ ->
                                // Active story opens automatically via activeStoryId
                            }
                        },
                        onCreateBlankStory = { title, genre, language ->
                            vm.createBlankStory(title, genre, language) { _ -> }
                        },
                        onOpenIdeas = { genre ->
                            ideasInitialGenre = genre
                            showIdeasSheet = true
                        },
                        onDismissError = { vm.clearAiState() },
                        onClearPrefillIdea = { prefillIdea = null }
                    )

                    AppTab.CHARACTERS -> CharactersScreen(
                        charactersState = charactersState,
                        defaultLanguage = preferences.defaultLanguage,
                        isGeneratingBackstory = isGeneratingBackstory,
                        backstoryDraft = backstoryDraft,
                        onSaveCharacter = { ch, onDone -> vm.saveCharacter(ch, onDone) },
                        onDeleteCharacter = { id -> vm.deleteCharacter(id) },
                        onGenerateBackstory = { name, age, role, app, pers, lang, onDone ->
                            vm.generateBackstory(name, age, role, app, pers, lang, onDone)
                        }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        displayName = displayName,
                        email = email,
                        profile = profile,
                        stories = stories,
                        characterCount = characters.size,
                        preferences = preferences,
                        onUpdateProfile = { name, pen, bio -> vm.updateProfile(name, pen, bio) },
                        onThemeModeChange = { vm.setThemeMode(it) },
                        onDefaultLanguageChange = { vm.setDefaultLanguage(it) },
                        onFontSizeChange = { vm.setFontSize(it) },
                        onAutoSaveChange = { vm.setAutoSave(it) },
                        onDeleteAllData = { vm.deleteAllCloudData() },
                        onLogout = {
                            signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                        }
                    )
                }
            }
        }
    }

    if (showIdeasSheet) {
        IdeasBottomSheet(
            initialGenre = ideasInitialGenre,
            ideas = storyIdeas,
            isLoading = isLoadingIdeas,
            errorMessage = ideasError,
            onFetchIdeas = { genre -> vm.fetchStoryIdeas(genre, preferences.defaultLanguage) },
            onSelectIdea = { idea ->
                prefillIdea = idea
                showIdeasSheet = false
                currentTab = AppTab.CREATE
            },
            onDismiss = { showIdeasSheet = false }
        )
    }
}
