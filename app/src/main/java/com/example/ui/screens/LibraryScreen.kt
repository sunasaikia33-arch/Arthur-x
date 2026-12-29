package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.memory.MemoryCategory
import com.example.data.memory.MemoryEntry
import com.example.ui.ArthurViewModel
import com.example.ui.ImageGenUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.IcePearl
import com.example.ui.theme.MistText
import com.example.ui.theme.ModalGlassSurface
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.RoseAlert
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    viewModel: ArthurViewModel,
    onOpenVault: () -> Unit,
    onOpenControls: () -> Unit,
    bottomBarInsetDp: Int = 88,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()

    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var imagePrompt by rememberSaveable { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<MemoryEntry?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Storage Access Framework JSON backup export
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.exportMemoriesJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.notifyMessage("Memories exported to JSON backup.")
                } catch (e: Exception) {
                    viewModel.notifyMessage("Export failed: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    // Zero-permission Android SAF JSON backup import
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    }.orEmpty()
                    if (text.isNotBlank()) viewModel.importMemoriesJson(text)
                } catch (e: Exception) {
                    viewModel.notifyMessage("Import failed: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    val filteredMemories = remember(memories, selectedCategory) {
        if (selectedCategory == null) memories
        else memories.filter { it.category == selectedCategory }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomBarInsetDp.dp + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero glass library banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.24f),
                        RoundedCornerShape(26.dp)
                    )
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_knowledge_banner)
                } else null
                AsyncImage(
                    model = R.drawable.img_knowledge_banner,
                    contentDescription = stringResource(R.string.cd_knowledge_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE6050811),
                                    Color(0x88050811),
                                    Color(0x22050811)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "LOCAL MEMORY & STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanGlow
                        )
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.headlineLarge,
                            color = IcePearl
                        )
                        Text(
                            text = "${memories.size} saved · SQLite FTS4 + Vector",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistText
                        )
                    }
                }
            }
        }

        // Quick jump cards to Biometric Vault & Device Guardrails
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_vault_card"),
                    accentTint = EmeraldSafe,
                    onClick = onOpenVault
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = EmeraldSafe,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Password Vault",
                            style = MaterialTheme.typography.titleMedium,
                            color = IcePearl
                        )
                        Text(
                            text = "Biometric · Keystore",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlateText
                        )
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_controls_card"),
                    accentTint = PrismViolet,
                    onClick = onOpenControls
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = PrismViolet,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = IcePearl
                        )
                        Text(
                            text = "Profiles · Oppo F31 Pro+",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlateText
                        )
                    }
                }
            }
        }

        // Cloud Image Generation Studio (Gemini Nano Banana 2.1)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                accentTint = PrismViolet
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Image Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = IcePearl
                            )
                            Text(
                                text = "Powered by Gemini Nano Banana 2.1",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlateText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = imagePrompt,
                            onValueChange = { imagePrompt = it },
                            placeholder = {
                                Text(
                                    "Describe a visual to generate…",
                                    color = MutedSlateText
                                )
                            },
                            singleLine = true,
                            colors = glassTextFieldColors(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("image_prompt_input")
                        )
                        Button(
                            onClick = { viewModel.generateImage(imagePrompt) },
                            enabled = imagePrompt.isNotBlank() && imageGenState !is ImageGenUiState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("generate_image_button")
                        ) {
                            Text("Create", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    when (val state = imageGenState) {
                        is ImageGenUiState.Idle -> Unit
                        is ImageGenUiState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = CyanGlow
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Synthesizing image (30–60s)…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistText
                                )
                            }
                        }
                        is ImageGenUiState.Success -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Image(
                                    bitmap = state.bitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cd_generated_image),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                                Text(
                                    text = "${state.modelName} · ${state.prompt}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlateText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        is ImageGenUiState.Error -> {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoseAlert
                            )
                        }
                    }
                }
            }
        }

        // Persistent Memory Manager header + Export / Import / Add actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Memory Manager",
                    style = MaterialTheme.typography.titleLarge,
                    color = IcePearl
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { exportLauncher.launch("arthur_memories_backup.json") },
                        modifier = Modifier.testTag("export_memory_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(R.string.cd_export_json),
                            tint = MistText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.testTag("import_memory_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Upload,
                            contentDescription = stringResource(R.string.cd_import_json),
                            tint = MistText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ElectricCyan.copy(alpha = 0.16f))
                            .testTag("add_memory_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_add_memory),
                            tint = CyanGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Category Filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${memories.size})") },
                    colors = glassChipColors()
                )
                MemoryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.name,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat.name) null else cat.name
                        },
                        label = { Text(cat.label) },
                        colors = glassChipColors()
                    )
                }
            }
        }

        // Memory cards or welcoming empty state
        if (filteredMemories.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No saved memories yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = IcePearl
                        )
                        Text(
                            text = "Tap + to save preferences, projects, notes, or book highlights locally with instant vector & FTS4 search.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlateText
                        )
                    }
                }
            }
        } else {
            items(filteredMemories, key = { it.id }) { entry ->
                MemoryItemCard(
                    entry = entry,
                    onPinToggle = { viewModel.toggleMemoryPin(entry) },
                    onEdit = { editingEntry = entry },
                    onDelete = { viewModel.deleteMemory(entry.id) }
                )
            }
        }
    }

    if (showAddDialog) {
        MemoryEditorDialog(
            initialEntry = null,
            onDismiss = { showAddDialog = false },
            onSave = { title, content, category, tags, pinned ->
                viewModel.addMemory(title, content, category, tags, pinned)
                showAddDialog = false
            }
        )
    }

    editingEntry?.let { entry ->
        MemoryEditorDialog(
            initialEntry = entry,
            onDismiss = { editingEntry = null },
            onSave = { title, content, category, tags, pinned ->
                viewModel.updateMemory(
                    entry.copy(
                        title = title,
                        content = content,
                        category = category.name,
                        tags = tags,
                        isPinned = pinned
                    )
                )
                editingEntry = null
            }
        )
    }
}

@Composable
private fun MemoryItemCard(
    entry: MemoryEntry,
    onPinToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val categoryLabel = MemoryCategory.entries
        .firstOrNull { it.name == entry.category }?.label ?: "Note"

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_card_${entry.id}"),
        accentTint = if (entry.isPinned) ElectricCyan else null,
        contentPadding = 14.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = categoryLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.isPinned) CyanGlow else MutedSlateText
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPinToggle) {
                        Icon(
                            imageVector = if (entry.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.cd_pin_memory),
                            tint = if (entry.isPinned) CyanGlow else MistText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.cd_edit_memory),
                            tint = MistText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.cd_delete_memory),
                            tint = RoseAlert.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = IcePearl
            )
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MistText
            )
            if (entry.tags.isNotBlank()) {
                Text(
                    text = "#${entry.tags.split(",").joinToString(" #") { it.trim() }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    initialEntry: MemoryEntry?,
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialEntry?.title.orEmpty()) }
    var content by remember { mutableStateOf(initialEntry?.content.orEmpty()) }
    var tags by remember { mutableStateOf(initialEntry?.tags.orEmpty()) }
    var category by remember {
        mutableStateOf(
            MemoryCategory.entries.firstOrNull { it.name == initialEntry?.category }
                ?: MemoryCategory.NOTE
        )
    }
    var pinned by remember { mutableStateOf(initialEntry?.isPinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ModalGlassSurface,
        titleContentColor = IcePearl,
        title = { Text(if (initialEntry == null) "Add Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Details (no passwords)") },
                    minLines = 3,
                    maxLines = 5,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma separated)") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = glassChipColors()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content, category, tags, pinned) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid
                )
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistText)
            }
        }
    )
}

@Composable
internal fun glassTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricCyan,
    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
    focusedTextColor = IcePearl,
    unfocusedTextColor = IcePearl,
    focusedLabelColor = CyanGlow,
    unfocusedLabelColor = MutedSlateText,
    cursorColor = CyanGlow
)

@Composable
internal fun glassChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
    selectedLabelColor = CyanGlow,
    containerColor = Color.White.copy(alpha = 0.06f),
    labelColor = MistText
)
