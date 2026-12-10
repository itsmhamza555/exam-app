package com.example

import com.example.data.local.QuestionEntity
import com.example.domain.scoring.ExamScoringEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamScoringEngineTest {

  private fun sampleQuestions(): List<QuestionEntity> =
    listOf(
      QuestionEntity(
        id = 1L,
        examId = 10L,
        orderIndex = 0,
        prompt = "Q1",
        options = listOf("A", "B", "C", "D"),
        correctIndex = 1,
        explanation = "B is correct",
      ),
      QuestionEntity(
        id = 2L,
        examId = 10L,
        orderIndex = 1,
        prompt = "Q2",
        options = listOf("True", "False"),
        correctIndex = 0,
        explanation = "True is correct",
      ),
      QuestionEntity(
        id = 3L,
        examId = 10L,
        orderIndex = 2,
        prompt = "Q3",
        options = listOf("X", "Y", "Z"),
        correctIndex = 2,
        explanation = "Z is correct",
      ),
      QuestionEntity(
        id = 4L,
        examId = 10L,
        orderIndex = 3,
        prompt = "Q4",
        options = listOf("1", "2", "3", "4"),
        correctIndex = 0,
        explanation = "1 is correct",
      ),
    )

  @Test
  fun `calculateScore computes perfect score and Grade A`() {
    val result =
      ExamScoringEngine.calculateScore(
        examId = 10L,
        examTitle = "Midterm",
        pdfFileName = "notes.pdf",
        questions = sampleQuestions(),
        selectedAnswers = mapOf(1L to 1, 2L to 0, 3L to 2, 4L to 0),
        elapsedSeconds = 95L,
      )

    assertEquals(4, result.correctCount)
    assertEquals(0, result.incorrectCount)
    assertEquals(0, result.unansweredCount)
    assertEquals(100, result.percentage)
    assertEquals("A", result.gradeLetter)
    assertTrue(result.passed)
    assertFalse(result.autoSubmittedByTimer)
    assertEquals(95L, result.elapsedSeconds)
  }

  @Test
  fun `calculateScore handles incorrect, unanswered, and out-of-range selections`() {
    val result =
      ExamScoringEngine.calculateScore(
        examId = 10L,
        examTitle = "Quiz",
        pdfFileName = "notes.pdf",
        questions = sampleQuestions(),
        selectedAnswers = mapOf(1L to 1, 2L to 1, 3L to 99),
        elapsedSeconds = 60L,
        autoSubmittedByTimer = true,
      )

    assertEquals(1, result.correctCount)
    assertEquals(1, result.incorrectCount)
    assertEquals(2, result.unansweredCount)
    assertEquals(25, result.percentage)
    assertEquals("F", result.gradeLetter)
    assertFalse(result.passed)
    assertTrue(result.autoSubmittedByTimer)
    assertNull(result.questionResults[2].selectedIndex)
    assertNull(result.questionResults[3].selectedIndex)
  }

  @Test
  fun `calculateScore handles empty question list safely`() {
    val result =
      ExamScoringEngine.calculateScore(
        examId = 10L,
        examTitle = "Empty",
        pdfFileName = "empty.pdf",
        questions = emptyList(),
        selectedAnswers = emptyMap(),
        elapsedSeconds = -5L,
      )

    assertEquals(0, result.totalQuestions)
    assertEquals(0, result.percentage)
    assertFalse(result.passed)
    assertEquals(0L, result.elapsedSeconds)
  }
}
