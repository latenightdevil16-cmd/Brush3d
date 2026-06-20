package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CompanionRepository(
    private val taskDao: TaskDao,
    private val noteDao: NoteDao,
    private val chatDao: ChatDao,
    private val geminiService: GeminiApiService
) {
    val tasks: Flow<List<TaskEntity>> = taskDao.getAllTasks()
    val notes: Flow<List<NoteEntity>> = noteDao.getAllNotes()
    val chats: Flow<List<ChatEntity>> = chatDao.getChatHistory()

    suspend fun addTask(task: TaskEntity) = withContext(Dispatchers.IO) {
        taskDao.insertTask(task)
    }

    suspend fun updateTask(task: TaskEntity) = withContext(Dispatchers.IO) {
        taskDao.updateTask(task)
    }

    suspend fun deleteTask(task: TaskEntity) = withContext(Dispatchers.IO) {
        taskDao.deleteTask(task)
    }

    suspend fun clearCompletedTasks() = withContext(Dispatchers.IO) {
        taskDao.clearCompletedTasks()
    }

    suspend fun addNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        noteDao.insertNote(note)
    }

    suspend fun deleteNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        noteDao.deleteNote(note)
    }

    suspend fun addChat(chat: ChatEntity) = withContext(Dispatchers.IO) {
        chatDao.insertChat(chat)
    }

    suspend fun clearChats() = withContext(Dispatchers.IO) {
        chatDao.clearChatHistory()
    }

    /**
     * Sends a simple message to Gemini and returns the response.
     */
    suspend fun generateChatResponse(prompt: String): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API Key is not configured. Please enter your Gemini API Key in the AI Studio Secrets panel."
        }

        val request = MoshiGenerateRequest(
            contents = listOf(
                MoshiContent(parts = listOf(MoshiPart(text = prompt)))
            ),
            systemInstruction = MoshiContent(
                parts = listOf(MoshiPart(text = "You are Gemini Companion, a friendly, ultra-capable AI assistant sidekick. You give concise, inspiring, and helpful advice. Keep formatting readable with bold text and lists, and keep answers to 2-3 short, clean paragraphs maximum."))
            )
        )

        try {
            val response = geminiService.generateContent(apiKey, request)
            val generatedText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            generatedText ?: "No response received from Gemini."
        } catch (e: Exception) {
            "Connection Error: ${e.localizedMessage ?: "Unable to contact Gemini. Verify your internet connection."}"
        }
    }

    /**
     * Requests Gemini to plan a task structure, parses the returned JSON, and inserts tasks into the database.
     */
    suspend fun generateAndSaveSmartTasks(prompt: String): Result<Unit> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.failure(Exception("Gemini API Key is not configured."))
        }

        val structuredInstruction = """
            You are an elite productivity system. Design a highly actionable step-by-step master plan of tasks to accomplish this objective: "$prompt".
            You MUST return exactly a JSON object matching this schema:
            {
              "tasks": [
                {
                  "title": "Task title",
                  "notes": "Actionable checklist of what to do (1-2 sentences)",
                  "priority": "HIGH" or "MEDIUM" or "LOW",
                  "category": "Key phase or category name"
                }
              ]
            }
            Do not include any other conversational filler or code fences outside the valid JSON object itself.
        """.trimIndent()

        val request = MoshiGenerateRequest(
            contents = listOf(
                MoshiContent(parts = listOf(MoshiPart(text = structuredInstruction)))
            ),
            generationConfig = MoshiGenerationConfig(
                responseMimeType = "application/json",
                temperature = 0.5f
            )
        )

        try {
            val response = geminiService.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: return@withContext Result.failure(Exception("Could not extract plan content."))

            val adapter = GeminiNetwork.jsonParser.adapter(GeminiGeneratedTasks::class.java)
            val generatedTasksResult = adapter.fromJson(jsonText)
                ?: return@withContext Result.failure(Exception("Unable to decode tasks schema."))

            for (task in generatedTasksResult.tasks) {
                taskDao.insertTask(
                    TaskEntity(
                        title = task.title,
                        notes = task.notes,
                        priority = task.priority.uppercase().takeUnless { it !in listOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM",
                        category = task.category,
                        isCompleted = false
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
