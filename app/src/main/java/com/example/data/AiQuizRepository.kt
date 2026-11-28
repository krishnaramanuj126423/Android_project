package com.example.data

import android.util.Log
import com.example.domain.model.Question
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class AiQuizGenerationResult(
    val questions: List<Question>,
    val backupQuestions: List<Question>,
    val isFallbackUsed: Boolean = false
)

class AiQuizRepository {

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "Clear multiple-choice question text"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 concise answer options"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string(description = "Brief 1 sentence explanation of why the correct option is right"),
                        "topic" to Schema.string(description = "Short 1-3 word topic label")
                    )
                ),
                description = "Main quiz questions list"
            ),
            "backupQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "Backup multiple-choice question for Change Question lifeline"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 concise answer options"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string(description = "Brief 1 sentence explanation"),
                        "topic" to Schema.string(description = "Short topic label")
                    )
                ),
                description = "3 backup questions for Change Question lifelines"
            )
        )
    )

    private val datasetOptionsSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "0-based index matching the input question"),
                        "distractors" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 3 plausible, strictly incorrect answer options matching the format and category of the correct answer"
                        ),
                        "explanation" to Schema.string(description = "Brief 1 sentence explanation of why the correct answer is right"),
                        "topic" to Schema.string(description = "Short 1-3 word topic label")
                    )
                ),
                description = "Generated distractor options for each dataset question"
            )
        )
    )

    private val primaryQuizModel by lazy { buildQuizModel("gemini-3.8-flash") }
    private val secondaryQuizModel by lazy { buildQuizModel("gemini-3.5-flash-lite") }

    private val primaryDatasetModel by lazy { buildDatasetModel("gemini-3.8-flash") }
    private val secondaryDatasetModel by lazy { buildDatasetModel("gemini-3.5-flash-lite") }

    private val primarySummaryModel by lazy { buildSummaryModel("gemini-3.8-flash") }
    private val secondarySummaryModel by lazy { buildSummaryModel("gemini-3.5-flash-lite") }

    private fun buildQuizModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                temperature = 0.6f
                maxOutputTokens = 8192
            }
        )

    private fun buildDatasetModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = datasetOptionsSchema
                temperature = 0.5f
                maxOutputTokens = 8192
            }
        )

    private fun buildSummaryModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.5f
                maxOutputTokens = 512
            }
        )

    suspend fun generateQuizQuestions(
        topics: List<String>,
        pdfText: String?,
        questionCount: Int,
        backupCount: Int = 3,
        fileBytes: ByteArray? = null,
        fileMimeType: String? = null
    ): Result<AiQuizGenerationResult> {
        val clampedCount = questionCount.coerceIn(1, 20)
        val clampedBackups = backupCount.coerceIn(2, 5)
        val hasDocument = !pdfText.isNullOrBlank() || (fileBytes != null && !fileMimeType.isNullOrBlank())
        val topicLabel = topics.ifEmpty { listOf("General Knowledge") }.joinToString(", ")

        val prompt = buildString {
            appendLine("You are an expert quiz master creating a fast-paced trivia challenge.")
            appendLine("Generate $clampedCount distinct main multiple-choice questions AND $clampedBackups extra backup questions.")
            appendLine("Strict rules for EVERY question:")
            appendLine("- 'prompt': concise question solvable in 10 seconds (under 140 chars).")
            appendLine("- 'options': EXACTLY 4 distinct, concise answer choices.")
            appendLine("- 'correctIndex': integer 0, 1, 2, or 3.")
            appendLine("- 'explanation': crisp 1 sentence explanation.")
            appendLine("- 'topic': 1-3 word topic tag.")
            if (hasDocument) {
                appendLine()
                appendLine("Base ALL questions directly on the uploaded file content provided.")
                if (!pdfText.isNullOrBlank()) {
                    appendLine("--- UPLOADED FILE CONTENT START ---")
                    appendLine(pdfText.take(10_000))
                    appendLine("--- UPLOADED FILE CONTENT END ---")
                }
                if (topics.isNotEmpty()) {
                    appendLine("If relevant, highlight these user tags: $topicLabel.")
                }
            } else {
                appendLine("Cover these topics evenly: $topicLabel.")
            }
        }

        val inputContent = content {
            if (fileBytes != null && !fileMimeType.isNullOrBlank()) {
                inlineData(fileBytes, fileMimeType)
            }
            text(prompt)
        }

        val models = listOf("gemini-3.8-flash" to primaryQuizModel, "gemini-3.5-flash-lite" to secondaryQuizModel)
        var lastError: Exception? = null

        for ((name, model) in models) {
            try {
                val response = withTimeout(60_000L) {
                    model.generateContent(inputContent)
                }
                val rawText = response.text
                if (rawText.isNullOrBlank()) {
                    throw IllegalStateException("AI model ($name) returned an empty response.")
                }
                val parsed = parseQuizJson(rawText, topics, clampedCount)
                return Result.success(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini quiz generation timed out on $name", e)
                lastError = IllegalStateException("AI generation timed out. Check your connection or try fewer questions.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini quiz generation failed on $name: ${e.message}", e)
                lastError = IllegalStateException(e.localizedMessage ?: "Gemini AI failed ($name).")
            }
        }

        return Result.failure(lastError ?: IllegalStateException("Failed to generate quiz with Gemini AI."))
    }

    private fun parseQuizJson(
        rawText: String,
        topics: List<String>,
        targetCount: Int
    ): AiQuizGenerationResult {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val root = JSONObject(cleaned)
        val mainArray = root.optJSONArray("questions") ?: JSONArray()
        val parsedMain = mutableListOf<Question>()

        for (i in 0 until mainArray.length()) {
            val obj = mainArray.optJSONObject(i) ?: continue
            val promptText = obj.optString("prompt", "").trim()
            if (promptText.isBlank()) continue
            val optsJson = obj.optJSONArray("options") ?: continue
            val opts = (0 until optsJson.length()).map { optsJson.optString(it, "").trim() }
                .filter { it.isNotBlank() }
                .let { list ->
                    when {
                        list.size >= 4 -> list.take(4)
                        else -> list + List(4 - list.size) { "Option ${it + 1}" }
                    }
                }
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, 3).toLong()
            parsedMain.add(
                Question(
                    questionIndex = parsedMain.size.toLong(),
                    prompt = promptText.take(260),
                    options = opts,
                    correctIndex = correctIdx,
                    explanation = obj.optString("explanation", "Correct answer verified by AI.")
                        .ifBlank { "Correct answer verified by AI." }
                        .take(300),
                    topic = obj.optString("topic", topics.firstOrNull() ?: "General")
                        .ifBlank { topics.firstOrNull() ?: "General" }
                        .take(40)
                )
            )
        }

        if (parsedMain.isEmpty()) {
            throw IllegalStateException("AI returned zero usable questions.")
        }

        val finalMain = if (parsedMain.size >= targetCount) {
            parsedMain.take(targetCount)
        } else {
            val fill = FallbackQuestionBank.generateQuiz(topics, targetCount - parsedMain.size).first
            (parsedMain + fill).mapIndexed { idx, q -> q.copy(questionIndex = idx.toLong()) }
        }

        val backupArray = root.optJSONArray("backupQuestions")
        val parsedBackups = mutableListOf<Question>()
        if (backupArray != null) {
            for (i in 0 until backupArray.length()) {
                val obj = backupArray.optJSONObject(i) ?: continue
                val promptText = obj.optString("prompt", "").trim()
                if (promptText.isBlank()) continue
                val optsJson = obj.optJSONArray("options") ?: continue
                val opts = (0 until optsJson.length()).map { optsJson.optString(it, "").trim() }
                    .filter { it.isNotBlank() }
                    .let { list ->
                        when {
                            list.size >= 4 -> list.take(4)
                            else -> list + List(4 - list.size) { "Option ${it + 1}" }
                        }
                    }
                val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, 3).toLong()
                parsedBackups.add(
                    Question(
                        questionIndex = parsedBackups.size.toLong(),
                        prompt = promptText.take(260),
                        options = opts,
                        correctIndex = correctIdx,
                        explanation = obj.optString("explanation", "Correct answer verified by AI.")
                            .ifBlank { "Correct answer verified by AI." }
                            .take(300),
                        topic = obj.optString("topic", topics.firstOrNull() ?: "General")
                            .ifBlank { topics.firstOrNull() ?: "General" }
                            .take(40)
                    )
                )
            }
        }

        val finalBackups = if (parsedBackups.isNotEmpty()) {
            parsedBackups.take(5)
        } else {
            FallbackQuestionBank.generateQuiz(topics, 5).second
        }

        return AiQuizGenerationResult(
            questions = finalMain,
            backupQuestions = finalBackups,
            isFallbackUsed = false
        )
    }

    suspend fun generateOptionsForDatasetEntries(
        seeds: List<DatasetQuestionSeed>,
        mainCount: Int
    ): Result<AiQuizGenerationResult> {
        if (seeds.isEmpty()) {
            return Result.failure(IllegalStateException("No dataset questions available."))
        }
        val targetMain = mainCount.coerceIn(1, seeds.size)

        val prompt = buildString {
            appendLine("You are an expert quiz writer.")
            appendLine("Each numbered entry below has a verified Question and its single Correct Answer.")
            appendLine("For EVERY index from 0 to ${seeds.lastIndex}, generate EXACTLY 3 plausible, distinct, strictly INCORRECT distractor options related to the question and matching the style/type/format of the correct answer.")
            appendLine("Never repeat the correct answer or include duplicate distractors.")
            appendLine("Also provide a brief 1-sentence 'explanation' and a 1-3 word 'topic' tag.")
            appendLine()
            seeds.forEachIndexed { idx, seed ->
                appendLine("$idx. Question: ${seed.question} | Correct Answer: ${seed.correctAnswer}")
            }
        }

        val models = listOf("gemini-3.8-flash" to primaryDatasetModel, "gemini-3.5-flash-lite" to secondaryDatasetModel)
        var lastError: Exception? = null

        for ((name, model) in models) {
            try {
                val response = withTimeout(60_000L) {
                    model.generateContent(prompt)
                }
                val rawText = response.text
                if (rawText.isNullOrBlank()) {
                    throw IllegalStateException("AI model ($name) returned an empty response.")
                }
                val parsed = parseDatasetOptionsJson(rawText, seeds, targetMain)
                return Result.success(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini dataset distractor generation timed out on $name", e)
                lastError = IllegalStateException("AI option generation timed out. Check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini dataset distractor generation failed on $name: ${e.message}", e)
                lastError = IllegalStateException(e.localizedMessage ?: "Gemini AI failed ($name).")
            }
        }

        return Result.failure(lastError ?: IllegalStateException("Failed to generate options for dataset questions."))
    }

    private fun parseDatasetOptionsJson(
        rawText: String,
        seeds: List<DatasetQuestionSeed>,
        mainCount: Int
    ): AiQuizGenerationResult {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val root = JSONObject(cleaned)
        val itemsArray = root.optJSONArray("items") ?: JSONArray()
        if (itemsArray.length() == 0) {
            throw IllegalStateException("AI returned zero distractor sets for the dataset.")
        }

        val itemByIndex = mutableMapOf<Int, JSONObject>()
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            val idx = if (obj.has("index")) obj.optInt("index", i) else i
            itemByIndex[idx] = obj
        }

        val fallbackDistractorPool = seeds.map { it.correctAnswer }.distinct()
        val builtQuestions = seeds.mapIndexed { idx, seed ->
            val obj = itemByIndex[idx] ?: itemsArray.optJSONObject(idx)
            val distractorsJson = obj?.optJSONArray("distractors")
            val aiDistractors = mutableListOf<String>()
            if (distractorsJson != null) {
                for (j in 0 until distractorsJson.length()) {
                    val opt = distractorsJson.optString(j, "").trim()
                    if (opt.isNotBlank() &&
                        !opt.equals(seed.correctAnswer, ignoreCase = true) &&
                        aiDistractors.none { it.equals(opt, ignoreCase = true) }
                    ) {
                        aiDistractors.add(opt)
                    }
                }
            }

            if (aiDistractors.size < 3) {
                val extra = fallbackDistractorPool
                    .filter { cand ->
                        !cand.equals(seed.correctAnswer, ignoreCase = true) &&
                            aiDistractors.none { it.equals(cand, ignoreCase = true) }
                    }
                    .shuffled()
                aiDistractors.addAll(extra.take(3 - aiDistractors.size))
            }

            val options = (aiDistractors.take(3) + seed.correctAnswer).shuffled()
            val correctIdx = options.indexOf(seed.correctAnswer).coerceIn(0, 3).toLong()
            val explanation = obj?.optString("explanation", "")?.trim().orEmpty()
                .ifBlank { "The correct answer is ${seed.correctAnswer}." }
                .take(300)
            val topic = obj?.optString("topic", "")?.trim().orEmpty()
                .ifBlank { seed.category }
                .take(40)

            Question(
                questionIndex = idx.toLong(),
                prompt = seed.question.take(260),
                options = options,
                correctIndex = correctIdx,
                explanation = explanation,
                topic = topic
            )
        }

        val mainQuestions = builtQuestions.take(mainCount).mapIndexed { idx, q ->
            q.copy(questionIndex = idx.toLong())
        }
        val backupQuestions = builtQuestions.drop(mainCount).take(5).mapIndexed { idx, q ->
            q.copy(questionIndex = idx.toLong())
        }.ifEmpty {
            FallbackQuestionBank.generateQuiz(emptyList(), 5).second
        }

        return AiQuizGenerationResult(
            questions = mainQuestions,
            backupQuestions = backupQuestions,
            isFallbackUsed = false
        )
    }

    suspend fun generatePostMatchAnalysis(
        questions: List<Question>,
        playerAnswers: List<Int>,
        score: Long,
        totalResponseTimeMs: Long
    ): Result<String> {
        if (questions.isEmpty()) {
            return Result.failure(IllegalStateException("No completed questions to summarize."))
        }

        var correctCount = 0
        val strongTopics = mutableListOf<String>()
        val missedDetails = mutableListOf<String>()

        questions.forEachIndexed { idx, q ->
            val picked = playerAnswers.getOrNull(idx) ?: -1
            if (picked.toLong() == q.correctIndex) {
                correctCount++
                strongTopics.add(q.topic)
            } else {
                val pickedLabel = if (picked in 0..3) q.options[picked] else "Timed out"
                val correctLabel = q.options[q.correctIndex.toInt().coerceIn(0, 3)]
                missedDetails.add("- [${q.topic}] ${q.prompt} (Picked: $pickedLabel | Correct: $correctLabel)")
            }
        }

        val accuracyPct = ((correctCount * 100.0) / questions.size).toInt()
        val avgSec = if (questions.isNotEmpty()) (totalResponseTimeMs / 1000.0) / questions.size else 0.0

        val prompt = buildString {
            appendLine("Write a crisp, personalized 3-sentence post-exam summary for a quiz player.")
            appendLine("Do NOT use markdown bullets or headings — just clean plain prose.")
            appendLine("Exam metrics: Score=$score pts, Correct=$correctCount/${questions.size} ($accuracyPct%), Avg response=${String.format("%.1f", avgSec)}s/question.")
            if (strongTopics.isNotEmpty()) {
                appendLine("Strongest topics: ${strongTopics.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).joinToString { it.key }}.")
            }
            if (missedDetails.isEmpty()) {
                appendLine("Result: Perfect 100% score! Highlight their accuracy, speed, and suggest trying Sudden Death or a harder topic.")
            } else {
                appendLine("Missed or timed-out questions:")
                missedDetails.take(10).forEach { appendLine(it) }
                appendLine("Sentence 1: summarize overall exam result and strengths.")
                appendLine("Sentence 2: pinpoint exact weak-spot concepts from the missed questions.")
                appendLine("Sentence 3: give one concrete study action before their next round.")
            }
        }

        val models = listOf("gemini-3.8-flash" to primarySummaryModel, "gemini-3.5-flash-lite" to secondarySummaryModel)
        var lastError: Exception? = null

        for ((name, model) in models) {
            try {
                val response = withTimeout(45_000L) {
                    model.generateContent(prompt)
                }
                val summary = response.text?.trim().orEmpty()
                if (summary.isNotBlank()) {
                    return Result.success(summary)
                }
                lastError = IllegalStateException("AI summary ($name) returned empty text.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI post-match summary timed out on $name", e)
                lastError = IllegalStateException("AI exam summary timed out. Tap Retry to regenerate.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI post-match summary failed on $name: ${e.message}", e)
                lastError = IllegalStateException(e.localizedMessage ?: "Unable to generate AI exam summary.")
            }
        }

        return Result.failure(lastError ?: IllegalStateException("Failed to generate AI exam summary."))
    }

    private companion object {
        const val TAG = "AiQuizRepository"
    }
}
