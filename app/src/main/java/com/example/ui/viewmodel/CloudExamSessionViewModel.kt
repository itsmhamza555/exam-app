package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CloudExam
import com.example.data.remote.CloudExamRepository
import com.example.data.remote.CloudQuestion
import com.example.domain.scoring.ExamScoreResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudExamSessionUiState(
  val isLoading: Boolean = true,
  val exam: CloudExam? = null,
  val questions: List<CloudQuestion> = emptyList(),
  val currentIndex: Int = 0,
  val selectedAnswers: Map<String, Int> = emptyMap(),
  val flaggedQuestionIds: Set<String> = emptySet(),
  val totalDurationSeconds: Long? = null,
  val remainingSeconds: Long? = null,
  val elapsedSeconds: Long = 0L,
  val isSubmitting: Boolean = false,
  val submittedScoreResult: ExamScoreResult? = null,
  val submissionSaveError: String? = null,
  val errorMessage: String? = null,
) {
  val totalQuestions: Int
    get() = questions.size

  val answeredCount: Int
    get() = selectedAnswers.size

  val currentQuestion: CloudQuestion?
    get() = questions.getOrNull(currentIndex)
}

class CloudExamSessionViewModel(
  private val repository: CloudExamRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CloudExamSessionUiState())
  val uiState: StateFlow<CloudExamSessionUiState> = _uiState.asStateFlow()

  private var timerJob: Job? = null
  private var loadedExamId: String? = null
  private var activeIsTeacher: Boolean = false
  private var activeStudentName: String = "Student"
  private var activeRollNumber: String = "N/A"

  fun loadExam(
    examId: String,
    isTeacher: Boolean,
    studentName: String,
    rollNumber: String,
    forceRestart: Boolean = false,
  ) {
    activeStudentName = studentName
    activeRollNumber = rollNumber
    if (!forceRestart && loadedExamId == examId && _uiState.value.exam != null) return
    loadedExamId = examId
    activeIsTeacher = isTeacher
    timerJob?.cancel()

    viewModelScope.launch {
      _uiState.value = CloudExamSessionUiState(isLoading = true)
      val exam =
        repository.getExamOnce(examId).getOrElse { err ->
          _uiState.value =
            CloudExamSessionUiState(
              isLoading = false,
              errorMessage = err.localizedMessage ?: "Failed to load exam.",
            )
          return@launch
        }
      if (exam == null) {
        _uiState.value =
          CloudExamSessionUiState(isLoading = false, errorMessage = "Exam not found.")
        return@launch
      }

      val questions =
        repository.getQuestionsOnce(examId, isTeacher).getOrElse { err ->
          _uiState.value =
            CloudExamSessionUiState(
              isLoading = false,
              errorMessage = err.localizedMessage ?: "Failed to load questions.",
            )
          return@launch
        }

      if (questions.isEmpty()) {
        _uiState.value =
          CloudExamSessionUiState(
            isLoading = false,
            errorMessage = "This exam has no questions yet.",
          )
        return@launch
      }

      val totalSeconds = if (exam.durationMinutes > 0L) exam.durationMinutes * 60L else null
      _uiState.value =
        CloudExamSessionUiState(
          isLoading = false,
          exam = exam,
          questions = questions,
          currentIndex = 0,
          totalDurationSeconds = totalSeconds,
          remainingSeconds = totalSeconds,
          elapsedSeconds = 0L,
        )
      startTimer()
    }
  }

  fun retakeExam() {
    val examId = loadedExamId ?: _uiState.value.exam?.id ?: return
    loadExam(
      examId = examId,
      isTeacher = activeIsTeacher,
      studentName = activeStudentName,
      rollNumber = activeRollNumber,
      forceRestart = true,
    )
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

  fun selectAnswer(questionId: String, optionIndex: Int) {
    if (_uiState.value.submittedScoreResult != null) return
    _uiState.update { state ->
      state.copy(selectedAnswers = state.selectedAnswers + (questionId to optionIndex))
    }
  }

  fun clearAnswer(questionId: String) {
    if (_uiState.value.submittedScoreResult != null) return
    _uiState.update { state ->
      state.copy(selectedAnswers = state.selectedAnswers - questionId)
    }
  }

  fun toggleFlag(questionId: String) {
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
    val exam = state.exam ?: return
    if (state.isSubmitting || state.submittedScoreResult != null) return
    timerJob?.cancel()

    val summary =
      repository.calculateImmediateScore(
        exam = exam,
        questions = state.questions,
        selectedAnswers = state.selectedAnswers,
        elapsedSeconds = state.elapsedSeconds,
        autoSubmittedByTimer = autoSubmittedByTimer,
      )

    _uiState.update {
      it.copy(
        isSubmitting = true,
        submittedScoreResult = summary.coreResult,
        submissionSaveError = null,
      )
    }

    viewModelScope.launch {
      val saveRes =
        repository.saveSubmission(
          summary = summary,
          studentName = activeStudentName,
          rollNumber = activeRollNumber,
        )
      _uiState.update {
        it.copy(
          isSubmitting = false,
          submissionSaveError =
            saveRes.exceptionOrNull()?.let { err ->
              "Score shown above, but cloud upload failed: ${err.localizedMessage}"
            },
        )
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    timerJob?.cancel()
  }
}
