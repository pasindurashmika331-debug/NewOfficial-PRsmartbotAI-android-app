package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.MediaUtils
import com.example.ui.MainViewModel
import com.example.ui.components.ChatComposer
import com.example.ui.components.ChatTopBar
import com.example.ui.components.HeroEmptyState
import com.example.ui.components.MessageBubble
import com.example.ui.components.SidebarDrawerContent
import com.example.ui.theme.LocalPrExtras
import java.io.File

@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onNavigateLogin: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onNavigateTerms: () -> Unit,
    onNavigateContact: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val speakingId by viewModel.ttsManager.speakingMessageId.collectAsStateWithLifecycle()
    val extras = LocalPrExtras.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    // Snack notifications
    LaunchedEffect(state.snackMessage) {
        val msg = state.snackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackMessage()
    }

    // Smooth auto-scroll on new messages / streaming chunks
    val messages = state.activeMessages
    val lastTextLen = messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(messages.size, lastTextLen) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // Close sidebar cleanly on system back press
    BackHandler(enabled = state.sidebarOpen) {
        viewModel.setSidebarOpen(false)
    }

    // Zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.attachUri(uri)
    }

    // Document Picker (PDF, DOCX, TXT)
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.attachUri(uri)
    }

    // Camera Capture Launcher
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            viewModel.attachCapturedPhoto(file)
        }
        pendingCameraFile = null
    }

    fun launchCameraCapture() {
        val file = MediaUtils.createCameraPhotoFile(context)
        pendingCameraFile = file
        val uri = MediaUtils.fileProviderUri(context, file)
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCameraCapture()
        else viewModel.showSnack("Camera permission is needed to take a photo.")
    }

    val subtleBgBrush = if (extras.isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF0A1426), Color(0xFF08111F), Color(0xFF070E1A))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9), Color(0xFFF8FAFC))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(subtleBgBrush)
            // Left-edge swipe right gesture opens the mobile sidebar
            .pointerInput(state.sidebarOpen) {
                if (!state.sidebarOpen) {
                    var dragStartX = 0f
                    var totalDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragStartX = offset.x
                            totalDx = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            totalDx += dragAmount
                            if (dragStartX < 56.dp.toPx() && totalDx > 48.dp.toPx()) {
                                viewModel.setSidebarOpen(true)
                                dragStartX = 9999f
                            }
                        }
                    )
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChatTopBar(
                hasActiveChat = state.activeChat != null,
                darkTheme = state.darkTheme,
                currentUser = state.currentUser,
                onOpenSidebar = { viewModel.setSidebarOpen(true) },
                onNewChat = { viewModel.createNewChat() },
                onNavigateLogin = onNavigateLogin,
                onNavigateHistory = onNavigateHistory,
                onNavigatePrivacy = onNavigatePrivacy,
                onNavigateTerms = onNavigateTerms,
                onNavigateContact = onNavigateContact,
                onRenameChat = {
                    renameText = state.activeChat?.title.orEmpty()
                    showRenameDialog = true
                },
                onDeleteChat = {
                    state.activeChatId?.let { viewModel.deleteChat(it) }
                },
                onClearAllChats = { showClearConfirm = true },
                onExportChat = {
                    val session = state.activeChat
                    if (session != null) {
                        val file = MediaUtils.exportChatAsMarkdown(context, session, messages)
                        MediaUtils.shareFile(context, file, "text/markdown", "Export Chat")
                    }
                },
                onToggleTheme = { viewModel.toggleTheme() },
                onSignOut = onSignOut
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (messages.isEmpty()) {
                    HeroEmptyState(
                        onSelectQuickAction = { prefill -> viewModel.prefillPrompt(prefill) }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageBubble(
                                message = msg,
                                isBookmarked = msg.id in state.favoriteMessageIds,
                                isSpeaking = speakingId == msg.id,
                                onToggleFavorite = { viewModel.toggleFavorite(msg) },
                                onToggleSpeak = {
                                    viewModel.ttsManager.toggleSpeak(msg.id, msg.text, state.language)
                                },
                                onSnack = { viewModel.showSnack(it) }
                            )
                        }
                    }
                }
            }

            ChatComposer(
                inputText = state.inputText,
                language = state.language,
                attachments = state.pendingAttachments,
                imageAttachMode = state.imageAttachMode,
                generation = state.generation,
                onInputChange = { viewModel.setInputText(it) },
                onRemoveAttachment = { viewModel.removeAttachment(it) },
                onChangeAttachMode = { viewModel.setImageAttachMode(it) },
                onPickImage = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickFile = {
                    docPickerLauncher.launch(
                        arrayOf(
                            "application/pdf",
                            "text/plain",
                            "text/markdown",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    )
                },
                onTakePhoto = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) launchCameraCapture()
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onSend = { viewModel.sendMessage() },
                onStop = { viewModel.stopGeneration() }
            )
        }

        // Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 112.dp)
        )

        // Off-Canvas Mobile Sidebar Scrim
        AnimatedVisibility(
            visible = state.sidebarOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { viewModel.setSidebarOpen(false) }
            )
        }

        // Off-Canvas Mobile Sidebar Drawer with Swipe-to-Close
        AnimatedVisibility(
            visible = state.sidebarOpen,
            enter = slideInHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                initialOffsetX = { -it }
            ),
            exit = slideOutHorizontally(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetX = { -it }
            ),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            var closeDrag by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(304.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (closeDrag < -60.dp.toPx()) viewModel.setSidebarOpen(false)
                                closeDrag = 0f
                            },
                            onDragCancel = { closeDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                if (dragAmount < 0 || closeDrag < 0) closeDrag += dragAmount
                            }
                        )
                    }
            ) {
                SidebarDrawerContent(
                    state = state,
                    onClose = { viewModel.setSidebarOpen(false) },
                    onNewChat = { viewModel.createNewChat() },
                    onSelectChat = { viewModel.selectChat(it) },
                    onDeleteChat = { viewModel.deleteChat(it) },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectTab = { viewModel.setSidebarTab(it) },
                    onSelectLanguage = { viewModel.setLanguage(it) },
                    onToggleTheme = { viewModel.toggleTheme() },
                    onPrefillTool = { viewModel.prefillPrompt(it) },
                    onAddNote = { t, c -> viewModel.addNote(t, c) },
                    onDeleteNote = { viewModel.deleteNote(it) },
                    onAddReminder = { t, time -> viewModel.addReminder(t, time) },
                    onToggleReminder = { viewModel.toggleReminder(it) },
                    onDeleteReminder = { viewModel.deleteReminder(it) },
                    onAddTask = { viewModel.addTask(it) },
                    onToggleTask = { viewModel.toggleTask(it) },
                    onDeleteTask = { viewModel.deleteTask(it) }
                )
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.activeChatId?.let { viewModel.renameChat(it, renameText) }
                        showRenameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all chats?") },
            text = {
                Text("This removes your saved conversations on this device. You will stay signed in.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllChats()
                        showClearConfirm = false
                    }
                ) { Text("Clear All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
