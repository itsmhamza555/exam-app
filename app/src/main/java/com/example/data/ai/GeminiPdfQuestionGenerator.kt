package com.example.data.ai

import android.util.Log
import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiPdfGen"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_PDF_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

class GeminiPdfQuestionGenerator : AiQuestionGenerator {

  private val questionSchema =
    Schema.obj(
      properties =
        mapOf(
          "prompt" to Schema.string(description = "Clear, self-contained exam question grounded in the PDF"),
          "options" to
            Schema.array(
              items = Schema.string(),
              description = "2 options for True/False or 4 distinct options for Multiple Choice",
            ),
          "correctIndex" to
            Schema.integer(description = "Zero-based index of the single correct option"),
          "explanation" to
            Schema.string(description = "Brief explanation citing why the correct answer is right"),
        )
    )

  private val examSchema =
    Schema.obj(
      properties =
        mapOf(
          "questions" to
            Schema.array(
              items = questionSchema,
              description = "List of generated exam questions grounded strictly in the attached PDF",
            )
        )
    )

  private fun createConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = examSchema
    maxOutputTokens = 8192
    thinkingConfig = thinkingConfig { thinkingLevel = level }
  }

  private val primaryModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = createConfig(ThinkingLevel.LOW),
    )
  }

  private val fallbackModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = createConfig(ThinkingLevel.MINIMAL),
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  override suspend fun generateQuestionsFromPdf(
    request: QuestionGenerationRequest
  ): Result<GenerationResult> {
    return try {
      val pdfFile = File(request.pdfLocalPath)
      if (!pdfFile.exists() || pdfFile.length() <= 0L) {
        return Result.failure(IllegalArgumentException("Uploaded PDF file could not be read."))
      }
      if (pdfFile.length() > MAX_INLINE_PDF_BYTES) {
        return Result.failure(
          IllegalArgumentException("PDF exceeds the 18 MB limit for AI analysis. Please select a smaller PDF.")
        )
      }

      val pdfBytes = withContext(Dispatchers.IO) { pdfFile.readBytes() }

      val styleInstruction =
        when (request.questionStyle) {
          QuestionStyle.MULTIPLE_CHOICE ->
            "Every question must be Multiple Choice with exactly 4 distinct answer options."
          QuestionStyle.TRUE_FALSE ->
            "Every question must be True / False with exactly 2 options: [\"True\", \"False\"]."
          QuestionStyle.MIXED ->
            "Include a balanced mix of Multiple Choice (4 options) and True / False ([\"True\", \"False\"]) questions."
        }

      val difficultyInstruction =
        when (request.difficulty) {
          DifficultyLevel.EASY -> "Focus on foundational definitions, key facts, and direct recall."
          DifficultyLevel.MEDIUM ->
            "Focus on conceptual comprehension, comparisons, and applied understanding."
          DifficultyLevel.HARD ->
            "Focus on multi-step reasoning, edge cases, analysis, and synthesis of PDF material."
        }

      val promptContent: Content = content {
        inlineData(pdfBytes, "application/pdf")
        text(
          """
          You are an expert educator creating an online exam titled "${request.examTitle}" directly from the attached PDF document ("${request.pdfFileName}", ${request.pdfPageCount} pages).

          Generate exactly ${request.questionCount} high-quality exam questions strictly grounded in the concepts, facts, formulas, or arguments present in the attached PDF.
          - Difficulty: ${request.difficulty.label}. $difficultyInstruction
          - Format: $styleInstruction
          - Ensure correctIndex is a valid 0-based index into options and there is only one unambiguously correct answer per question.
          - Provide a clear, concise explanation for each answer referencing the PDF material.
          """.trimIndent()
        )
      }

      val jsonString = runWithFallback { model ->
        val buffer = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            buffer.append(delta)
          }
        }
        buffer.toString()
      }

      if (jsonString.isBlank()) {
        return Result.failure(IllegalStateException("Gemini returned an empty response."))
      }

      val root = JSONObject(jsonString)
      val arr = root.getJSONArray("questions")
      val parsed =
        List(arr.length()) { index ->
          val item = arr.getJSONObject(index)
          val optionsJson = item.getJSONArray("options")
          val options =
            List(optionsJson.length()) { optIdx -> optionsJson.getString(optIdx).trim() }
              .filter { it.isNotEmpty() }
          val finalOptions = if (options.size >= 2) options else listOf("True", "False")
          val correctIdx = item.optInt("correctIndex", 0).coerceIn(0, finalOptions.lastIndex)
          GeneratedQuestion(
            prompt = item.getString("prompt").trim(),
            options = finalOptions,
            correctIndex = correctIdx,
            explanation = item.optString("explanation", "").trim(),
            isSamplePlaceholder = false,
          )
        }

      if (parsed.isEmpty()) {
        return Result.failure(IllegalStateException("No questions could be generated from this PDF."))
      }

      Result.success(
        GenerationResult(
          questions = parsed,
          isPlaceholderMode = false,
          noticeMessage = "",
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "PDF question generation timed out after fallback", e)
      Result.failure(Exception("Question generation timed out. Please try fewer questions or a smaller PDF."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Failed to generate questions from PDF via Firebase AI Logic", e)
      Result.failure(e)
    }
  }
}
