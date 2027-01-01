package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StoryRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to access your cloud library.")
        }
        return uid
    }

    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/stories"
        emitAll(
            db.collection("users").document(uid).collection("stories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Story::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChapters(storyId: String): Flow<List<Chapter>> = flow {
        val uid = requireUserId()
        require(storyId.isNotBlank()) { "Story ID is required." }
        val path = "users/$uid/stories/$storyId/chapters"
        emitAll(
            db.collection("users").document(uid)
                .collection("stories").document(storyId)
                .collection("chapters")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Chapter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.chapterNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCharacters(): Flow<List<StoryCharacter>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/characters"
        emitAll(
            db.collection("users").document(uid).collection("characters")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StoryCharacter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/profile/info"
        emitAll(
            db.collection("users").document(uid)
                .collection("profile").document("info")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileInitialized(displayName: String, email: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/info"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("profile").document("info")
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(120),
                    "email" to email.take(200),
                    "penName" to "",
                    "bio" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, penName: String, bio: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/info"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("profile").document("info")
            docPath = docRef.path
            val email = auth.currentUser?.email.orEmpty().take(200)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().take(120),
                    "email" to email,
                    "penName" to penName.trim().take(80),
                    "bio" to bio.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(120),
                        "penName" to penName.trim().take(80),
                        "bio" to bio.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createStoryWithFirstChapter(
        title: String,
        genre: StoryGenre,
        synopsis: String,
        language: String,
        writingStyle: String,
        endingType: EndingType,
        storyLength: StoryLength,
        characterIds: List<String>,
        firstChapterTitle: String,
        firstChapterContent: String,
        firstChapterSummary: String = ""
    ): Result<Pair<String, String>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Untitled Story" }.take(160)
            val cleanChapTitle = firstChapterTitle.trim().ifBlank { "Chapter 1" }.take(160)
            val cleanContent = firstChapterContent.take(100000)
            val words = countWords(cleanContent).coerceIn(0L, 50000L)

            val storyRef = db.collection("users").document(uid).collection("stories").document()
            val chapterRef = storyRef.collection("chapters").document()
            docPath = storyRef.path

            val storyPayload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "genre" to genre.name,
                "synopsis" to synopsis.trim().take(1000),
                "status" to StoryStatus.DRAFT.name,
                "favorite" to false,
                "language" to language.trim().ifBlank { "English" }.take(60),
                "writingStyle" to writingStyle.trim().ifBlank { "Cinematic" }.take(60),
                "endingType" to endingType.name,
                "storyLength" to storyLength.name,
                "characterIds" to characterIds.distinct().take(20),
                "chapterCount" to 1L,
                "wordCount" to words,
                "lastReadAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val chapterPayload = mapOf(
                "userId" to uid,
                "storyId" to storyRef.id,
                "chapterNumber" to 1L,
                "title" to cleanChapTitle,
                "content" to cleanContent,
                "summary" to firstChapterSummary.trim().take(1000),
                "wordCount" to words,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(storyRef, storyPayload)
            batch.set(chapterRef, chapterPayload)
            batch.commit().await()
            Result.success(storyRef.id to chapterRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStoryFields(
        storyId: String,
        fields: Map<String, Any>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("stories").document(storyId)
            docPath = docRef.path
            val payload = fields.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markStoryRead(storyId: String): Result<Unit> =
        updateStoryFields(storyId, mapOf("lastReadAt" to FieldValue.serverTimestamp()))

    suspend fun toggleStoryFavorite(storyId: String, favorite: Boolean): Result<Unit> =
        updateStoryFields(storyId, mapOf("favorite" to favorite))

    suspend fun renameStory(storyId: String, newTitle: String): Result<Unit> {
        val clean = newTitle.trim().take(160)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Title cannot be empty."))
        return updateStoryFields(storyId, mapOf("title" to clean))
    }

    suspend fun updateStoryStatus(storyId: String, status: StoryStatus): Result<Unit> =
        updateStoryFields(storyId, mapOf("status" to status.name))

    suspend fun updateStoryEnding(storyId: String, ending: EndingType): Result<Unit> =
        updateStoryFields(storyId, mapOf("endingType" to ending.name))

    suspend fun deleteStory(storyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID must not be blank." }
            val storyRef = db.collection("users").document(uid).collection("stories").document(storyId)
            docPath = storyRef.path
            val chapters = storyRef.collection("chapters").get().await()
            val batch = db.batch()
            for (doc in chapters.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(storyRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addChapter(
        storyId: String,
        chapterNumber: Long,
        title: String,
        content: String,
        summary: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/chapters"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank()) { "Story ID is required." }
            val safeNumber = chapterNumber.coerceIn(1L, 200L)
            val cleanTitle = title.trim().ifBlank { "Chapter $safeNumber" }.take(160)
            val cleanContent = content.take(100000)
            val words = countWords(cleanContent).coerceIn(0L, 50000L)

            val storyRef = db.collection("users").document(uid).collection("stories").document(storyId)
            val chapterRef = storyRef.collection("chapters").document()
            docPath = chapterRef.path

            val chapterPayload = mapOf(
                "userId" to uid,
                "storyId" to storyId,
                "chapterNumber" to safeNumber,
                "title" to cleanTitle,
                "content" to cleanContent,
                "summary" to summary.trim().take(1000),
                "wordCount" to words,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chapterRef.set(chapterPayload).await()
            recalculateStoryStats(uid, storyId)
            Result.success(chapterRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveChapter(
        storyId: String,
        chapterId: String,
        title: String,
        content: String,
        summary: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank() && chapterId.isNotBlank()) { "Story & chapter IDs required." }
            val cleanTitle = title.trim().ifBlank { "Untitled Chapter" }.take(160)
            val cleanContent = content.take(100000)
            val words = countWords(cleanContent).coerceIn(0L, 50000L)

            val chapterRef = db.collection("users").document(uid)
                .collection("stories").document(storyId)
                .collection("chapters").document(chapterId)
            docPath = chapterRef.path
            chapterRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "summary" to summary.trim().take(1000),
                    "wordCount" to words,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recalculateStoryStats(uid, storyId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChapter(storyId: String, chapterId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/stories/$storyId/chapters/$chapterId"
        return try {
            val uid = requireUserId()
            require(storyId.isNotBlank() && chapterId.isNotBlank()) { "Story & chapter IDs required." }
            val storyRef = db.collection("users").document(uid).collection("stories").document(storyId)
            val chapterRef = storyRef.collection("chapters").document(chapterId)
            docPath = chapterRef.path
            chapterRef.delete().await()

            val remaining = storyRef.collection("chapters").get().await()
                .documents
                .sortedBy { (it.getLong("chapterNumber") ?: 1L) }

            val batch = db.batch()
            var totalWords = 0L
            remaining.forEachIndexed { idx, doc ->
                val newNum = (idx + 1).toLong()
                totalWords += (doc.getLong("wordCount") ?: 0L)
                if ((doc.getLong("chapterNumber") ?: 0L) != newNum) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "chapterNumber" to newNum,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.update(
                storyRef,
                mapOf(
                    "chapterCount" to remaining.size.toLong().coerceAtMost(200L),
                    "wordCount" to totalWords.coerceAtMost(500000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun recalculateStoryStats(uid: String, storyId: String) {
        val storyRef = db.collection("users").document(uid).collection("stories").document(storyId)
        val snap = storyRef.collection("chapters").get().await()
        val totalChapters = snap.size().toLong().coerceIn(0L, 200L)
        val totalWords = snap.documents.sumOf { (it.getLong("wordCount") ?: 0L) }.coerceIn(0L, 500000L)
        storyRef.update(
            mapOf(
                "chapterCount" to totalChapters,
                "wordCount" to totalWords,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveCharacter(character: StoryCharacter): Result<String> {
        val isCreate = character.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/characters"
        return try {
            val uid = requireUserId()
            val cleanName = character.name.trim().take(100)
            if (cleanName.isBlank()) {
                return Result.failure(IllegalArgumentException("Character name is required."))
            }
            val collectionRef = db.collection("users").document(uid).collection("characters")
            val docRef = if (isCreate) collectionRef.document() else collectionRef.document(character.id)
            docPath = docRef.path

            if (isCreate) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "age" to character.age.trim().take(30),
                    "role" to character.role.trim().take(80),
                    "appearance" to character.appearance.trim().take(1000),
                    "personality" to character.personality.trim().take(1000),
                    "hairColor" to character.hairColor.trim().take(60),
                    "eyeColor" to character.eyeColor.trim().take(60),
                    "clothing" to character.clothing.trim().take(600),
                    "background" to character.background.trim().take(4000),
                    "relationships" to character.relationships.trim().take(1500),
                    "accentHex" to character.accentHex.trim().ifBlank { "#7C3AED" }.take(12),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "name" to cleanName,
                    "age" to character.age.trim().take(30),
                    "role" to character.role.trim().take(80),
                    "appearance" to character.appearance.trim().take(1000),
                    "personality" to character.personality.trim().take(1000),
                    "hairColor" to character.hairColor.trim().take(60),
                    "eyeColor" to character.eyeColor.trim().take(60),
                    "clothing" to character.clothing.trim().take(600),
                    "background" to character.background.trim().take(4000),
                    "relationships" to character.relationships.trim().take(1500),
                    "accentHex" to character.accentHex.trim().ifBlank { "#7C3AED" }.take(12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/characters/$characterId"
        return try {
            val uid = requireUserId()
            require(characterId.isNotBlank()) { "Character ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("characters").document(characterId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val stories = userRef.collection("stories").get().await()
            for (story in stories.documents) {
                val chapters = story.reference.collection("chapters").get().await()
                val batch = db.batch()
                chapters.documents.forEach { batch.delete(it.reference) }
                batch.delete(story.reference)
                batch.commit().await()
            }
            val chars = userRef.collection("characters").get().await()
            val charBatch = db.batch()
            chars.documents.forEach { charBatch.delete(it.reference) }
            charBatch.delete(userRef.collection("profile").document("info"))
            charBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
