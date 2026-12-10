package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExamWithQuestions
import com.example.data.repository.ExamRepository
import com.example.domain.scoring.ExamScoreResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExamSessionUiState(
  val isLoading: Boolean = true,
  val examWithQuestions: ExamWithQuestions? = null,
  val currentIndex: Int = 0,
  val selectedAnswers: Map<Long, Int> = emptyMap(),
  val flaggedQuestionIds: Set<Long> = emptySet(),
  val totalDurationSeconds: Long? = null,
  val remainingSeconds: Long? = null,
  val elapsedSeconds: Long = 0L,
  val isSubmitting: Boolean = false,
  val submittedScoreResult: ExamScoreResult? = null,
  val submittedAttemptId: Long? = null,
  val errorMessage: String? = null,
) {
  val totalQuestions: Int
    get() = examWithQuestions?.orderedQuestions?.size ?: 0

  val answeredCount: Int
    get() = selectedAnswers.size

  val currentQuestion
    get() = examWithQuestions?.orderedQuestions?.getOrNull(currentIndex)
}

class ExamSessionViewModel(private val repository: ExamRepository) : ViewModel() {

  private val _uiState = MutableStateFlow(ExamSessionUiState())
  val uiState: StateFlow<ExamSessionUiState> = _uiState.asStateFlow()

  private var timerJob: Job? = null
  private var loadedExamId: Long? = null

  fun loadExam(examId: Long, forceRestart: Boolean = false) {
    if (!forceRestart && loadedExamId == examId && _uiState.value.examWithQuestions != null) return
    loadedExamId = examId
    timerJob?.cancel()
    viewModelScope.launch {
      _uiState.value = ExamSessionUiState(isLoading = true)
      val exam = repository.observeExam(examId).firstOrNull()
      if (exam == null || exam.orderedQuestions.isEmpty()) {
        _uiState.value =
          ExamSessionUiState(
            isLoading = false,
            errorMessage = "This exam has no questions available.",
          )
        return@launch
      }
      val totalSeconds =
        if (exam.exam.durationMinutes > 0) exam.exam.durationMinutes * 60L else null
      _uiState.value =
        ExamSessionUiState(
          isLoading = false,
          examWithQuestions = exam,
          currentIndex = 0,
          totalDurationSeconds = totalSeconds,
          remainingSeconds = totalSeconds,
          elapsedSeconds = 0L,
        )
      startTimer()
    }
  }

  fun retakeExam() {
    val examId = loadedExamId ?: _uiState.value.examWithQuestions?.exam?.id ?: return
    loadExam(examId = examId, forceRestart = true)
  }

  private fun startTimer() {
    timerJob?.cancel()
    timerJob =
      viewModelScope.launch {
        while (true) {
          delay(1_000L)
          val snapshot = _uiState.value
          if (snapshot.isSubmitting || snapshot.submittedScoreResult != null) break
          val nextElapsed = snapshot.elapsedSeconds + 1L
          val nextRemaining = snapshot.remainingSeconds?.let { (it - 1L).coerceAtLeast(0L) }
          _uiState.update {
            it.copy(elapsedSeconds = nextElapsed, remainingSeconds = nextRemaining)
          }
          if (nextRemaining != null && nextRemaining <= 0L) {
            submitExam(autoSubmittedByTimer = true)
            break
          }
        }
      }
  }

  fun selectAnswer(questionId: Long, optionIndex: Int) {
    if (_uiState.value.submittedScoreResult != null) return
    _uiState.update { state ->
      state.copy(selectedAnswers = state.selectedAnswers + (questionId to optionIndex))
    }
  }

  fun clearAnswer(questionId: Long) {
    if (_uiState.value.submittedScoreResult != null) return
    _uiState.update { state ->
      state.copy(selectedAnswers = state.selectedAnswers - questionId)
    }
  }

  fun toggleFlag(questionId: Long) {
    if (_uiState.value.submittedScoreResult != null) return
    _uiState.update { state ->
      val updated =
        if (questionId in state.flaggedQuestionIds) {
          state.flaggedQuestionIds - questionId
        } else {
          state.flaggedQuestionIds + questionId
        }
      state.copy(flaggedQuestionIds = updated)
    }
  }

  fun goToQuestion(index: Int) {
    _uiState.update { state ->
      val maxIdx = (state.totalQuestions - 1).coerceAtLeast(0)
      state.copy(currentIndex = index.coerceIn(0, maxIdx))
    }
  }

  fun nextQuestion() {
    goToQuestion(_uiState.value.currentIndex + 1)
  }

  fun previousQuestion() {
    goToQuestion(_uiState.value.currentIndex - 1)
  }

  fun submitExam(autoSubmittedByTimer: Boolean = false) {
    val state = _uiState.value
    val exam = state.examWithQuestions ?: return
    if (state.isSubmitting || state.submittedScoreResult != null) return
    timerJob?.cancel()

    val scoreResult =
      repository.calculateImmediateScore(
        examWithQuestions = exam,
        selectedAnswers = state.selectedAnswers,
        elapsedSeconds = state.elapsedSeconds,
        autoSubmittedByTimer = autoSubmittedByTimer,
      )

    _uiState.update {
      it.copy(
        isSubmitting = false,
        submittedScoreResult = scoreResult,
      )
    }

    viewModelScope.launch {
      val attemptId = repository.saveScoreAttempt(scoreResult)
      _uiState.update { it.copy(submittedAttemptId = attemptId) }
    }
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
  }
}
