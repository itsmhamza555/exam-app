package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiQuestionGenerator
import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle
import com.example.data.pdf.ImportedPdfMetadata
import com.example.data.pdf.PdfDocumentProcessor
import com.example.data.remote.CloudExam
import com.example.data.remote.CloudExamRepository
import com.example.data.remote.CloudQuestion
import com.example.data.remote.CloudSubmission
import com.example.data.remote.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>

  data class Success<T>(val data: T) : CloudUiState<T>

  data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface CloudPdfImportState {
  data object Idle : CloudPdfImportState

  data object Importing : CloudPdfImportState

  data class Ready(val metadata: ImportedPdfMetadata) : CloudPdfImportState

  data class Error(val message: String) : CloudPdfImportState
}

sealed interface CloudGenerationState {
  data object Idle : CloudGenerationState

  data object Generating : CloudGenerationState

  data class Success(val examId: String) : CloudGenerationState

  data class Error(val message: String) : CloudGenerationState
}

class CloudPortalViewModel(
  private val repository: CloudExamRepository,
  private val pdfProcessor: PdfDocumentProcessor,
  private val aiGenerator: AiQuestionGenerator,
  val currentUserId: String,
  val userEmail: String,
  val isEmailVerified: Boolean,
  val initialDisplayName: String,
) : ViewModel() {

  private val _isTeacherAccount = MutableStateFlow(false)
  val isTeacherAccount: StateFlow<Boolean> = _isTeacherAccount.asStateFlow()

  private val _roleResolved = MutableStateFlow(false)
  val roleResolved: StateFlow<Boolean> = _roleResolved.asStateFlow()

  private val _previewAsStudent = MutableStateFlow(false)
  val previewAsStudent: StateFlow<Boolean> = _previewAsStudent.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _difficultyFilter = MutableStateFlow<String?>(null)
  val difficultyFilter: StateFlow<String?> = _difficultyFilter.asStateFlow()

  private val _pdfImportState = MutableStateFlow<CloudPdfImportState>(CloudPdfImportState.Idle)
  val pdfImportState: StateFlow<CloudPdfImportState> = _pdfImportState.asStateFlow()

  private val _generationState = MutableStateFlow<CloudGenerationState>(CloudGenerationState.Idle)
  val generationState: StateFlow<CloudGenerationState> = _generationState.asStateFlow()

  private val _actionError = MutableStateFlow<String?>(null)
  val actionError: StateFlow<String?> = _actionError.asStateFlow()

  val userProfileState: StateFlow<CloudUiState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .map<UserProfile?, CloudUiState<UserProfile?>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CloudUiState.Loading,
      )

  val examsState: StateFlow<CloudUiState<List<CloudExam>>> =
    combine(roleResolved, isTeacherAccount) { resolved, isTeacher -> resolved to isTeacher }
      .let { trigger ->
        kotlinx.coroutines.flow.flow {
          trigger.collect { (resolved, isTeacher) ->
            if (!resolved) {
              emit(CloudUiState.Loading)
            } else {
              repository
                .observeExams(isTeacher)
                .map<List<CloudExam>, CloudUiState<List<CloudExam>>> { CloudUiState.Success(it) }
                .catch { error ->
                  val firestoreError =
                    generateSequence(error) { it.cause }
                      .filterIsInstance<FirebaseFirestoreException>()
                      .firstOrNull()
                  if (firestoreError == null && error is CancellationException) throw error
                  val rootError = firestoreError ?: error
                  Log.w(TAG, "Error observing exams", rootError)
                  emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load exams"))
                }
                .collect { emit(it) }
            }
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CloudUiState.Loading,
      )

  val submissionsState: StateFlow<CloudUiState<List<CloudSubmission>>> =
    combine(roleResolved, isTeacherAccount) { resolved, isTeacher -> resolved to isTeacher }
      .let { trigger ->
        kotlinx.coroutines.flow.flow {
          trigger.collect { (resolved, isTeacher) ->
            if (!resolved) {
              emit(CloudUiState.Loading)
            } else {
              repository
                .observeSubmissions(isTeacher)
                .map<List<CloudSubmission>, CloudUiState<List<CloudSubmission>>> {
                  CloudUiState.Success(it)
                }
                .catch { error ->
                  val firestoreError =
                    generateSequence(error) { it.cause }
                      .filterIsInstance<FirebaseFirestoreException>()
                      .firstOrNull()
                  if (firestoreError == null && error is CancellationException) throw error
                  val rootError = firestoreError ?: error
                  Log.w(TAG, "Error observing submissions", rootError)
                  emit(
                    CloudUiState.Error(
                      rootError.localizedMessage ?: "Failed to load exam submissions"
                    )
                  )
                }
                .collect { emit(it) }
            }
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CloudUiState.Loading,
      )

  init {
    viewModelScope.launch {
      val isTeacher = repository.checkIsTeacher(currentUserId, userEmail, isEmailVerified)
      _isTeacherAccount.value = isTeacher
      _roleResolved.value = true
    }
  }

  fun togglePreviewAsStudent() {
    if (_isTeacherAccount.value) {
      _previewAsStudent.value = !_previewAsStudent.value
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectDifficultyFilter(difficulty: String?) {
    _difficultyFilter.value = if (_difficultyFilter.value == difficulty) null else difficulty
  }

  fun clearActionError() {
    _actionError.value = null
  }

  fun saveProfile(fullName: String, rollNumber: String, onSaved: () -> Unit = {}) {
    viewModelScope.launch {
      val res =
        repository.saveUserProfile(
          fullName = fullName,
          rollNumber = rollNumber,
          isTeacher = _isTeacherAccount.value,
        )
      res.fold(
        onSuccess = { onSaved() },
        onFailure = { _actionError.value = it.localizedMessage ?: "Failed to save profile" },
      )
    }
  }

  fun observeExam(examId: String): Flow<CloudExam?> = repository.observeExam(examId)

  fun observeQuestions(examId: String): Flow<CloudUiState<List<CloudQuestion>>> =
    repository
      .observeQuestions(examId, _isTeacherAccount.value)
      .map<List<CloudQuestion>, CloudUiState<List<CloudQuestion>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        emit(CloudUiState.Error(rootError.localizedMessage ?: "Failed to load questions"))
      }

  fun observeSubmission(submissionId: String): Flow<CloudSubmission?> =
    repository.observeSubmission(submissionId)

  fun onPdfSelected(uri: Uri) {
    if (!_isTeacherAccount.value) return
    viewModelScope.launch {
      _pdfImportState.value = CloudPdfImportState.Importing
      val res = pdfProcessor.importPdf(uri)
      _pdfImportState.value =
        res.fold(
          onSuccess = { CloudPdfImportState.Ready(it) },
          onFailure = {
            CloudPdfImportState.Error(it.localizedMessage ?: "Could not read selected PDF.")
          },
        )
    }
  }

  fun clearPdfSelection() {
    _pdfImportState.value = CloudPdfImportState.Idle
    _generationState.value = CloudGenerationState.Idle
  }

  fun generateAndPublishExam(
    examTitle: String,
    questionCount: Int,
    difficulty: DifficultyLevel,
    questionStyle: QuestionStyle,
    durationMinutes: Int,
  ) {
    if (!_isTeacherAccount.value) {
      _generationState.value =
        CloudGenerationState.Error("Only the teacher account can upload PDFs and create exams.")
      return
    }
    val pdfState = _pdfImportState.value
    if (pdfState !is CloudPdfImportState.Ready) {
      _generationState.value = CloudGenerationState.Error("Please select a valid PDF file first.")
      return
    }
    viewModelScope.launch {
      _generationState.value = CloudGenerationState.Generating
      val aiResult =
        aiGenerator.generateQuestionsFromPdf(
          com.example.data.ai.QuestionGenerationRequest(
            pdfFileName = pdfState.metadata.displayName,
            pdfLocalPath = pdfState.metadata.localPath,
            pdfPageCount = pdfState.metadata.pageCount,
            pdfSizeBytes = pdfState.metadata.sizeBytes,
            examTitle = examTitle,
            questionCount = questionCount,
            difficulty = difficulty,
            questionStyle = questionStyle,
          )
        )

      val generation =
        aiResult.getOrElse { err ->
          _generationState.value =
            CloudGenerationState.Error(
              err.localizedMessage ?: "Failed to generate questions from PDF."
            )
          return@launch
        }

      val publishResult =
        repository.publishExamWithQuestions(
          pdfMetadata = pdfState.metadata,
          examTitle = examTitle,
          difficulty = difficulty,
          questionStyle = questionStyle,
          durationMinutes = durationMinutes,
          questions = generation.questions,
          published = true,
        )

      _generationState.value =
        publishResult.fold(
          onSuccess = { examId -> CloudGenerationState.Success(examId) },
          onFailure = { err ->
            CloudGenerationState.Error(
              err.localizedMessage ?: "Failed to publish exam to Firestore."
            )
          },
        )
    }
  }

  fun resetGenerationState() {
    _generationState.value = CloudGenerationState.Idle
  }

  fun addQuestion(
    examId: String,
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    orderIndex: Int,
    published: Boolean,
  ) {
    if (!_isTeacherAccount.value) return
    viewModelScope.launch {
      repository
        .addQuestion(examId, prompt, options, correctIndex, explanation, orderIndex, published)
        .onFailure { _actionError.value = it.localizedMessage ?: "Failed to add question" }
    }
  }

  fun updateQuestion(question: CloudQuestion) {
    if (!_isTeacherAccount.value) return
    viewModelScope.launch {
      repository
        .updateQuestion(question)
        .onFailure { _actionError.value = it.localizedMessage ?: "Failed to update question" }
    }
  }

  fun deleteQuestion(examId: String, questionId: String) {
    if (!_isTeacherAccount.value) return
    viewModelScope.launch {
      repository
        .deleteQuestion(examId, questionId)
        .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete question" }
    }
  }

  fun deleteExam(examId: String) {
    if (!_isTeacherAccount.value) return
    viewModelScope.launch {
      repository
        .deleteExam(examId)
        .onFailure { _actionError.value = it.localizedMessage ?: "Failed to delete exam" }
    }
  }

  private companion object {
    const val TAG = "CloudPortalVM"
  }
}
