package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class CompanionViewModel(private val repository: CompanionRepository) : ViewModel() {

    val tasksList: StateFlow<List<TaskEntity>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notesList: StateFlow<List<NoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatList: StateFlow<List<ChatEntity>> = repository.chats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chatInput = MutableStateFlow("")
    val chatInput: StateFlow<String> = _chatInput.asStateFlow()

    private val _aiPending = MutableStateFlow(false)
    val aiPending: StateFlow<Boolean> = _aiPending.asStateFlow()

    private val _userName = MutableStateFlow("Commander")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    init {
        // Safe check on startup: if history is empty, insert a welcome message
        viewModelScope.launch {
            repository.chats.first().let { chats ->
                if (chats.isEmpty()) {
                    repository.addChat(
                        ChatEntity(
                            message = "Welcome! I'm Gemini Companion, your intelligent task-planning sidekick. You can type instructions or ask general questions, or enter a complex project in 'Smart Generator' to instantly layout a synchronized phase-by-phase action plan. How can I facilitate your productivity today?",
                            isUser = false
                        )
                    )
                }
            }
        }
    }

    fun onChatInputChange(newValue: String) {
        _chatInput.value = newValue
    }

    fun updateUserName(name: String) {
        if (name.isNotBlank()) {
            _userName.value = name.trim()
        }
    }

    fun clearNotifications() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun sendChatMessage() {
        val prompt = _chatInput.value
        if (prompt.isBlank() || _aiPending.value) return

        _chatInput.value = ""
        viewModelScope.launch {
            // Save user message
            repository.addChat(ChatEntity(message = prompt.trim(), isUser = true))
            
            _aiPending.value = true
            val response = repository.generateChatResponse(prompt)
            _aiPending.value = false

            // Save AI reply
            repository.addChat(ChatEntity(message = response, isUser = false))
        }
    }

    fun generateSmartTasks(objective: String) {
        if (objective.isBlank() || _aiPending.value) return

        viewModelScope.launch {
            _aiPending.value = true
            _errorMessage.value = null
            _successMessage.value = null

            val result = repository.generateAndSaveSmartTasks(objective)
            _aiPending.value = false

            if (result.isSuccess) {
                _successMessage.value = "AI Plan generated & synchronized successfully!"
            } else {
                _errorMessage.value = result.exceptionOrNull()?.localizedMessage 
                    ?: "An unexpected error occurred during tactical planning."
            }
        }
    }

    fun addTask(title: String, notes: String, priority: String, category: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(
                TaskEntity(
                    title = title.trim(),
                    notes = notes.trim(),
                    priority = priority.uppercase(),
                    category = category.trim().takeIf { it.isNotEmpty() } ?: "General"
                )
            )
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task.copy(isCompleted = !task.isCompleted))
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch {
            repository.clearCompletedTasks()
        }
    }

    fun addNote(title: String, content: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            repository.addNote(
                NoteEntity(
                    title = title.trim(),
                    content = content.trim()
                )
            )
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun clearChatLogs() {
        viewModelScope.launch {
            repository.clearChats()
            repository.addChat(
                ChatEntity(
                    message = "Chat history cleared. Re-initializing helper systems.",
                    isUser = false
                )
            )
        }
    }

    // Factory Class for construction
    class Factory(private val repository: CompanionRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CompanionViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return CompanionViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
