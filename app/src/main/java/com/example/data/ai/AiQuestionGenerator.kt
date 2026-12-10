package com.example.data.ai

import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle

data class QuestionGenerationRequest(
  val pdfFileName: String,
  val pdfLocalPath: String,
  val pdfPageCount: Int,
  val pdfSizeBytes: Long,
  val examTitle: String,
  val questionCount: Int,
  val difficulty: DifficultyLevel,
  val questionStyle: QuestionStyle,
)

data class GeneratedQuestion(
  val prompt: String,
  val options: List<String>,
  val correctIndex: Int,
  val explanation: String,
  val isSamplePlaceholder: Boolean,
)

data class GenerationResult(
  val questions: List<GeneratedQuestion>,
  val isPlaceholderMode: Boolean,
  val noticeMessage: String,
)

interface AiQuestionGenerator {
  suspend fun generateQuestionsFromPdf(request: QuestionGenerationRequest): Result<GenerationResult>
}
