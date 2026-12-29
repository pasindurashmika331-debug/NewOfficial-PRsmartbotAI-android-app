package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.PromptIntelligence
import com.example.data.AppLanguage
import com.example.data.ChatAttachment
import com.example.data.ChatMessage
import com.example.data.ImageAttachMode
import com.example.data.MessageContentType
import com.example.data.MessageRole
import com.example.media.MediaUtils
import com.example.ui.GenerationStatus
import com.example.ui.theme.LocalPrExtras
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun ChatTopBar(
    hasActiveChat: Boolean,
    darkTheme: Boolean,
    currentUser: FirebaseUser?,
    onOpenSidebar: () -> Unit,
    onNewChat: () -> Unit,
    onNavigateLogin: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onNavigateTerms: () -> Unit,
    onNavigateContact: () -> Unit,
    onRenameChat: () -> Unit,
    onDeleteChat: () -> Unit,
    onClearAllChats: () -> Unit,
    onExportChat: () -> Unit,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val extras = LocalPrExtras.current
    var showMoreMenu by remember { mutableStateOf(false) }
    var showAvatarMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenSidebar,
                    modifier = Modifier.testTag("hamburger_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.open_menu),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (currentUser == null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onNavigateLogin)
                            .testTag("topbar_signin_button")
                    ) {
                        Text(
                            text = stringResource(R.string.sign_in),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    Box {
                        IconButton(
                            onClick = { showAvatarMenu = true },
                            modifier = Modifier.testTag("topbar_avatar_button")
                        ) {
                            val photo = currentUser.photoUrl
                            if (photo != null) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = "Account menu",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (currentUser.displayName ?: currentUser.email ?: "U").take(1).uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        DropdownMenu(
                            expanded = showAvatarMenu,
                            onDismissRequest = { showAvatarMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        currentUser.email ?: currentUser.displayName ?: "Signed in",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = { showAvatarMenu = false },
                                enabled = false
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.image_history)) },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = {
                                    showAvatarMenu = false
                                    onNavigateHistory()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sign_out)) },
                                leadingIcon = { Icon(Icons.Rounded.Logout, contentDescription = null) },
                                onClick = {
                                    showAvatarMenu = false
                                    onSignOut()
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("topbar_new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NoteAdd,
                        contentDescription = stringResource(R.string.new_chat),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("topbar_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        if (hasActiveChat) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rename_chat)) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onRenameChat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_chat)) },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onExportChat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete_chat)) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onDeleteChat()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear_all_chats)) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onClearAllChats()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.image_history)) },
                            leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateHistory()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (darkTheme) R.string.light_mode else R.string.dark_mode)) },
                            leadingIcon = {
                                Icon(
                                    if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onToggleTheme()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.privacy_policy)) },
                            leadingIcon = { Icon(Icons.Rounded.PrivacyTip, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigatePrivacy()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.terms_conditions)) },
                            leadingIcon = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateTerms()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.contact_us)) },
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onNavigateContact()
                            }
                        )
                        HorizontalDivider()
                        if (currentUser == null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sign_in)) },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onNavigateLogin()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.sign_out)) },
                                leadingIcon = { Icon(Icons.Rounded.Logout, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    onSignOut()
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = extras.borderSubtle, thickness = 1.dp)
        }
    }
}

private data class QuickAction(val label: String, val icon: ImageVector, val prefill: String)

@Composable
fun HeroEmptyState(
    onSelectQuickAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalPrExtras.current
    val actions = remember {
        listOf(
            QuickAction("Write a story", Icons.Rounded.AutoAwesome, "Write a short, vivid story about "),
            QuickAction("Create an image", Icons.Rounded.Image, "Generate an image of "),
            QuickAction("Create a video", Icons.Rounded.Videocam, "Generate a video of "),
            QuickAction("Brainstorm ideas", Icons.Rounded.Lightbulb, "Brainstorm 10 creative ideas for "),
            QuickAction("Summarize text", Icons.Rounded.Summarize, "Summarize the following text in clear bullet points:\n\n"),
            QuickAction("Translate text", Icons.Rounded.Translate, "Translate the following text to English:\n\n")
        )
    }

    val subtitleGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier.size(52.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "PR Smartbot AI",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.hero_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(
                brush = subtitleGradient,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium
            ),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))

        actions.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { action ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, extras.border),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectQuickAction(action.prefill) }
                            .testTag("quick_action_${action.label.lowercase().replace(' ', '_')}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun MessageBubble(
    message: ChatMessage,
    isBookmarked: Boolean,
    isSpeaking: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleSpeak: () -> Unit,
    onSnack: (String) -> Unit
) {
    val extras = LocalPrExtras.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    val isUser = message.role == MessageRole.USER

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            // Attachment previews in sent user message
            if (message.attachments.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    items(message.attachments, key = { it.id }) { att ->
                        if (att.isImage) {
                            AsyncImage(
                                model = File(att.localPath),
                                contentDescription = att.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extras.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(att.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            if (message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.widthIn(max = 300.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    when (message.contentType) {
                        MessageContentType.IMAGE -> {
                            message.generatedImagePath?.let { path ->
                                GeneratedImageCard(
                                    imagePath = path,
                                    prompt = message.text,
                                    onSaved = onSnack
                                )
                            }
                        }
                        MessageContentType.VIDEO -> {
                            GeneratedVideoCard(
                                videoPath = message.generatedVideoPath,
                                framePaths = message.slideshowFramePaths,
                                prompt = message.text,
                                onSaved = onSnack
                            )
                        }
                        MessageContentType.TEXT -> {
                            if (message.text.isBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "Thinking…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extras.textMuted
                                    )
                                }
                            } else {
                                MarkdownMessage(
                                    content = message.text,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Action Row for AI Messages
                    if (message.text.isNotBlank() && message.contentType == MessageContentType.TEXT && !message.isError) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(message.text))
                                    copied = true
                                    onSnack("Copied to clipboard")
                                }
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.copy_text),
                                    tint = if (copied) MaterialTheme.colorScheme.primary else extras.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = stringResource(R.string.favorite),
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else extras.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = onToggleSpeak) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = stringResource(if (isSpeaking) R.string.stop_speaking else R.string.speak_aloud),
                                    tint = if (isSpeaking) MaterialTheme.colorScheme.primary else extras.textMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Text(
                                text = MediaUtils.formatTimestamp(message.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = extras.textMuted.copy(alpha = 0.75f),
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatComposer(
    inputText: String,
    language: AppLanguage,
    attachments: List<ChatAttachment>,
    imageAttachMode: ImageAttachMode,
    generation: GenerationStatus,
    onInputChange: (String) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onChangeAttachMode: (ImageAttachMode) -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onTakePhoto: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val extras = LocalPrExtras.current
    var showAttachMenu by remember { mutableStateOf(false) }

    val placeholders = remember(language) { PromptIntelligence.placeholderSuggestions(language) }
    var placeholderIndex by remember(language) { mutableIntStateOf(0) }
    LaunchedEffect(language) {
        while (true) {
            delay(3800L)
            placeholderIndex = (placeholderIndex + 1) % placeholders.size
        }
    }

    val hasImageAttachment = attachments.any { it.isImage }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Active generation indicator for image/video tasks
        AnimatedVisibility(visible = generation.active && generation.streamingMessageId == null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = generation.label.ifBlank { "Working…" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (generation.progress != null) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { generation.progress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clip(CircleShape)
                        )
                    }
                }
            }
        }

        // Attachment Previews
        AnimatedVisibility(visible = attachments.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                if (hasImageAttachment) {
                    Row(
                        modifier = Modifier.padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            ImageAttachMode.TRANSFORM to "Transform image",
                            ImageAttachMode.ANALYZE to "Ask about image"
                        ).forEach { (mode, label) ->
                            val selected = imageAttachMode == mode
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else extras.border),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onChangeAttachMode(mode) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else extras.textMuted,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(attachments, key = { it.id }) { att ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extras.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (att.isImage) {
                                    AsyncImage(
                                        model = File(att.localPath),
                                        contentDescription = att.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = att.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 110.dp)
                                    )
                                    Text(
                                        text = MediaUtils.formatFileSize(att.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extras.textMuted
                                    )
                                }
                                IconButton(onClick = { onRemoveAttachment(att.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", modifier = Modifier.size(16.dp), tint = extras.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Main Input Bar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.testTag("attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.attach_media),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Upload Image") },
                            leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                onPickImage()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Upload File (PDF, DOCX, TXT)") },
                            leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                onPickFile()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Take Photo") },
                            leadingIcon = { Icon(Icons.Rounded.CameraAlt, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                onTakePhoto()
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp, max = 140.dp)
                        .padding(horizontal = 6.dp, vertical = 11.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = placeholders[placeholderIndex],
                            style = MaterialTheme.typography.bodyMedium,
                            color = extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = TextStyle(
                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_field")
                    )
                }

                val canSend = inputText.isNotBlank() || attachments.isNotEmpty()
                if (generation.active) {
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("stop_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.stop_generation),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onSend,
                        enabled = canSend,
                        modifier = Modifier.testTag("send_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    if (canSend) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.send_message),
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary else extras.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.chat_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = extras.textMuted,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.creator_credit),
            style = MaterialTheme.typography.labelSmall,
            color = extras.textMuted.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
    }
}
