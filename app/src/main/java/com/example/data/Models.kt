package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StoryGenre(
    val displayName: String,
    val emoji: String,
    val tagline: String,
    val gradientStart: Color,
    val gradientEnd: Color,
    @DrawableRes val illustrationRes: Int? = null
) {
    ROMANCE(
        displayName = "Romance",
        emoji = "❤️",
        tagline = "Tender hearts & starlit longing",
        gradientStart = Color(0xFFEC4899),
        gradientEnd = Color(0xFF9333EA),
        illustrationRes = R.drawable.img_genre_romance
    ),
    FANTASY(
        displayName = "Fantasy",
        emoji = "🧚",
        tagline = "Floating realms & quiet magic",
        gradientStart = Color(0xFF7C3AED),
        gradientEnd = Color(0xFFC026D3),
        illustrationRes = R.drawable.img_genre_fantasy
    ),
    HORROR(
        displayName = "Horror",
        emoji = "👻",
        tagline = "Shadows, whispers & chills",
        gradientStart = Color(0xFF311B4F),
        gradientEnd = Color(0xFF881337)
    ),
    ADVENTURE(
        displayName = "Adventure",
        emoji = "🌍",
        tagline = "Bold journeys & lost horizons",
        gradientStart = Color(0xFF6D28D9),
        gradientEnd = Color(0xFF0EA5E9)
    ),
    MYSTERY(
        displayName = "Mystery",
        emoji = "🔍",
        tagline = "Secrets, clues & twists",
        gradientStart = Color(0xFF4C1D95),
        gradientEnd = Color(0xFF334155)
    ),
    COMEDY(
        displayName = "Comedy",
        emoji = "😂",
        tagline = "Witty banter & joyful chaos",
        gradientStart = Color(0xFFDB2777),
        gradientEnd = Color(0xFFF59E0B)
    ),
    SAD(
        displayName = "Sad Stories",
        emoji = "💔",
        tagline = "Bittersweet & deeply moving",
        gradientStart = Color(0xFF475569),
        gradientEnd = Color(0xFF6D28D9)
    ),
    FRIENDSHIP(
        displayName = "Friendship",
        emoji = "🫂",
        tagline = "Loyalty & unbreakable bonds",
        gradientStart = Color(0xFF8B5CF6),
        gradientEnd = Color(0xFFF472B6)
    ),
    SCHOOL_LIFE(
        displayName = "School Life",
        emoji = "🎒",
        tagline = "Lockers, dreams & growing up",
        gradientStart = Color(0xFFA855F7),
        gradientEnd = Color(0xFF6366F1)
    ),
    ISLAMIC(
        displayName = "Islamic Stories",
        emoji = "🌙",
        tagline = "Faith, mercy & timeless wisdom",
        gradientStart = Color(0xFF3B0764),
        gradientEnd = Color(0xFF0F766E)
    ),
    KIDS(
        displayName = "Kids Stories",
        emoji = "🧸",
        tagline = "Playful wonder & kind lessons",
        gradientStart = Color(0xFFF472B6),
        gradientEnd = Color(0xFF8B5CF6)
    );

    companion object {
        fun fromRaw(raw: String): StoryGenre =
            entries.firstOrNull { it.name == raw } ?: FANTASY
    }
}

enum class StoryStatus(val displayName: String) {
    DRAFT("Draft"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String): StoryStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class EndingType(val displayName: String, val description: String) {
    HAPPY("Happy", "Uplifting and warm resolution"),
    SAD("Sad", "Emotional, bittersweet ending"),
    UNEXPECTED("Unexpected", "Surprising final plot twist");

    companion object {
        fun fromRaw(raw: String): EndingType =
            entries.firstOrNull { it.name == raw } ?: HAPPY
    }
}

enum class StoryLength(val displayName: String, val targetWords: String) {
    SHORT("Short", "~350 words"),
    MEDIUM("Medium", "~650 words"),
    LONG("Long", "~1,000 words");

    companion object {
        fun fromRaw(raw: String): StoryLength =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class StoryFontSize(val label: String, val editorSp: Float, val lineHeightSp: Float) {
    SMALL("Compact", 14f, 22f),
    MEDIUM("Comfortable", 16.5f, 27f),
    LARGE("Spacious", 19f, 31f),
    XLARGE("Reading+", 22f, 35f);

    companion object {
        fun fromRaw(raw: String): StoryFontSize =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

val SUPPORTED_LANGUAGES = listOf(
    "English",
    "Urdu",
    "Arabic",
    "Spanish",
    "French",
    "Hindi",
    "Turkish",
    "Malay",
    "German"
)

val WRITING_STYLES = listOf(
    "Cinematic",
    "Poetic",
    "Cozy & Warm",
    "Suspenseful",
    "Witty & Light",
    "Emotional",
    "Classic Storybook",
    "Modern Minimal"
)

val CHARACTER_ACCENT_SWATCHES = listOf(
    "#7C3AED",
    "#EC4899",
    "#A855F7",
    "#DB2777",
    "#6366F1",
    "#F43F5E",
    "#8B5CF6",
    "#0D9488"
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val genre: String = StoryGenre.FANTASY.name,
    val synopsis: String = "",
    val status: String = StoryStatus.DRAFT.name,
    val favorite: Boolean = false,
    val language: String = "English",
    val writingStyle: String = "Cinematic",
    val endingType: String = EndingType.HAPPY.name,
    val storyLength: String = StoryLength.MEDIUM.name,
    val characterIds: List<String> = emptyList(),
    val chapterCount: Long = 0L,
    val wordCount: Long = 0L,
    val lastReadAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val genreEnum: StoryGenre get() = StoryGenre.fromRaw(genre)
    val statusEnum: StoryStatus get() = StoryStatus.fromRaw(status)
    val endingEnum: EndingType get() = EndingType.fromRaw(endingType)
    val lengthEnum: StoryLength get() = StoryLength.fromRaw(storyLength)
}

@Keep
@IgnoreExtraProperties
data class Chapter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val chapterNumber: Long = 1L,
    val title: String = "",
    val content: String = "",
    val summary: String = "",
    val wordCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val age: String = "",
    val role: String = "Protagonist",
    val appearance: String = "",
    val personality: String = "",
    val hairColor: String = "",
    val eyeColor: String = "",
    val clothing: String = "",
    val background: String = "",
    val relationships: String = "",
    val accentHex: String = "#7C3AED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val penName: String = "",
    val bio: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StoryIdea(
    val title: String,
    val genre: String,
    val logline: String,
    val twistHint: String
)

data class StoryGenerationRequest(
    val title: String,
    val genre: StoryGenre,
    val mainCharacterName: String,
    val mainCharacterAge: String,
    val secondCharacterName: String,
    val secondCharacterAge: String,
    val storyLength: StoryLength,
    val language: String,
    val endingType: EndingType,
    val writingStyle: String,
    val extraPremise: String,
    val selectedCharacters: List<StoryCharacter>
)

fun countWords(text: String): Long {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0L
    return trimmed.split(Regex("\\s+")).count { it.isNotBlank() }.toLong()
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF7C3AED)): Color {
    return try {
        val cleaned = hex.trim().removePrefix("#")
        when (cleaned.length) {
            6 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            8 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
