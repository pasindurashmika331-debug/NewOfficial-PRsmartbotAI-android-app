package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResult
import com.example.ai.AiService
import com.example.ai.PromptIntelligence
import com.example.data.AppLanguage
import com.example.data.AssistantNote
import com.example.data.AssistantReminder
import com.example.data.AssistantTask
import com.example.data.ChatAttachment
import com.example.data.ChatMessage
import com.example.data.ChatSession
import com.example.data.FavoriteMessage
import com.example.data.FirestoreRepository
import com.example.data.ImageAttachMode
import com.example.data.ImageHistoryDoc
import com.example.data.LocalContactSubmission
import com.example.data.LocalDatabaseSnapshot
import com.example.data.LocalImageHistoryEntry
import com.example.data.LocalPersistenceStore
import com.example.data.MessageContentType
import com.example.data.MessageRole
import com.example.data.SidebarTab
import com.example.data.UserMemory
import com.example.media.MediaUtils
import com.example.media.SlideshowVideoGenerator
import com.example.media.TtsManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "MainViewModel"

data class GenerationStatus(
    val active: Boolean = false,
    val label: String = "",
    val progress: Float? = null,
    val streamingMessageId: String? = null
)

data class AppUiState(
    val isInitialized: Boolean = false,
    val darkTheme: Boolean = true,
    val language: AppLanguage = AppLanguage.EN,
    val sidebarOpen: Boolean = false,
    val sidebarTab: SidebarTab = SidebarTab.CHAT,
    val searchQuery: String = "",
    val chats: List<ChatSession> = emptyList(),
    val messagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val activeChatId: String? = null,
    val favorites: List<FavoriteMessage> = emptyList(),
    val notes: List<AssistantNote> = emptyList(),
    val reminders: List<AssistantReminder> = emptyList(),
    val tasks: List<AssistantTask> = emptyList(),
    val localImageHistory: List<LocalImageHistoryEntry> = emptyList(),
    val cloudImageHistory: List<ImageHistoryDoc> = emptyList(),
    val cloudHistoryError: String? = null,
    val contactSubmissions: List<LocalContactSubmission> = emptyList(),
    val userMemory: UserMemory = UserMemory(),
    val inputText: String = "",
    val pendingAttachments: List<ChatAttachment> = emptyList(),
    val imageAttachMode: ImageAttachMode = ImageAttachMode.TRANSFORM,
    val generation: GenerationStatus = GenerationStatus(),
    val currentUser: FirebaseUser? = null,
    val snackMessage: String? = null
) {
    val activeChat: ChatSession?
        get() = chats.firstOrNull { it.id == activeChatId }

    val activeMessages: List<ChatMessage>
        get() = activeChatId?.let { messagesByChat[it] }.orEmpty()

    val filteredChats: List<ChatSession>
        get() {
            val q = searchQuery.trim().lowercase()
            val sorted = chats.sortedByDescending { it.updatedAt }
            return if (q.isEmpty()) sorted
            else sorted.filter { it.title.lowercase().contains(q) }
        }

    val favoriteMessageIds: Set<String>
        get() = favorites.map { it.messageId }.toSet()
}

class MainViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val localStore = LocalPersistenceStore(appContext)
    private val aiService = AiService()
    private val firestoreRepo = FirestoreRepository(appContext)
    val ttsManager = TtsManager(appContext)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var cloudHistoryJob: Job? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null

    init {
        viewModelScope.launch {
            val settings = localStore.loadSettings()
            val snapshot = localStore.loadSnapshot()
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            _uiState.update {
                it.copy(
                    isInitialized = true,
                    darkTheme = settings.darkTheme,
                    language = settings.language,
                    sidebarOpen = settings.sidebarOpen,
                    sidebarTab = settings.sidebarTab,
                    activeChatId = settings.activeChatId?.takeIf { id -> snapshot.chats.any { c -> c.id == id } },
                    userMemory = settings.userMemory,
                    chats = snapshot.chats,
                    messagesByChat = snapshot.messagesByChat,
                    favorites = snapshot.favorites,
                    notes = snapshot.notes,
                    reminders = snapshot.reminders,
                    tasks = snapshot.tasks,
                    localImageHistory = snapshot.localImageHistory,
                    contactSubmissions = snapshot.contactSubmissions,
                    currentUser = user
                )
            }
            if (user != null) {
                syncProfileAndObserveHistory(user)
            }
        }

        try {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                val user = auth.currentUser
                _uiState.update { it.copy(currentUser = user) }
                if (user != null) {
                    syncProfileAndObserveHistory(user)
                } else {
                    cloudHistoryJob?.cancel()
                    cloudHistoryJob = null
                    _uiState.update { it.copy(cloudImageHistory = emptyList(), cloudHistoryError = null) }
                }
            }
            authListener = listener
            Firebase.auth.addAuthStateListener(listener)
        } catch (e: Exception) {
            Log.w(TAG, "Auth state listener skipped", e)
        }
    }

    private fun syncProfileAndObserveHistory(user: FirebaseUser) {
        val uid = user.uid
        if (uid.isBlank()) return

        viewModelScope.launch {
            val state = _uiState.value
            firestoreRepo.upsertUserProfile(
                email = user.email,
                displayName = user.displayName,
                photoUrl = user.photoUrl?.toString(),
                preferredLanguage = state.language.code,
                rememberedName = state.userMemory.name,
                themeDark = state.darkTheme
            )
        }

        cloudHistoryJob?.cancel()
        cloudHistoryJob = viewModelScope.launch {
            firestoreRepo.observeImageHistory(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Could not observe cloud image history", firestoreError ?: error)
                    _uiState.update {
                        it.copy(cloudHistoryError = "Unable to sync cloud history right now.")
                    }
                }
                .collect { items ->
                    _uiState.update { it.copy(cloudImageHistory = items, cloudHistoryError = null) }
                }
        }
    }

    fun onSignedOutComplete() {
        cloudHistoryJob?.cancel()
        cloudHistoryJob = null
        _uiState.update {
            it.copy(
                currentUser = null,
                cloudImageHistory = emptyList(),
                cloudHistoryError = null,
                snackMessage = "Signed out"
            )
        }
    }

    fun onSignedInComplete() {
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
        _uiState.update { it.copy(currentUser = user, snackMessage = "Welcome back!") }
        if (user != null) syncProfileAndObserveHistory(user)
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun showSnack(message: String) {
        _uiState.update { it.copy(snackMessage = message) }
    }

    fun setDarkTheme(dark: Boolean) {
        _uiState.update { it.copy(darkTheme = dark) }
        viewModelScope.launch {
            localStore.saveDarkTheme(dark)
            syncProfilePreferences()
        }
    }

    fun toggleTheme() {
        setDarkTheme(!_uiState.value.darkTheme)
    }

    fun setLanguage(language: AppLanguage) {
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch {
            localStore.saveLanguage(language)
            syncProfilePreferences()
        }
    }

    fun setSidebarOpen(open: Boolean) {
        _uiState.update { it.copy(sidebarOpen = open) }
        viewModelScope.launch { localStore.saveSidebarOpen(open) }
    }

    fun setSidebarTab(tab: SidebarTab) {
        _uiState.update { it.copy(sidebarTab = tab) }
        viewModelScope.launch { localStore.saveSidebarTab(tab) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun setImageAttachMode(mode: ImageAttachMode) {
        _uiState.update { it.copy(imageAttachMode = mode) }
    }

    fun prefillPrompt(prefix: String) {
        _uiState.update { it.copy(inputText = prefix, sidebarOpen = false) }
        viewModelScope.launch { localStore.saveSidebarOpen(false) }
    }

    fun createNewChat() {
        activeGenerationJob?.cancel()
        ttsManager.stop()
        _uiState.update {
            it.copy(
                activeChatId = null,
                inputText = "",
                pendingAttachments = emptyList(),
                generation = GenerationStatus(),
                sidebarOpen = false
            )
        }
        viewModelScope.launch {
            localStore.saveActiveChatId(null)
            localStore.saveSidebarOpen(false)
        }
    }

    fun selectChat(chatId: String) {
        activeGenerationJob?.cancel()
        ttsManager.stop()
        _uiState.update {
            it.copy(
                activeChatId = chatId,
                generation = GenerationStatus(),
                sidebarOpen = false
            )
        }
        viewModelScope.launch {
            localStore.saveActiveChatId(chatId)
            localStore.saveSidebarOpen(false)
        }
    }

    fun renameChat(chatId: String, newTitle: String) {
        val trimmed = newTitle.trim().take(60)
        if (trimmed.isBlank()) return
        _uiState.update { state ->
            state.copy(
                chats = state.chats.map {
                    if (it.id == chatId) it.copy(title = trimmed, updatedAt = System.currentTimeMillis())
                    else it
                },
                snackMessage = "Chat renamed"
            )
        }
        persistLocalSnapshot()
    }

    fun deleteChat(chatId: String) {
        _uiState.update { state ->
            val updatedChats = state.chats.filterNot { it.id == chatId }
            val updatedMessages = state.messagesByChat - chatId
            val nextActive = if (state.activeChatId == chatId) null else state.activeChatId
            state.copy(
                chats = updatedChats,
                messagesByChat = updatedMessages,
                activeChatId = nextActive,
                snackMessage = "Chat deleted"
            )
        }
        viewModelScope.launch {
            localStore.saveActiveChatId(_uiState.value.activeChatId)
            persistLocalSnapshotNow()
        }
    }

    /** Clears chats only — strictly preserves authentication session! */
    fun clearAllChats() {
        activeGenerationJob?.cancel()
        ttsManager.stop()
        _uiState.update {
            it.copy(
                chats = emptyList(),
                messagesByChat = emptyMap(),
                activeChatId = null,
                generation = GenerationStatus(),
                snackMessage = "All chats cleared"
            )
        }
        viewModelScope.launch {
            localStore.saveActiveChatId(null)
            persistLocalSnapshotNow()
        }
    }

    fun attachUri(uri: Uri) {
        viewModelScope.launch {
            val result = MediaUtils.copyUriToAttachment(appContext, uri)
            result.onSuccess { attachment ->
                _uiState.update { state ->
                    if (state.pendingAttachments.size >= 5) {
                        state.copy(snackMessage = "You can attach up to 5 files per message.")
                    } else {
                        state.copy(pendingAttachments = state.pendingAttachments + attachment)
                    }
                }
            }.onFailure { err ->
                showSnack(err.message ?: "Unable to attach that file.")
            }
        }
    }

    fun attachCapturedPhoto(file: File) {
        viewModelScope.launch {
            val result = MediaUtils.registerCapturedPhoto(appContext, file)
            result.onSuccess { attachment ->
                _uiState.update { state ->
                    state.copy(pendingAttachments = state.pendingAttachments + attachment)
                }
            }.onFailure {
                showSnack("Couldn't attach the photo. Please try again.")
            }
        }
    }

    fun removeAttachment(attachmentId: String) {
        _uiState.update { state ->
            state.copy(pendingAttachments = state.pendingAttachments.filterNot { it.id == attachmentId })
        }
    }

    fun stopGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update { it.copy(generation = GenerationStatus()) }
    }

    fun sendMessage(overridePrompt: String? = null) {
        val state = _uiState.value
        val prompt = (overridePrompt ?: state.inputText).trim()
        val attachments = state.pendingAttachments
        if (prompt.isBlank() && attachments.isEmpty()) return
        if (state.generation.active) return

        viewModelScope.launch {
            val allowed = localStore.tryConsumeRateLimitSlot()
            if (!allowed) {
                showSnack("Please wait a few seconds before sending another message.")
                return@launch
            }

            // Update silent user memory (name / script)
            val updatedMemory = PromptIntelligence.extractUserMemory(prompt, state.userMemory)
            if (updatedMemory != state.userMemory) {
                _uiState.update { it.copy(userMemory = updatedMemory) }
                localStore.saveUserMemory(updatedMemory)
                syncProfilePreferences()
            }

            // Ensure active chat exists
            val now = System.currentTimeMillis()
            val chatId = state.activeChatId ?: UUID.randomUUID().toString()
            val existingChat = state.chats.firstOrNull { it.id == chatId }
            val newChat = existingChat?.copy(updatedAt = now) ?: ChatSession(
                id = chatId,
                title = PromptIntelligence.deriveChatTitle(prompt.ifBlank { attachments.firstOrNull()?.name ?: "Attachment" }),
                createdAt = now,
                updatedAt = now
            )

            val userMessage = ChatMessage(
                chatId = chatId,
                role = MessageRole.USER,
                contentType = MessageContentType.TEXT,
                text = prompt,
                timestamp = now,
                attachments = attachments
            )

            val priorMessages = state.messagesByChat[chatId].orEmpty()
            _uiState.update { s ->
                val chatsList = if (existingChat == null) listOf(newChat) + s.chats
                else s.chats.map { if (it.id == chatId) newChat else it }
                s.copy(
                    chats = chatsList,
                    activeChatId = chatId,
                    messagesByChat = s.messagesByChat + (chatId to (priorMessages + userMessage)),
                    inputText = if (overridePrompt == null) "" else s.inputText,
                    pendingAttachments = emptyList()
                )
            }
            localStore.saveActiveChatId(chatId)
            persistLocalSnapshotNow()

            // Determine route: Video / Image / Image-to-Image / Streaming Chat
            val imageAttachments = attachments.filter { it.isImage }
            val isVideo = PromptIntelligence.isVideoGenerationPrompt(prompt)
            val isImageToImage = imageAttachments.isNotEmpty() && prompt.isNotBlank() &&
                state.imageAttachMode == ImageAttachMode.TRANSFORM &&
                !PromptIntelligence.looksLikeVisionQuestion(prompt)
            val isImageGen = !isVideo && (isImageToImage || PromptIntelligence.isImageGenerationPrompt(prompt))

            activeGenerationJob = viewModelScope.launch {
                when {
                    isVideo -> handleVideoGeneration(chatId, prompt)
                    isImageGen -> handleImageGeneration(chatId, prompt, imageAttachments, isImageToImage)
                    else -> handleChatStreaming(chatId, prompt, priorMessages, attachments)
                }
            }
        }
    }

    private suspend fun handleChatStreaming(
        chatId: String,
        prompt: String,
        priorHistory: List<ChatMessage>,
        attachments: List<ChatAttachment>
    ) {
        val mode = PromptIntelligence.detectChatMode(prompt)
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = assistantMsgId,
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            contentType = MessageContentType.TEXT,
            text = "",
            timestamp = System.currentTimeMillis(),
            modeUsed = mode
        )
        appendMessage(chatId, placeholder)
        _uiState.update {
            it.copy(generation = GenerationStatus(active = true, label = "Thinking…", streamingMessageId = assistantMsgId))
        }

        val state = _uiState.value
        val result = aiService.streamChatReply(
            prompt = prompt,
            history = priorHistory,
            attachments = attachments,
            mode = mode,
            memory = state.userMemory,
            selectedLanguage = state.language,
            onChunk = { accumulated ->
                updateMessage(chatId, assistantMsgId) { it.copy(text = accumulated) }
            }
        )

        when (result) {
            is AiResult.Success -> {
                updateMessage(chatId, assistantMsgId) { it.copy(text = result.data, isError = false) }
            }
            is AiResult.Failure -> {
                updateMessage(chatId, assistantMsgId) {
                    it.copy(text = result.friendlyMessage, isError = true)
                }
            }
        }

        _uiState.update { it.copy(generation = GenerationStatus()) }
        persistLocalSnapshotNow()
    }

    private suspend fun handleImageGeneration(
        chatId: String,
        prompt: String,
        imageAttachments: List<ChatAttachment>,
        isImageToImage: Boolean
    ) {
        _uiState.update {
            it.copy(
                generation = GenerationStatus(
                    active = true,
                    label = if (isImageToImage) "Transforming image…" else "Creating image…"
                )
            )
        }

        val inputBitmaps = if (isImageToImage) {
            imageAttachments.mapNotNull { MediaUtils.decodeSampledBitmap(File(it.localPath), 1024) }
        } else emptyList()

        val effectivePrompt = if (isImageToImage) prompt else PromptIntelligence.cleanImagePrompt(prompt)
        val result = aiService.generateImage(
            prompt = effectivePrompt,
            aspectRatio = "1:1",
            inputBitmaps = inputBitmaps
        )

        when (result) {
            is AiResult.Success -> {
                val bitmap = result.data
                val file = MediaUtils.saveBitmapToInternalFile(appContext, bitmap, "gen")
                val message = ChatMessage(
                    chatId = chatId,
                    role = MessageRole.ASSISTANT,
                    contentType = MessageContentType.IMAGE,
                    text = prompt,
                    timestamp = System.currentTimeMillis(),
                    generatedImagePath = file.absolutePath
                )
                appendMessage(chatId, message)

                // Persist locally AND to Firestore if signed in
                val localEntry = LocalImageHistoryEntry(
                    prompt = prompt,
                    localPath = file.absolutePath,
                    aspectRatio = "1:1",
                    imageToImage = isImageToImage
                )
                _uiState.update {
                    it.copy(localImageHistory = listOf(localEntry) + it.localImageHistory)
                }

                if (_uiState.value.currentUser != null) {
                    val thumb = MediaUtils.createThumbnailBase64(bitmap)
                    viewModelScope.launch {
                        firestoreRepo.saveImageHistory(
                            prompt = prompt,
                            thumbnailBase64 = thumb,
                            aspectRatio = "1:1",
                            imageToImage = isImageToImage
                        )
                    }
                }
            }
            is AiResult.Failure -> {
                appendMessage(
                    chatId,
                    ChatMessage(
                        chatId = chatId,
                        role = MessageRole.ASSISTANT,
                        contentType = MessageContentType.TEXT,
                        text = result.friendlyMessage,
                        timestamp = System.currentTimeMillis(),
                        isError = true
                    )
                )
            }
        }

        _uiState.update { it.copy(generation = GenerationStatus()) }
        persistLocalSnapshotNow()
    }

    private suspend fun handleVideoGeneration(chatId: String, prompt: String) {
        _uiState.update {
            it.copy(generation = GenerationStatus(active = true, label = "Designing 3 cinematic scenes…", progress = 0.08f))
        }

        val coreScene = PromptIntelligence.extractCoreVideoScene(prompt)
        val scenePrompts = PromptIntelligence.buildThreeScenePrompts(coreScene)

        val generatedBitmaps = coroutineScope {
            scenePrompts.map { scenePrompt ->
                async {
                    aiService.generateImage(prompt = scenePrompt, aspectRatio = "16:9")
                }
            }.awaitAll()
        }.mapNotNull { (it as? AiResult.Success)?.data }

        if (generatedBitmaps.isEmpty()) {
            appendMessage(
                chatId,
                ChatMessage(
                    chatId = chatId,
                    role = MessageRole.ASSISTANT,
                    contentType = MessageContentType.TEXT,
                    text = "I couldn't generate the scenes for that video right now. Please try again in a moment.",
                    timestamp = System.currentTimeMillis(),
                    isError = true
                )
            )
            _uiState.update { it.copy(generation = GenerationStatus()) }
            persistLocalSnapshotNow()
            return
        }

        // Save generated scene frames locally (powers live Ken Burns fallback & thumbnailing)
        val framePaths = generatedBitmaps.mapIndexed { idx, bmp ->
            MediaUtils.saveBitmapToInternalFile(appContext, bmp, "scene_$idx").absolutePath
        }

        _uiState.update {
            it.copy(generation = GenerationStatus(active = true, label = "Rendering cinematic video…", progress = 0.4f))
        }

        val videoFile = SlideshowVideoGenerator.renderMp4(
            context = appContext,
            scenes = generatedBitmaps,
            onProgress = { p ->
                _uiState.update {
                    it.copy(
                        generation = GenerationStatus(
                            active = true,
                            label = "Rendering cinematic video…",
                            progress = 0.4f + p * 0.6f
                        )
                    )
                }
            }
        )

        val message = ChatMessage(
            chatId = chatId,
            role = MessageRole.ASSISTANT,
            contentType = MessageContentType.VIDEO,
            text = coreScene,
            timestamp = System.currentTimeMillis(),
            generatedVideoPath = videoFile?.absolutePath,
            slideshowFramePaths = framePaths
        )
        appendMessage(chatId, message)

        _uiState.update { it.copy(generation = GenerationStatus()) }
        persistLocalSnapshotNow()
    }

    fun toggleFavorite(message: ChatMessage) {
        _uiState.update { state ->
            val exists = state.favorites.any { it.messageId == message.id }
            val updated = if (exists) {
                state.favorites.filterNot { it.messageId == message.id }
            } else {
                listOf(
                    FavoriteMessage(
                        chatId = message.chatId,
                        messageId = message.id,
                        text = message.text
                    )
                ) + state.favorites
            }.take(100)
            state.copy(
                favorites = updated,
                snackMessage = if (exists) "Removed bookmark" else "Saved to bookmarks"
            )
        }
        persistLocalSnapshot()
    }

    // --- Personal Assistant CRUD (Notes, Reminders, Tasks) ---

    fun addNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        val note = AssistantNote(
            title = title.trim().ifBlank { "Untitled note" },
            content = content.trim()
        )
        _uiState.update { it.copy(notes = listOf(note) + it.notes, snackMessage = "Note saved") }
        persistLocalSnapshot()
    }

    fun deleteNote(id: String) {
        _uiState.update { it.copy(notes = it.notes.filterNot { n -> n.id == id }) }
        persistLocalSnapshot()
    }

    fun addReminder(text: String, timeLabel: String) {
        if (text.isBlank()) return
        val rem = AssistantReminder(
            text = text.trim(),
            timeLabel = timeLabel.trim().ifBlank { "Today" }
        )
        _uiState.update { it.copy(reminders = listOf(rem) + it.reminders, snackMessage = "Reminder added") }
        persistLocalSnapshot()
    }

    fun toggleReminder(id: String) {
        _uiState.update { state ->
            state.copy(reminders = state.reminders.map { if (it.id == id) it.copy(completed = !it.completed) else it })
        }
        persistLocalSnapshot()
    }

    fun deleteReminder(id: String) {
        _uiState.update { it.copy(reminders = it.reminders.filterNot { r -> r.id == id }) }
        persistLocalSnapshot()
    }

    fun addTask(title: String) {
        if (title.isBlank()) return
        val task = AssistantTask(title = title.trim())
        _uiState.update { it.copy(tasks = listOf(task) + it.tasks) }
        persistLocalSnapshot()
    }

    fun toggleTask(id: String) {
        _uiState.update { state ->
            state.copy(tasks = state.tasks.map { if (it.id == id) it.copy(done = !it.done) else it })
        }
        persistLocalSnapshot()
    }

    fun deleteTask(id: String) {
        _uiState.update { it.copy(tasks = it.tasks.filterNot { t -> t.id == id }) }
        persistLocalSnapshot()
    }

    // --- Image History Delete ---

    fun deleteLocalHistoryItem(id: String) {
        val entry = _uiState.value.localImageHistory.firstOrNull { it.id == id }
        if (entry != null) runCatching { File(entry.localPath).delete() }
        _uiState.update {
            it.copy(
                localImageHistory = it.localImageHistory.filterNot { e -> e.id == id },
                snackMessage = "Image removed"
            )
        }
        persistLocalSnapshot()
    }

    fun deleteCloudHistoryItem(imageId: String) {
        viewModelScope.launch {
            val res = firestoreRepo.deleteImageHistoryItem(imageId)
            res.onSuccess { showSnack("Image removed from history") }
                .onFailure { showSnack("Couldn't remove that image right now.") }
        }
    }

    // --- Contact Us Submission ---

    suspend fun submitContact(name: String, email: String, message: String): Boolean {
        val user = _uiState.value.currentUser
        val synced = if (user != null) {
            firestoreRepo.submitContactMessage(name, email, message).isSuccess
        } else {
            false
        }
        val local = LocalContactSubmission(
            name = name.trim(),
            email = email.trim(),
            message = message.trim(),
            syncedToCloud = synced
        )
        _uiState.update { it.copy(contactSubmissions = listOf(local) + it.contactSubmissions) }
        persistLocalSnapshotNow()
        return true
    }

    private fun appendMessage(chatId: String, message: ChatMessage) {
        _uiState.update { state ->
            val current = state.messagesByChat[chatId].orEmpty()
            val updatedChats = state.chats.map {
                if (it.id == chatId) it.copy(updatedAt = System.currentTimeMillis()) else it
            }
            state.copy(
                chats = updatedChats,
                messagesByChat = state.messagesByChat + (chatId to (current + message))
            )
        }
    }

    private fun updateMessage(chatId: String, messageId: String, transform: (ChatMessage) -> ChatMessage) {
        _uiState.update { state ->
            val list = state.messagesByChat[chatId] ?: return@update state
            state.copy(
                messagesByChat = state.messagesByChat + (chatId to list.map { if (it.id == messageId) transform(it) else it })
            )
        }
    }

    private fun persistLocalSnapshot() {
        viewModelScope.launch { persistLocalSnapshotNow() }
    }

    private suspend fun persistLocalSnapshotNow() {
        val s = _uiState.value
        localStore.saveSnapshot(
            LocalDatabaseSnapshot(
                chats = s.chats,
                messagesByChat = s.messagesByChat,
                favorites = s.favorites,
                notes = s.notes,
                reminders = s.reminders,
                tasks = s.tasks,
                localImageHistory = s.localImageHistory,
                contactSubmissions = s.contactSubmissions
            )
        )
    }

    private fun syncProfilePreferences() {
        val user = _uiState.value.currentUser ?: return
        val s = _uiState.value
        viewModelScope.launch {
            firestoreRepo.upsertUserProfile(
                email = user.email,
                displayName = user.displayName,
                photoUrl = user.photoUrl?.toString(),
                preferredLanguage = s.language.code,
                rememberedName = s.userMemory.name,
                themeDark = s.darkTheme
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        authListener?.let { runCatching { Firebase.auth.removeAuthStateListener(it) } }
        ttsManager.shutdown()
    }
}
