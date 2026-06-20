package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Init database, network services, and repository layers
        val database = CompanionDatabase.getDatabase(applicationContext)
        val geminiService = GeminiNetwork.apiService
        val repository = CompanionRepository(
            database.taskDao(),
            database.noteDao(),
            database.chatDao(),
            geminiService
        )

        // Bind ViewModel with a proper Factory
        val viewModelClass = CompanionViewModel::class.java
        val factory = CompanionViewModel.Factory(repository)
        val viewModel: CompanionViewModel by viewModels { factory }

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ObsidianBg
                ) { innerPadding ->
                    WorkspaceRootScreen(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun WorkspaceRootScreen(
    viewModel: CompanionViewModel,
    modifier: Modifier = Modifier
) {
    val tasks by viewModel.tasksList.collectAsStateWithLifecycle()
    val notes by viewModel.notesList.collectAsStateWithLifecycle()
    val chats by viewModel.chatList.collectAsStateWithLifecycle()
    
    val chatInput by viewModel.chatInput.collectAsStateWithLifecycle()
    val aiPending by viewModel.aiPending.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by viewModel.successMessage.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("PLANNER") } // PLANNER, CHAT, SCRIBBLES
    var showProfileDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Radial dark night glow
    val backgroundBrush = Brush.radialGradient(
        colors = listOf(Color(0xFF1E283F), ObsidianBg),
        center = Offset(0.5f, 0.0f),
        radius = 2400f
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // ==========================================
            // HEADER BAR
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                    val timeGreeting = when (hour) {
                        in 0..11 -> "Good morning"
                        in 12..16 -> "Good afternoon"
                        else -> "Good evening"
                    }
                    Text(
                        text = "$timeGreeting,",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { showProfileDialog = true }
                    ) {
                        Text(
                            text = userName,
                            color = TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit name",
                            tint = CelestialPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                PulseStateIndicator(isActive = aiPending)
            }

            // ==========================================
            // GLOBAL NOTIFICATION ENGINE
            // ==========================================
            NotificationBanner(
                errorMessage = errorMessage,
                successMessage = successMessage,
                onDismiss = { viewModel.clearNotifications() }
            )

            // ==========================================
            // METRIC COUNTER ROW
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val totalTasks = tasks.size
                val pendingTasks = tasks.count { !it.isCompleted }
                val currentScribbles = notes.size

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = TransparentGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Active Tasks", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("$pendingTasks / $totalTasks", color = CelestialPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = TransparentGlass),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Total Memos", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("$currentScribbles Saved", color = MintSecondary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ==========================================
            // INTERACTIVE CUSTOM TABS
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("PLANNER", "AI BRAIN CHAT", "SCRIBBLES").forEach { tab ->
                    val isSelected = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CelestialPrimary.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable { activeTab = tab }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab,
                            color = if (isSelected) CelestialPrimary else TextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }

            // ==========================================
            // ACTIVE CANVAS SWITCH
            // ==========================================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    "PLANNER" -> PlannerTabScreen(
                        tasks = tasks,
                        aiPending = aiPending,
                        onAddTask = { t, n, p, c -> viewModel.addTask(t, n, p, c) },
                        onToggleTask = { viewModel.toggleTaskCompletion(it) },
                        onDeleteTask = { viewModel.deleteTask(it) },
                        onGenerateSmartPlan = { viewModel.generateSmartTasks(it) },
                        onClearCompleted = { viewModel.clearCompletedTasks() }
                    )
                    "AI BRAIN CHAT" -> ChatTabScreen(
                        chats = chats,
                        chatInput = chatInput,
                        aiPending = aiPending,
                        onInputChange = { viewModel.onChatInputChange(it) },
                        onSendMessage = { viewModel.sendChatMessage() },
                        onClearChats = { viewModel.clearChatLogs() }
                    )
                    "SCRIBBLES" -> ScribblesTabScreen(
                        notes = notes,
                        aiPending = aiPending,
                        onSaveNote = { title, content -> viewModel.addNote(title, content) },
                        onDeleteNote = { viewModel.deleteNote(it) },
                        onSummarizeWithAI = { note ->
                            // Prompts AI under chat input and switches tab to let them read it
                            viewModel.onChatInputChange("Analyze and provide key strategic summaries and bullet takeaways for my note: '${note.title}':\n${note.content}")
                            activeTab = "AI BRAIN CHAT"
                        }
                    )
                }
            }
        }

        // ==========================================
        // COMMANDER RENAME DIALOG
        // ==========================================
        if (showProfileDialog) {
            var tempName by remember { mutableStateOf(userName) }
            AlertDialog(
                onDismissRequest = { showProfileDialog = false },
                title = { Text("Synchronize Identity", color = TextPrimary) },
                text = {
                    Column {
                        Text("Set your custom Commander alias used by Gemini Companion:", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        OutlinedTextField(
                            value = tempName,
                            onValueChange = { tempName = it },
                            label = { Text("Alias") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedBorderColor = CelestialPrimary,
                                unfocusedBorderColor = TextSecondary
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.updateUserName(tempName)
                            showProfileDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CelestialPrimary)
                    ) {
                        Text("Save Status", color = ObsidianBg, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProfileDialog = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                },
                containerColor = DeepSurface,
                textContentColor = TextPrimary
            )
        }
    }
}

// ====================================================================================
// TAB CANVASES
// ====================================================================================

@Composable
fun PlannerTabScreen(
    tasks: List<TaskEntity>,
    aiPending: Boolean,
    onAddTask: (title: String, notes: String, priority: String, category: String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onGenerateSmartPlan: (String) -> Unit,
    onClearCompleted: () -> Unit
) {
    var manualTitle by remember { mutableStateOf("") }
    var manualNotes by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf("MEDIUM") }
    var selectedCategory by remember { mutableStateOf("General") }

    var smartObjectiveInput by remember { mutableStateOf("") }
    var showManualForm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        
        // --- 1. SMART THEMATIC GENERATOR ---
        item {
            GlassyCard {
                Text(
                    text = "🤖 Gemini Smart Planner",
                    color = MintSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = "Type an objective and Gemini will formulate a step-by-step master plan, inserting individual milestones directly into your schedule.",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = smartObjectiveInput,
                        onValueChange = { smartObjectiveInput = it },
                        placeholder = { Text("e.g. Plan weekend camping list, Prepare for midterm exam...") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = MintSecondary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (smartObjectiveInput.isNotBlank() && !aiPending) {
                                onGenerateSmartPlan(smartObjectiveInput)
                                smartObjectiveInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintSecondary),
                        enabled = !aiPending && smartObjectiveInput.isNotBlank(),
                        modifier = Modifier.height(56.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        if (aiPending) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianBg, strokeWidth = 2.dp)
                        } else {
                            Text("PLAN", color = ObsidianBg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // --- 2. QUICK ADD & TOGGLE MANUAL FORM ---
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showManualForm) "New Task Details" else "Task Roadmap",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                TextButton(onClick = { showManualForm = !showManualForm }) {
                    Text(
                        text = if (showManualForm) "Collapse Form" else "Add Manual Task",
                        color = CelestialPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showManualForm) {
            item {
                GlassyCard {
                    OutlinedTextField(
                        value = manualTitle,
                        onValueChange = { manualTitle = it },
                        label = { Text("Task Title") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = manualNotes,
                        onValueChange = { manualNotes = it },
                        label = { Text("Task Notes (Optional)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Priority Selector
                        Box(modifier = Modifier.weight(1f)) {
                            var expandedPriWay by remember { mutableStateOf(false) }
                            Button(
                                onClick = { expandedPriWay = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.05f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Priority: $selectedPriority", color = TextPrimary, fontSize = 11.sp)
                            }
                            DropdownMenu(
                                expanded = expandedPriWay,
                                onDismissRequest = { expandedPriWay = false },
                                modifier = Modifier.background(DeepSurface)
                            ) {
                                listOf("HIGH", "MEDIUM", "LOW").forEach { level ->
                                    DropdownMenuItem(
                                        text = { Text(level, color = TextPrimary) },
                                        onClick = {
                                            selectedPriority = level
                                            expandedPriWay = false
                                        }
                                    )
                                }
                            }
                        }

                        // Category
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = { selectedCategory = it },
                            label = { Text("Category") },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (manualTitle.isNotBlank()) {
                                onAddTask(manualTitle, manualNotes, selectedPriority, selectedCategory)
                                manualTitle = ""
                                manualNotes = ""
                                selectedPriority = "MEDIUM"
                                selectedCategory = "General"
                                showManualForm = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CelestialPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Add to Roadmap", color = ObsidianBg, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // --- 3. RENDERING TASKS ---
        if (tasks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "🗓️ Your timeline is perfectly clear.",
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Type an objective into the Smart Planner above to synthesize customized plans instantly.",
                            color = TextSecondary.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        } else {
            // Uncompleted items
            val incompleteTasks = tasks.filter { !it.isCompleted }
            if (incompleteTasks.isNotEmpty()) {
                item {
                    Text("ACTIVE PLANS", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                }
                items(incompleteTasks, key = { it.id }) { task ->
                    TaskRow(task = task, onToggle = onToggleTask, onDelete = onDeleteTask)
                }
            }

            // Completed items
            val completedTasks = tasks.filter { it.isCompleted }
            if (completedTasks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("COMPLETED STATUS", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        TextButton(onClick = onClearCompleted) {
                            Text("Clear Completed", color = PriorityHigh, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(completedTasks, key = { it.id }) { task ->
                    TaskRow(task = task, onToggle = onToggleTask, onDelete = onDeleteTask)
                }
            }
        }
    }
}

@Composable
fun TaskRow(
    task: TaskEntity,
    onToggle: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit
) {
    val leftBorderColor = if (task.isCompleted) {
        CompletedTint
    } else {
        when (task.priority.uppercase()) {
            "HIGH" -> PriorityHigh
            "LOW" -> PriorityLow
            else -> PriorityMedium
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                1.dp,
                if (task.isCompleted) CompletedTint.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f),
                RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (task.isCompleted) Color.Black.copy(alpha = 0.2f) else TransparentGlass
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawRightColoredEdge(leftBorderColor)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            
            // Checkbox Container
            IconButton(
                onClick = { onToggle(task) },
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        if (task.isCompleted) CompletedTint.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .border(
                        1.dp,
                        if (task.isCompleted) CompletedTint else Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                if (task.isCompleted) {
                    Icon(Icons.Default.Check, contentDescription = "Done", tint = CompletedTint, modifier = Modifier.size(16.dp))
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))

            // Body
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    color = if (task.isCompleted) TextSecondary.copy(alpha = 0.6f) else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (task.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                )
                if (task.notes.isNotBlank()) {
                    Text(
                        text = task.notes,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!task.isCompleted) {
                        PriorityBadge(task.priority)
                    }
                    CategoryChip(task.category)
                }
            }

            // Trash Button
            IconButton(
                onClick = { onDelete(task) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete task", tint = TextSecondary.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

// Extension to cleanly draw a colored indicator line on the left side of task card
fun Modifier.drawRightColoredEdge(color: Color): Modifier = this.drawBehind {
    drawRect(
        color = color,
        topLeft = Offset(0f, 0f),
        size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height)
    )
}

// Helper drawing delegate
private fun Modifier.drawBehind(onDraw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit): Modifier =
    this.then(androidx.compose.ui.draw.drawBehind(onDraw))


// ====================================================================================
// CHAT TAB
// ====================================================================================

@Composable
fun ChatTabScreen(
    chats: List<ChatEntity>,
    chatInput: String,
    aiPending: Boolean,
    onInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onClearChats: () -> Unit
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Autoscroll chat list
    LaunchedEffect(chats.size, aiPending) {
        if (chats.isNotEmpty()) {
            listState.animateScrollToItem(chats.size - 1)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        
        // Dynamic controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AI Brainstorming Chatroom", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            TextButton(onClick = onClearChats) {
                Text("Clear logs", color = PriorityHigh.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }

        // Suggestions Tray
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val suggestions = listOf(
                "Write study list for Python",
                "Suggest 3 productivity quotes",
                "Draft focus routine tips"
            )
            suggestions.forEach { suggest ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .clickable { onInputChange(suggest) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(suggest, color = CelestialPrimary, fontSize = 11.sp)
                }
            }
        }

        // Chat Bubble Workspace
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chats) { chat ->
                    ChatBubble(chat = chat)
                }

                if (aiPending) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 60.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(bottomStart = 2.dp, topStart = 16.dp, topEnd = 16.dp, bottomEnd = 16.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MintSecondary, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Companion is brainstorming...", color = MintSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Text input dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = chatInput,
                onValueChange = onInputChange,
                placeholder = { Text("Ask Gemini anything...") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = CelestialPrimary,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.15f)
                ),
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { onSendMessage() },
                enabled = chatInput.isNotBlank() && !aiPending,
                modifier = Modifier
                    .size(54.dp)
                    .background(
                        if (chatInput.isNotBlank() && !aiPending) CelestialPrimary else Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send",
                    tint = if (chatInput.isNotBlank() && !aiPending) ObsidianBg else TextSecondary
                )
            }
        }
    }
}

@Composable
fun ChatBubble(chat: ChatEntity) {
    val arrangement = if (chat.isUser) Arrangement.End else Arrangement.Start
    val bubbleColor = if (chat.isUser) CelestialPrimary.copy(alpha = 0.12f) else DeepSurface
    val bubbleBorder = if (chat.isUser) CelestialPrimary.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.05f)
    val textAlignment = if (chat.isUser) TextAlign.End else TextAlign.Start

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = arrangement
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (chat.isUser) 16.dp else 2.dp,
                        bottomEnd = if (chat.isUser) 2.dp else 16.dp
                    )
                )
                .background(bubbleColor)
                .border(
                    1.dp,
                    bubbleBorder,
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (chat.isUser) 16.dp else 2.dp,
                        bottomEnd = if (chat.isUser) 2.dp else 16.dp
                    )
                )
                .padding(12.dp)
        ) {
            Text(
                text = chat.message,
                color = TextPrimary,
                fontSize = 13.sp,
                textAlign = textAlignment,
                fontWeight = if (chat.isUser) FontWeight.Medium else FontWeight.Normal
            )
        }
    }
}


// ====================================================================================
// SCRIBBLES TAB (NOTES)
// ====================================================================================

@Composable
fun ScribblesTabScreen(
    notes: List<NoteEntity>,
    aiPending: Boolean,
    onSaveNote: (title: String, content: String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onSummarizeWithAI: (NoteEntity) -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var notebookFormOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Scribble Board", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            TextButton(onClick = { notebookFormOpen = !notebookFormOpen }) {
                Text(
                    text = if (notebookFormOpen) "Close Scribble Deck" else "Create Note Memo",
                    color = CelestialPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Animated form dock
        if (notebookFormOpen) {
            GlassyCard(modifier = Modifier.padding(bottom = 12.dp)) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Memo Topic Title") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = contentInput,
                    onValueChange = { contentInput = it },
                    label = { Text("Write notes, details or code snippets...") },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .padding(bottom = 12.dp)
                )
                Button(
                    onClick = {
                        if (titleInput.isNotBlank() && contentInput.isNotBlank()) {
                            onSaveNote(titleInput, contentInput)
                            titleInput = ""
                            contentInput = ""
                            notebookFormOpen = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CelestialPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Quick Notebook Entry", color = ObsidianBg, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Scribbles scroll column
        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📝 No personal scribe notes recorded.", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("Capture random bullet points, reminders or ideas quickly in the creator memo board above.", color = TextSecondary.copy(alpha = 0.5f), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    ScribbleCard(note = note, onDelete = onDeleteNote, onSummarize = onSummarizeWithAI)
                }
            }
        }
    }
}

@Composable
fun ScribbleCard(
    note: NoteEntity,
    onDelete: (NoteEntity) -> Unit,
    onSummarize: (NoteEntity) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = TransparentGlass)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = note.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onDelete(note) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = "Delete note", tint = TextSecondary.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Body content
            Text(
                text = note.content,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action
            Button(
                onClick = { onSummarize(note) },
                colors = ButtonDefaults.buttonColors(containerColor = CelestialPrimary.copy(alpha = 0.1f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Query Gemini", tint = CelestialPrimary, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Deep-Query Note", color = CelestialPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
