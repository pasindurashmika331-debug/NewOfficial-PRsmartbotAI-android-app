package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.media.MediaUtils
import com.example.ui.MainViewModel
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.theme.LocalPrExtras
import kotlinx.coroutines.launch
import java.io.File

@Composable
private fun SecondaryTopBar(title: String, onBack: () -> Unit) {
    val extras = LocalPrExtras.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("secondary_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        HorizontalDivider(color = extras.borderSubtle, thickness = 1.dp)
    }
}

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val extras = LocalPrExtras.current
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        SecondaryTopBar(title = "Sign in", onBack = onBack)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.border),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Sign in with Google to save your image history, sync preferences, and send inquiries. You can also chat right away without signing in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textMuted,
                        textAlign = TextAlign.Center
                    )

                    if (errorMessage != null) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.google_sign_in))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("continue_guest_button")
                    ) {
                        Text(stringResource(R.string.continue_without_login), color = extras.textMuted)
                    }
                }
            }
        }
    }
}

private data class HistoryCardItem(
    val id: String,
    val prompt: String,
    val isCloud: Boolean,
    val localFile: File? = null,
    val base64Thumb: String? = null
)

@Composable
fun HistoryScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateLogin: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extras = LocalPrExtras.current
    var previewItem by remember { mutableStateOf<HistoryCardItem?>(null) }

    val items = remember(state.currentUser, state.cloudImageHistory, state.localImageHistory) {
        val local = state.localImageHistory.map {
            HistoryCardItem(it.id, it.prompt, isCloud = false, localFile = File(it.localPath))
        }.filter { it.localFile?.exists() == true }
        val cloud = state.cloudImageHistory.map {
            HistoryCardItem(it.id, it.prompt, isCloud = true, base64Thumb = it.thumbnailBase64)
        }
        if (state.currentUser != null && cloud.isNotEmpty()) cloud else local
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        SecondaryTopBar(title = stringResource(R.string.image_history), onBack = onBack)

        if (state.currentUser == null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Showing images saved on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onNavigateLogin) {
                        Text("Sign in")
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = extras.textMuted, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No saved images yet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Generate an image in chat to see it saved here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(156.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { "${it.isCloud}_${it.id}" }) { item ->
                    val decodedBitmap = remember(item.base64Thumb) {
                        MediaUtils.decodeBase64Bitmap(item.base64Thumb)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extras.border),
                        modifier = Modifier.clickable { previewItem = item }
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                when {
                                    item.localFile != null -> AsyncImage(
                                        model = item.localFile,
                                        contentDescription = item.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    decodedBitmap != null -> Image(
                                        bitmap = decodedBitmap.asImageBitmap(),
                                        contentDescription = item.prompt,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    else -> Icon(
                                        Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = extras.textMuted,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val ok = when {
                                            item.localFile != null -> MediaUtils.saveImageToGallery(context, item.localFile).isSuccess
                                            decodedBitmap != null -> MediaUtils.saveBitmapToGallery(context, decodedBitmap).isSuccess
                                            else -> false
                                        }
                                        viewModel.showSnack(if (ok) "Saved to Gallery" else "Couldn't save image")
                                    }
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Save", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        if (item.isCloud) viewModel.deleteCloudHistoryItem(item.id)
                                        else viewModel.deleteLocalHistoryItem(item.id)
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp), tint = extras.textMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewItem?.let { item ->
        val decoded = remember(item.base64Thumb) { MediaUtils.decodeBase64Bitmap(item.base64Thumb) }
        val model: Any? = item.localFile ?: decoded
        if (model != null) {
            FullScreenImageDialog(
                imageModel = model,
                prompt = item.prompt,
                onDismiss = { previewItem = null },
                onSave = {
                    val ok = when {
                        item.localFile != null -> MediaUtils.saveImageToGallery(context, item.localFile).isSuccess
                        decoded != null -> MediaUtils.saveBitmapToGallery(context, decoded).isSuccess
                        else -> false
                    }
                    viewModel.showSnack(if (ok) "Saved to Gallery" else "Couldn't save image")
                },
                onShare = {
                    val file = item.localFile ?: decoded?.let { MediaUtils.saveBitmapToInternalFile(context, it, "share") }
                    if (file != null) MediaUtils.shareFile(context, file, "image/png", "Share AI Image")
                }
            )
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    DocumentPage(
        title = stringResource(R.string.privacy_policy),
        onBack = onBack,
        sections = listOf(
            "Data We Store Locally" to "Your chats, bookmarks, theme, language preference, notes, reminders, and tasks are stored privately on your device so PR Smartbot AI works smoothly even without an account.",
            "Optional Google Sign-In" to "If you choose to sign in with Google, your basic profile details (name, email, avatar) and saved image history thumbnails are stored securely under your private account in Cloud Firestore.",
            "AI Processing" to "Prompts and attached files you submit are securely transmitted via Firebase AI Logic with App Check attestation solely to generate your requested replies, images, or video scenes.",
            "Media & Permissions" to "PR Smartbot AI uses the zero-permission Android Photo Picker and Document Picker. Camera access is requested only when you tap Take Photo.",
            "Your Control" to "You can delete individual chats, clear all chats without signing out, remove saved images from Image History, or sign out anytime."
        )
    )
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    DocumentPage(
        title = stringResource(R.string.terms_conditions),
        onBack = onBack,
        sections = listOf(
            "Acceptable Use" to "Use PR Smartbot AI responsibly for learning, writing, creativity, coding, and everyday assistance. Do not use the app to produce harmful, illegal, or deceptive content.",
            "AI-Generated Output" to "Responses, images, and videos are generated by AI and may occasionally contain inaccuracies. Always review important medical, legal, financial, or technical information independently.",
            "Your Content" to "You keep ownership of the prompts, attachments, and notes you create inside the app. Only upload files you have permission to share.",
            "Service Availability" to "Features rely on network connectivity and cloud services. We continually refine PR Smartbot AI to keep the experience fast, friendly, and reliable.",
            "Contact" to "Questions about these terms can be submitted anytime from the Contact Us page."
        )
    )
}

@Composable
private fun DocumentPage(
    title: String,
    onBack: () -> Unit,
    sections: List<Pair<String, String>>
) {
    val extras = LocalPrExtras.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        SecondaryTopBar(title = title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            sections.forEach { (heading, body) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun ContactScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extras = LocalPrExtras.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(state.currentUser?.displayName ?: "") }
    var email by remember { mutableStateOf(state.currentUser?.email ?: "") }
    var message by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        SecondaryTopBar(title = stringResource(R.string.contact_us), onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.border),
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (submitted) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("Message received", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (state.currentUser != null) "Thank you for reaching out! Your message has been sent."
                                else "Thank you for reaching out! Your message is saved on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.textMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            TextButton(
                                onClick = {
                                    submitted = false
                                    message = ""
                                }
                            ) { Text("Send another message") }
                        }
                    } else {
                        Text(
                            "Send feedback, questions, or ideas directly to PR Smartbot AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.textMuted
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Your Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("contact_name_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email Address") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("contact_email_input")
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it },
                            label = { Text("Message") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("contact_message_input")
                        )
                        if (errorText != null) {
                            Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = {
                                errorText = when {
                                    name.isBlank() -> "Please enter your name."
                                    !email.contains("@") || email.length < 5 -> "Please enter a valid email address."
                                    message.isBlank() -> "Please enter a message."
                                    else -> null
                                }
                                if (errorText == null) {
                                    submitting = true
                                    scope.launch {
                                        viewModel.submitContact(name, email, message)
                                        submitting = false
                                        submitted = true
                                    }
                                }
                            },
                            enabled = !submitting,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("contact_submit_button")
                        ) {
                            if (submitting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Text("Send Message")
                        }
                    }
                }
            }
        }
    }
}
