package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class AppLanguage(val code: String, val label: String, val nativeLabel: String, val localeTag: String) {
    EN("en", "English", "EN", "en-US"),
    SI("si", "Sinhala", "සිං", "si-LK"),
    TA("ta", "Tamil", "தமி", "ta-IN");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

enum class SidebarTab(val label: String) {
    CHAT("Chat"),
    TOOLS("Tools"),
    ASSISTANT("Assistant")
}

enum class ChatMode {
    CODING,
    STUDY,
    CREATIVE,
    QA,
    CHAT
}

enum class MessageRole {
    USER,
    ASSISTANT
}

enum class MessageContentType {
    TEXT,
    IMAGE,
    VIDEO
}

enum class ImageAttachMode {
    TRANSFORM,
    ANALYZE
}

@JsonClass(generateAdapter = true)
data class ChatAttachment(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String,
    val isImage: Boolean
)

@JsonClass(generateAdapter = true)
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val chatId: String,
    val role: MessageRole,
    val contentType: MessageContentType = MessageContentType.TEXT,
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val attachments: List<ChatAttachment> = emptyList(),
    val generatedImagePath: String? = null,
    val generatedVideoPath: String? = null,
    val slideshowFramePaths: List<String> = emptyList(),
    val modeUsed: ChatMode = ChatMode.CHAT,
    val isError: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Chat",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class FavoriteMessage(
    val id: String = UUID.randomUUID().toString(),
    val chatId: String,
    val messageId: String,
    val text: String,
    val savedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class UserMemory(
    val name: String? = null,
    val preferredLanguage: String? = null
)

@JsonClass(generateAdapter = true)
data class AssistantNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class AssistantReminder(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val timeLabel: String,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class AssistantTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class LocalImageHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val prompt: String,
    val localPath: String,
    val aspectRatio: String = "1:1",
    val imageToImage: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class LocalContactSubmission(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val email: String,
    val message: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LocalDatabaseSnapshot(
    val chats: List<ChatSession> = emptyList(),
    val messagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val favorites: List<FavoriteMessage> = emptyList(),
    val notes: List<AssistantNote> = emptyList(),
    val reminders: List<AssistantReminder> = emptyList(),
    val tasks: List<AssistantTask> = emptyList(),
    val localImageHistory: List<LocalImageHistoryEntry> = emptyList(),
    val contactSubmissions: List<LocalContactSubmission> = emptyList()
)

// --- Firestore Models (Strictly aligned with firestore.rules & @DocumentId invariants) ---

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val preferredLanguage: String? = "en",
    val rememberedName: String? = null,
    val themeDark: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ImageHistoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val prompt: String = "",
    val thumbnailBase64: String? = null,
    val aspectRatio: String = "1:1",
    val imageToImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
