package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DifficultyLevel
import com.example.data.local.ExamAttemptEntity
import com.example.data.local.ExamEntity
import com.example.data.local.ExamWithQuestions
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionStyle
import com.example.data.pdf.ImportedPdfMetadata
import com.example.data.repository.ExamRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PdfImportUiState {
  data object Idle : PdfImportUiState
  data object Importing : PdfImportUiState
  data class Ready(val metadata: ImportedPdfMetadata) : PdfImportUiState
  data class Error(val message: String) : PdfImportUiState
}

sealed interface GenerationUiState {
  data object Idle : GenerationUiState
  data object Generating : GenerationUiState
  data class Success(val examId: Long, val noticeMessage: String) : GenerationUiState
  data class Error(val message: String) : GenerationUiState
}

class ExamLibraryViewModel(private val repository: ExamRepository) : ViewModel() {

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _difficultyFilter = MutableStateFlow<String?>(null)
  val difficultyFilter: StateFlow<String?> = _difficultyFilter.asStateFlow()

  private val _pdfImportState = MutableStateFlow<PdfImportUiState>(PdfImportUiState.Idle)
  val pdfImportState: StateFlow<PdfImportUiState> = _pdfImportState.asStateFlow()

  private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
  val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

  val allExams: StateFlow<List<ExamWithQuestions>> =
    repository
      .observeExams()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val filteredExams: StateFlow<List<ExamWithQuestions>> =
    combine(allExams, _searchQuery, _difficultyFilter) { exams, query, difficulty ->
        exams.filter { item ->
          val matchesQuery =
            query.isBlank() ||
              item.exam.title.contains(query, ignoreCase = true) ||
              item.exam.pdfFileName.contains(query, ignoreCase = true)
          val matchesDifficulty =
            difficulty == null || item.exam.difficulty.equals(difficulty, ignoreCase = true)
          matchesQuery && matchesDifficulty
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val attempts: StateFlow<List<ExamAttemptEntity>> =
    repository
      .observeAllAttempts()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  init {
    viewModelScope.launch { repository.ensureStarterSamplesIfEmpty() }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectDifficultyFilter(difficulty: String?) {
    _difficultyFilter.value = if (_difficultyFilter.value == difficulty) null else difficulty
  }

  fun observeExam(examId: Long): Flow<ExamWithQuestions?> = repository.observeExam(examId)

  fun observeAttempt(attemptId: Long): Flow<ExamAttemptEntity?> = repository.observeAttempt(attemptId)

  fun onPdfSelected(uri: Uri) {
    viewModelScope.launch {
      _pdfImportState.value = PdfImportUiState.Importing
      val result = repository.importPdf(uri)
      _pdfImportState.value =
        result.fold(
          onSuccess = { PdfImportUiState.Ready(it) },
          onFailure = {
            PdfImportUiState.Error(it.localizedMessage ?: "Could not read selected PDF file.")
          },
        )
    }
  }

  fun clearPdfSelection() {
    _pdfImportState.value = PdfImportUiState.Idle
    _generationState.value = GenerationUiState.Idle
  }

  fun generateExamFromPdf(
    examTitle: String,
    questionCount: Int,
    difficulty: DifficultyLevel,
    questionStyle: QuestionStyle,
    durationMinutes: Int,
  ) {
    val pdfState = _pdfImportState.value
    if (pdfState !is PdfImportUiState.Ready) {
      _generationState.value = GenerationUiState.Error("Please select a valid PDF file first.")
      return
    }
    viewModelScope.launch {
      _generationState.value = GenerationUiState.Generating
      val result =
        repository.generateAndSaveExam(
          pdfMetadata = pdfState.metadata,
          examTitle = examTitle,
          questionCount = questionCount,
          difficulty = difficulty,
          questionStyle = questionStyle,
          durationMinutes = durationMinutes,
        )
      _generationState.value =
        result.fold(
          onSuccess = { (examId, genResult) ->
            GenerationUiState.Success(examId = examId, noticeMessage = genResult.noticeMessage)
          },
          onFailure = {
            GenerationUiState.Error(it.localizedMessage ?: "Failed to generate exam questions.")
          },
        )
    }
  }

  fun resetGenerationState() {
    _generationState.value = GenerationUiState.Idle
  }

  fun deleteExam(exam: ExamEntity) {
    viewModelScope.launch { repository.deleteExam(exam) }
  }

  fun addCustomQuestion(
    examId: Long,
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    nextOrderIndex: Int,
  ) {
    viewModelScope.launch {
      repository.addCustomQuestion(
        examId = examId,
        prompt = prompt,
        options = options,
        correctIndex = correctIndex,
        explanation = explanation,
        nextOrderIndex = nextOrderIndex,
      )
    }
  }

  fun updateQuestion(question: QuestionEntity) {
    viewModelScope.launch { repository.updateQuestion(question) }
  }

  fun deleteQuestion(questionId: Long) {
    viewModelScope.launch { repository.deleteQuestion(questionId) }
  }
}
