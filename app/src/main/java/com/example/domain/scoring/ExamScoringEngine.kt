package com.example.domain.scoring

import com.example.data.local.AttemptAnswerRecord
import com.example.data.local.QuestionEntity

data class ExamScoreResult(
  val examId: Long,
  val examTitle: String,
  val pdfFileName: String,
  val correctCount: Int,
  val incorrectCount: Int,
  val unansweredCount: Int,
  val totalQuestions: Int,
  val percentage: Int,
  val gradeLetter: String,
  val passed: Boolean,
  val performanceSummary: String,
  val elapsedSeconds: Long,
  val autoSubmittedByTimer: Boolean,
  val isSampleGenerated: Boolean,
  val questionResults: List<AttemptAnswerRecord>,
)

object ExamScoringEngine {

  const val DEFAULT_PASS_THRESHOLD_PERCENT = 70

  fun calculateScore(
    examId: Long,
    examTitle: String,
    pdfFileName: String,
    questions: List<QuestionEntity>,
    selectedAnswers: Map<Long, Int>,
    elapsedSeconds: Long,
    autoSubmittedByTimer: Boolean = false,
    isSampleGenerated: Boolean = true,
    passThresholdPercent: Int = DEFAULT_PASS_THRESHOLD_PERCENT,
  ): ExamScoreResult {
    var correctCount = 0
    var incorrectCount = 0
    var unansweredCount = 0

    val records =
      questions.map { question ->
        val rawSelected = selectedAnswers[question.id]
        val validSelected =
          if (rawSelected != null && rawSelected in question.options.indices) rawSelected else null

        when {
          validSelected == null -> unansweredCount++
          validSelected == question.correctIndex -> correctCount++
          else -> incorrectCount++
        }

        AttemptAnswerRecord(
          questionId = question.id,
          questionPrompt = question.prompt,
          options = question.options,
          selectedIndex = validSelected,
          correctIndex = question.correctIndex,
          explanation = question.explanation,
          isSamplePlaceholder = question.isSamplePlaceholder,
        )
      }

    val total = questions.size
    val percentage = if (total > 0) (correctCount * 100) / total else 0
    val passed = total > 0 && percentage >= passThresholdPercent
    val gradeLetter =
      when {
        percentage >= 90 -> "A"
        percentage >= 80 -> "B"
        percentage >= 70 -> "C"
        percentage >= 60 -> "D"
        else -> "F"
      }
    val summary =
      when {
        total == 0 -> "No questions were graded."
        percentage >= 90 -> "Outstanding mastery across this material."
        percentage >= 70 -> "Solid pass — review any missed explanations below."
        percentage >= 50 -> "Good start — revisit the highlighted concepts and try again."
        else -> "Keep practicing — focus on the explanations for each question."
      }

    return ExamScoreResult(
      examId = examId,
      examTitle = examTitle,
      pdfFileName = pdfFileName,
      correctCount = correctCount,
      incorrectCount = incorrectCount,
      unansweredCount = unansweredCount,
      totalQuestions = total,
      percentage = percentage,
      gradeLetter = gradeLetter,
      passed = passed,
      performanceSummary = summary,
      elapsedSeconds = elapsedSeconds.coerceAtLeast(0L),
      autoSubmittedByTimer = autoSubmittedByTimer,
      isSampleGenerated = isSampleGenerated,
      questionResults = records,
    )
  }
}
