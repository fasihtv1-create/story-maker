package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "StoryAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val STORY_SYSTEM_INSTRUCTION = """
You are Story Maker AI, an award-winning novelist, dialogue doctor, and creative writing mentor.
Write vivid, emotionally resonant, original prose with strong pacing, sensory detail, and natural dialogue.
Match the requested language, genre, writing style, age appropriateness, and ending faithfully.
Return clean story prose without meta commentary, markdown fences, or preamble unless explicitly asked.
For Islamic Stories, maintain respectful, inspiring, and authentic moral storytelling.
For Kids Stories, keep content gentle, imaginative, and joyful.
"""

class StoryAiService {

    private val ideasSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Catchy original story title"),
                        "genre" to Schema.string(description = "One of: ROMANCE, HORROR, FANTASY, ADVENTURE, MYSTERY, COMEDY, SAD, FRIENDSHIP, SCHOOL_LIFE, ISLAMIC, KIDS"),
                        "logline" to Schema.string(description = "Compelling 1-2 sentence premise"),
                        "twistHint" to Schema.string(description = "Intriguing hint of a surprise turn")
                    )
                ),
                description = "List of 4 original story ideas"
            )
        )
    )

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(STORY_SYSTEM_INSTRUCTION) },
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createIdeasModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(STORY_SYSTEM_INSTRUCTION) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ideasSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryIdeasModel by lazy {
        createIdeasModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackIdeasModel by lazy {
        createIdeasModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamText(
        prompt: String,
        onPartial: (String) -> Unit
    ): String {
        val full = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartial(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
        if (full.isBlank()) {
            throw IllegalStateException("The AI returned an empty response. Please try again.")
        }
        return full
    }

    suspend fun generateStory(
        request: StoryGenerationRequest,
        onPartial: (String) -> Unit
    ): String {
        val lengthGuidance = when (request.storyLength) {
            StoryLength.SHORT -> "around 320 to 400 words"
            StoryLength.MEDIUM -> "around 600 to 750 words"
            StoryLength.LONG -> "around 950 to 1150 words"
        }

        val characterDetails = buildString {
            if (request.mainCharacterName.isNotBlank()) {
                append("- Main Character: ${request.mainCharacterName}")
                if (request.mainCharacterAge.isNotBlank()) append(" (Age: ${request.mainCharacterAge})")
                append("\n")
            }
            if (request.secondCharacterName.isNotBlank()) {
                append("- Second Character: ${request.secondCharacterName}")
                if (request.secondCharacterAge.isNotBlank()) append(" (Age: ${request.secondCharacterAge})")
                append("\n")
            }
            request.selectedCharacters.forEach { ch ->
                append("- Saved Character: ${ch.name}")
                if (ch.age.isNotBlank()) append(" (Age: ${ch.age})")
                if (ch.role.isNotBlank()) append(", Role: ${ch.role}")
                if (ch.personality.isNotBlank()) append(", Personality: ${ch.personality}")
                if (ch.appearance.isNotBlank()) append(", Appearance: ${ch.appearance}")
                if (ch.background.isNotBlank()) append(", Background: ${ch.background.take(260)}")
                append("\n")
            }
        }.ifBlank { "- Invent memorable original characters suited for the genre.\n" }

        val prompt = buildString {
            appendLine("Write Chapter 1 of a completely original story.")
            appendLine("Title: ${request.title.ifBlank { "Choose a fitting evocative title" }}")
            appendLine("Genre: ${request.genre.displayName}")
            appendLine("Language: ${request.language}")
            appendLine("Writing Style: ${request.writingStyle}")
            appendLine("Target Length: $lengthGuidance")
            appendLine("Story Ending Direction (foreshadow and shape toward): ${request.endingType.displayName} (${request.endingType.description})")
            appendLine("Characters:")
            append(characterDetails)
            if (request.extraPremise.isNotBlank()) {
                appendLine("Additional Premise / Prompt: ${request.extraPremise}")
            }
            appendLine()
            appendLine("Write directly in ${request.language}. Do not add a heading label like 'Title:' or markdown asterisks. Output compelling story prose only, with rich paragraphs and engaging dialogue.")
        }

        return streamText(prompt, onPartial)
    }

    suspend fun continueStory(
        story: Story,
        previousChapters: List<Chapter>,
        currentChapter: Chapter,
        characters: List<StoryCharacter>,
        onPartial: (String) -> Unit
    ): String {
        val contextBlock = buildContinuityContext(story, previousChapters, characters)
        val prompt = buildString {
            appendLine("Continue the story seamlessly from the last sentence of the current chapter.")
            appendLine(contextBlock)
            appendLine("Current Chapter (${currentChapter.chapterNumber}: ${currentChapter.title}) text so far:")
            appendLine(currentChapter.content.takeLast(5000))
            appendLine()
            appendLine("Write 2 to 4 vivid new paragraphs (~220-320 words) in ${story.language} matching the exact voice and style (${story.writingStyle}). Do not repeat the previous paragraph. Output only the continuation text.")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun generateNextChapter(
        story: Story,
        previousChapters: List<Chapter>,
        characters: List<StoryCharacter>,
        newChapterNumber: Long,
        chapterIdea: String,
        onPartial: (String) -> Unit
    ): String {
        val contextBlock = buildContinuityContext(story, previousChapters, characters)
        val prompt = buildString {
            appendLine("Write Chapter $newChapterNumber of this ongoing story, preserving complete character and plot consistency.")
            appendLine(contextBlock)
            if (chapterIdea.isNotBlank()) {
                appendLine("Direction for Chapter $newChapterNumber: $chapterIdea")
            }
            appendLine("Write ~450 to 650 words in ${story.language} with ${story.writingStyle} style, advancing the arc toward a ${story.endingEnum.displayName} ending.")
            appendLine("Output only the chapter narrative prose (no markdown headings or commentary).")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun generatePlotTwist(
        story: Story,
        currentChapter: Chapter,
        characters: List<StoryCharacter>,
        onPartial: (String) -> Unit
    ): String {
        val charNames = characters.joinToString(", ") { it.name }.ifBlank { "the main characters" }
        val prompt = buildString {
            appendLine("Generate a gripping, believable plot twist scene (~180-260 words) that can follow the current moment in this ${story.genreEnum.displayName} story.")
            appendLine("Story Title: ${story.title}")
            appendLine("Characters: $charNames")
            appendLine("Language: ${story.language} | Style: ${story.writingStyle}")
            appendLine("Excerpt so far:")
            appendLine(currentChapter.content.takeLast(3500))
            appendLine()
            appendLine("Write it in seamless narrative prose ready to append to the chapter.")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun generateRomanticDialogue(
        story: Story,
        characters: List<StoryCharacter>,
        mood: String,
        onPartial: (String) -> Unit
    ): String {
        val charList = characters.take(2).joinToString(" and ") { it.name }.ifBlank { "the two leads" }
        val prompt = buildString {
            appendLine("Write a heartfelt, tender, emotionally evocative romantic dialogue exchange (~160-240 words) between $charList.")
            appendLine("Story Title: ${story.title} (${story.genreEnum.displayName})")
            appendLine("Mood: $mood | Language: ${story.language} | Style: ${story.writingStyle}")
            appendLine("Keep it tasteful, expressive, and cinematic with subtle action beats between lines.")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun improveWriting(
        story: Story,
        textToImprove: String,
        onPartial: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Polish and elevate the writing quality of this chapter while preserving its exact plot, character names, and emotional core.")
            appendLine("Genre: ${story.genreEnum.displayName} | Style: ${story.writingStyle} | Language: ${story.language}")
            appendLine("Enhance sensory imagery, rhythm, clarity, and dialogue naturalness. Output only the improved prose.")
            appendLine()
            appendLine(textToImprove.take(10000))
        }
        return streamText(prompt, onPartial)
    }

    suspend fun rewriteParagraph(
        story: Story,
        paragraph: String,
        instruction: String,
        onPartial: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Rewrite the following passage in ${story.language} using a ${story.writingStyle} style.")
            appendLine("Goal: ${instruction.ifBlank { "Make it more vivid, emotional, and engaging." }}")
            appendLine("Output only the rewritten passage.")
            appendLine()
            appendLine(paragraph.take(4000))
        }
        return streamText(prompt, onPartial)
    }

    suspend fun changeEnding(
        story: Story,
        currentChapter: Chapter,
        newEnding: EndingType,
        onPartial: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Rewrite the closing section / craft a new ${newEnding.displayName} ending (${newEnding.description}) for this story.")
            appendLine("Title: ${story.title} | Genre: ${story.genreEnum.displayName} | Language: ${story.language} | Style: ${story.writingStyle}")
            appendLine("Story context:")
            appendLine(currentChapter.content.takeLast(4500))
            appendLine()
            appendLine("Write ~220-320 words providing a memorable, resonant ${newEnding.displayName} ending. Output only the story ending prose.")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun generateCharacterBackstory(
        name: String,
        age: String,
        role: String,
        appearance: String,
        personality: String,
        language: String,
        onPartial: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Create a rich, original character backstory (2 engaging paragraphs, ~150-220 words) in $language.")
            appendLine("Name: $name | Age: $age | Role: $role")
            if (appearance.isNotBlank()) appendLine("Appearance: $appearance")
            if (personality.isNotBlank()) appendLine("Personality: $personality")
            appendLine("Include a defining childhood/past moment, a secret aspiration, and a compelling flaw or vulnerability.")
        }
        return streamText(prompt, onPartial)
    }

    suspend fun generateStoryIdeas(
        genre: StoryGenre?,
        language: String
    ): List<StoryIdea> {
        val genreHint = genre?.displayName ?: "a diverse mix of Romance, Fantasy, Mystery, and Islamic/Kids inspiration"
        val prompt = "Generate 4 fresh, imaginative, non-cliché story ideas focused on $genreHint, written in $language."
        val jsonString = runWithFallback(primaryIdeasModel, fallbackIdeasModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned empty story ideas.")
        }
        val root = JSONObject(jsonString)
        val arr = root.getJSONArray("ideas")
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            StoryIdea(
                title = obj.optString("title", "Untitled Idea"),
                genre = obj.optString("genre", (genre ?: StoryGenre.FANTASY).name),
                logline = obj.optString("logline", ""),
                twistHint = obj.optString("twistHint", "")
            )
        }
    }

    private fun buildContinuityContext(
        story: Story,
        previousChapters: List<Chapter>,
        characters: List<StoryCharacter>
    ): String = buildString {
        appendLine("Story Title: ${story.title}")
        appendLine("Genre: ${story.genreEnum.displayName} | Style: ${story.writingStyle} | Language: ${story.language} | Target Ending: ${story.endingEnum.displayName}")
        if (story.synopsis.isNotBlank()) appendLine("Synopsis: ${story.synopsis}")
        if (characters.isNotEmpty()) {
            appendLine("Characters:")
            characters.forEach { c ->
                append("- ${c.name} (${c.age}, ${c.role}): ${c.personality}")
                if (c.relationships.isNotBlank()) append(" | Relationships: ${c.relationships}")
                appendLine()
            }
        }
        if (previousChapters.isNotEmpty()) {
            appendLine("Earlier chapters summary:")
            previousChapters.takeLast(4).forEach { ch ->
                val recap = ch.summary.ifBlank { ch.content.takeLast(380) }
                appendLine("Ch ${ch.chapterNumber} (${ch.title}): $recap")
            }
        }
    }
}
