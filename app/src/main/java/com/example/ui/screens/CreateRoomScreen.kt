package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.UserProfile
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletSoft
import com.example.viewmodel.CreateRoomUiState
import kotlin.math.roundToInt

private class PickLocalDeviceFileContract : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            // Strictly restrict document picker to offline local storage on phone, tablet, or laptop (excludes Google Drive).
            putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        if (resultCode != Activity.RESULT_OK) return null
        return intent?.data
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun CreateRoomScreen(
    userProfile: UserProfile,
    uiState: CreateRoomUiState,
    onToggleTopic: (String) -> Unit,
    onCustomTopicChanged: (String) -> Unit,
    onAddCustomTopic: () -> Unit,
    onQuestionCountChanged: (Int) -> Unit,
    onPdfSelected: (Context, Uri) -> Unit,
    onFileDropped: (Context, Uri, () -> Unit) -> Unit,
    onTextDropped: (String, String?) -> Unit,
    onDropError: (String) -> Unit,
    onClearPdf: () -> Unit,
    onGenerateWithAi: (UserProfile) -> Unit,
    onGenerateWithBuiltInBank: (UserProfile) -> Unit,
    onRoomCreated: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isDragHovering by remember { mutableStateOf(false) }

    val localFilePickerLauncher = rememberLauncherForActivityResult(
        contract = PickLocalDeviceFileContract()
    ) { uri ->
        if (uri != null) {
            onPdfSelected(context, uri)
        }
    }

    val dragAndDropTarget = remember(activity, context) {
        object : DragAndDropTarget {
            override fun onStarted(event: DragAndDropEvent) {
                isDragHovering = true
            }

            override fun onEntered(event: DragAndDropEvent) {
                isDragHovering = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isDragHovering = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                isDragHovering = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragHovering = false
                val androidEvent = event.toAndroidDragEvent()
                val clipData = androidEvent.clipData ?: run {
                    onDropError("No file or document content detected in drop.")
                    return false
                }
                val permissions = activity?.requestDragAndDropPermissions(androidEvent)
                for (i in 0 until clipData.itemCount) {
                    val item = clipData.getItemAt(i)
                    val itemUri = item.uri
                    if (itemUri != null) {
                        onFileDropped(context, itemUri) {
                            permissions?.release()
                        }
                        return true
                    }
                    val itemText = item.text?.toString()?.trim().orEmpty()
                    if (itemText.startsWith("content://") || itemText.startsWith("file://")) {
                        val parsedUri = runCatching { Uri.parse(itemText) }.getOrNull()
                        if (parsedUri != null) {
                            onFileDropped(context, parsedUri) {
                                permissions?.release()
                            }
                            return true
                        }
                    } else if (itemText.isNotBlank()) {
                        permissions?.release()
                        onTextDropped(itemText, clipData.description?.label?.toString())
                        return true
                    }
                }
                permissions?.release()
                onDropError("Unsupported drop item. Drop a PDF, document, image, or text snippet.")
                return false
            }
        }
    }

    LaunchedEffect(uiState.createdRoomCode) {
        val code = uiState.createdRoomCode
        if (code != null) {
            onRoomCreated(code)
        }
    }

    Scaffold(
        containerColor = CanvasBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Create Quiz Room", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_room_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { true },
                    target = dragAndDropTarget
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Drag & Drop + Offline Local File Upload Zone
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(
                            width = if (isDragHovering) 2.dp else 1.dp,
                            color = if (isDragHovering) ElectricViolet else BorderHairline
                        )
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = ElectricViolet
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Drag & Drop or Local File Source",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Drag and drop a PDF, document, or notes anywhere on this screen (laptop/emulator supported), or tap below to open device offline storage.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(14.dp))

                            if (uiState.pdfFileName.isBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isDragHovering) ElectricViolet.copy(alpha = 0.14f)
                                            else VioletSoft.copy(alpha = 0.55f)
                                        )
                                        .border(
                                            width = if (isDragHovering) 2.5.dp else 1.5.dp,
                                            color = if (isDragHovering) ElectricViolet else ElectricViolet.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = !uiState.isExtractingPdf && !uiState.isGeneratingRoom) {
                                            localFilePickerLauncher.launch(Unit)
                                        }
                                        .padding(vertical = 24.dp, horizontal = 16.dp)
                                        .testTag("upload_pdf_zone"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uiState.isExtractingPdf) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                color = ElectricViolet,
                                                strokeWidth = 2.5.dp
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text("Reading file...", color = IndigoDeep)
                                        }
                                    } else if (isDragHovering) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.FileDownload,
                                                contentDescription = "Drop File Here",
                                                tint = ElectricViolet,
                                                modifier = Modifier.size(38.dp)
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "Drop File to Generate AI Questions",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = IndigoDeep
                                            )
                                            Text(
                                                text = "Release now to load your PDF or document",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ElectricViolet
                                            )
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.UploadFile,
                                                contentDescription = "Drag and Drop or Upload Local File",
                                                tint = ElectricViolet,
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "Drag & Drop File Here or Tap to Browse",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = IndigoDeep
                                            )
                                            Text(
                                                text = "In-screen laptop/emulator drop + offline local storage (PDF, DOCX, TXT, Images)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = EmeraldSoft,
                                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            tint = EmeraldSuccess
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = uiState.pdfFileName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = if (uiState.fileRawBytes != null) {
                                                    "Ready for AI (${uiState.fileRawBytes.size / 1024} KB)"
                                                } else {
                                                    "${uiState.pdfPageCount} page(s) • ${uiState.pdfExtractedText.length} chars extracted"
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
                                        }
                                        IconButton(onClick = onClearPdf) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove file")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Add Custom Topic Section (old topic mixer removed)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Add Custom Topic",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Enter your own topics for Gemini AI or to filter the built-in 90-question dataset.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = uiState.customTopicInput,
                                    onValueChange = onCustomTopicChanged,
                                    label = { Text("Custom topic") },
                                    placeholder = { Text("e.g. Biology, Capitals, Literature") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { onAddCustomTopic() }),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_topic_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                IconButton(
                                    onClick = onAddCustomTopic,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(VioletSoft)
                                        .testTag("add_custom_topic_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add topic",
                                        tint = IndigoDeep
                                    )
                                }
                            }

                            if (uiState.selectedTopics.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    uiState.selectedTopics.forEach { topic ->
                                        InputChip(
                                            selected = true,
                                            onClick = { onToggleTopic(topic) },
                                            label = { Text(topic) },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove $topic",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            colors = InputChipDefaults.inputChipColors(
                                                selectedContainerColor = IndigoDeep,
                                                selectedLabelColor = Color.White,
                                                selectedTrailingIconColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("topic_chip_$topic")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Question Count Selector (10 - 20)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Question Count",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Min 10 • Max 20 • 10s per question",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onQuestionCountChanged(uiState.questionCount - 1) },
                                        enabled = uiState.questionCount > 10,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(CanvasBg)
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                                    }
                                    Text(
                                        text = "${uiState.questionCount}",
                                        fontFamily = SpaceGroteskFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        color = IndigoDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                    IconButton(
                                        onClick = { onQuestionCountChanged(uiState.questionCount + 1) },
                                        enabled = uiState.questionCount < 20,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(CanvasBg)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase")
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Slider(
                                value = uiState.questionCount.toFloat().coerceIn(10f, 20f),
                                onValueChange = { onQuestionCountChanged(it.roundToInt()) },
                                valueRange = 10f..20f,
                                steps = 9,
                                colors = SliderDefaults.colors(
                                    thumbColor = IndigoDeep,
                                    activeTrackColor = ElectricViolet
                                ),
                                modifier = Modifier.testTag("question_count_slider")
                            )
                        }
                    }
                }

                // Error Banner
                if (uiState.errorMessage != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CrimsonSoft,
                            border = BorderStroke(1.dp, CrimsonDanger.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                color = CrimsonDanger,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                // 4. Generate & Open Lobby Buttons
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onGenerateWithAi(userProfile) },
                            enabled = !uiState.isGeneratingRoom && !uiState.isExtractingPdf,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("generate_ai_room_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoDeep)
                        ) {
                            if (uiState.isGeneratingRoom) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Text("Generating Quiz & Room...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Generate with Gemini AI & Open Lobby",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onGenerateWithBuiltInBank(userProfile) },
                            enabled = !uiState.isGeneratingRoom && !uiState.isExtractingPdf,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("use_builtin_bank_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = IndigoDeep)
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Use Built-In Dataset (AI Generates 3 Options)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
