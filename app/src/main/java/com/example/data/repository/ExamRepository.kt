package com.example.data.repository

import android.net.Uri
import com.example.data.ai.AiQuestionGenerator
import com.example.data.ai.GenerationResult
import com.example.data.ai.QuestionGenerationRequest
import com.example.data.local.AttemptAnswerRecord
import com.example.data.local.DifficultyLevel
import com.example.data.local.ExamAttemptEntity
import com.example.data.local.ExamDao
import com.example.data.local.ExamEntity
import com.example.data.local.ExamWithQuestions
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionStyle
import com.example.data.pdf.ImportedPdfMetadata
import com.example.data.pdf.PdfDocumentProcessor
import java.io.File
import kotlinx.coroutines.flow.Flow

class ExamRepository(
  private val examDao: ExamDao,
  private val pdfProcessor: PdfDocumentProcessor,
  private val aiQuestionGenerator: AiQuestionGenerator,
) {
  fun observeExams(): Flow<List<ExamWithQuestions>> = examDao.observeExamsWithQuestions()

  fun observeExam(examId: Long): Flow<ExamWithQuestions?> = examDao.observeExamWithQuestions(examId)

  fun observeAllAttempts(): Flow<List<ExamAttemptEntity>> = examDao.observeAllAttempts()

  fun observeAttempt(attemptId: Long): Flow<ExamAttemptEntity?> = examDao.observeAttemptById(attemptId)

  suspend fun importPdf(uri: Uri): Result<ImportedPdfMetadata> = pdfProcessor.importPdf(uri)

  suspend fun generateAndSaveExam(
    pdfMetadata: ImportedPdfMetadata,
    examTitle: String,
    questionCount: Int,
    difficulty: DifficultyLevel,
    questionStyle: QuestionStyle,
    durationMinutes: Int,
  ): Result<Pair<Long, GenerationResult>> {
    val request =
      QuestionGenerationRequest(
        pdfFileName = pdfMetadata.displayName,
        pdfLocalPath = pdfMetadata.localPath,
        pdfPageCount = pdfMetadata.pageCount,
        pdfSizeBytes = pdfMetadata.sizeBytes,
        examTitle = examTitle,
        questionCount = questionCount,
        difficulty = difficulty,
        questionStyle = questionStyle,
      )

    val aiResult = aiQuestionGenerator.generateQuestionsFromPdf(request)
    return aiResult.mapCatching { generation ->
      val examId =
        examDao.insertExam(
          ExamEntity(
            title = examTitle.trim().ifBlank { pdfMetadata.displayName.substringBeforeLast('.') },
            pdfFileName = pdfMetadata.displayName,
            pdfLocalPath = pdfMetadata.localPath,
            pdfThumbnailPath = pdfMetadata.thumbnailPath,
            pdfPageCount = pdfMetadata.pageCount,
            pdfSizeBytes = pdfMetadata.sizeBytes,
            difficulty = difficulty.label,
            questionStyle = questionStyle.label,
            durationMinutes = durationMinutes,
            isSampleGenerated = generation.isPlaceholderMode,
          )
        )
      val entities =
        generation.questions.mapIndexed { idx, q ->
          QuestionEntity(
            examId = examId,
            orderIndex = idx,
            prompt = q.prompt,
            options = q.options,
            correctIndex = q.correctIndex,
            explanation = q.explanation,
            isSamplePlaceholder = q.isSamplePlaceholder,
          )
        }
      examDao.insertQuestions(entities)
      examId to generation
    }
  }

  suspend fun addCustomQuestion(
    examId: Long,
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    nextOrderIndex: Int,
  ) {
    examDao.insertQuestion(
      QuestionEntity(
        examId = examId,
        orderIndex = nextOrderIndex,
        prompt = prompt.trim(),
        options = options.map { it.trim() },
        correctIndex = correctIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)),
        explanation = explanation.trim(),
        isSamplePlaceholder = false,
      )
    )
  }

  suspend fun updateQuestion(question: QuestionEntity) {
    examDao.updateQuestion(question)
  }

  suspend fun deleteQuestion(questionId: Long) {
    examDao.deleteQuestionById(questionId)
  }

  suspend fun deleteExam(exam: ExamEntity) {
    examDao.deleteExamById(exam.id)
    if (exam.pdfLocalPath.isNotBlank()) {
      runCatching { File(exam.pdfLocalPath).delete() }
    }
    if (exam.pdfThumbnailPath.isNotBlank()) {
      runCatching { File(exam.pdfThumbnailPath).delete() }
    }
  }

  fun calculateImmediateScore(
    examWithQuestions: ExamWithQuestions,
    selectedAnswers: Map<Long, Int>,
    elapsedSeconds: Long,
    autoSubmittedByTimer: Boolean = false,
  ): com.example.domain.scoring.ExamScoreResult {
    return com.example.domain.scoring.ExamScoringEngine.calculateScore(
      examId = examWithQuestions.exam.id,
      examTitle = examWithQuestions.exam.title,
      pdfFileName = examWithQuestions.exam.pdfFileName,
      questions = examWithQuestions.orderedQuestions,
      selectedAnswers = selectedAnswers,
      elapsedSeconds = elapsedSeconds,
      autoSubmittedByTimer = autoSubmittedByTimer,
      isSampleGenerated = examWithQuestions.exam.isSampleGenerated,
    )
  }

  suspend fun saveScoreAttempt(scoreResult: com.example.domain.scoring.ExamScoreResult): Long {
    return examDao.insertAttempt(
      ExamAttemptEntity(
        examId = scoreResult.examId,
        examTitle = scoreResult.examTitle,
        pdfFileName = scoreResult.pdfFileName,
        score = scoreResult.correctCount,
        totalQuestions = scoreResult.totalQuestions,
        elapsedSeconds = scoreResult.elapsedSeconds,
        isSampleGenerated = scoreResult.isSampleGenerated,
        answers = scoreResult.questionResults,
      )
    )
  }

  suspend fun submitExamAttempt(
    examWithQuestions: ExamWithQuestions,
    selectedAnswers: Map<Long, Int>,
    elapsedSeconds: Long,
    autoSubmittedByTimer: Boolean = false,
  ): Long {
    val result =
      calculateImmediateScore(
        examWithQuestions = examWithQuestions,
        selectedAnswers = selectedAnswers,
        elapsedSeconds = elapsedSeconds,
        autoSubmittedByTimer = autoSubmittedByTimer,
      )
    return saveScoreAttempt(result)
  }

  suspend fun ensureStarterSamplesIfEmpty() {
    if (examDao.getExamCount() > 0) return

    val bioExamId =
      examDao.insertExam(
        ExamEntity(
          title = "Cellular Respiration & ATP",
          pdfFileName = "Biology_Ch4_Cellular_Respiration.pdf",
          pdfLocalPath = "",
          pdfThumbnailPath = "",
          pdfPageCount = 14,
          pdfSizeBytes = 1_420_000L,
          difficulty = DifficultyLevel.MEDIUM.label,
          questionStyle = QuestionStyle.MIXED.label,
          durationMinutes = 10,
          isSampleGenerated = true,
        )
      )

    examDao.insertQuestions(
      listOf(
        QuestionEntity(
          examId = bioExamId,
          orderIndex = 0,
          prompt =
            "[Sample Question] Which cellular organelle serves as the primary site for the citric acid cycle and oxidative phosphorylation?",
          options = listOf("Golgi apparatus", "Mitochondrion", "Lysosome", "Smooth endoplasmic reticulum"),
          correctIndex = 1,
          explanation =
            "The mitochondrion houses the citric acid cycle in its matrix and the electron transport chain across its inner cristae.",
          isSamplePlaceholder = true,
        ),
        QuestionEntity(
          examId = bioExamId,
          orderIndex = 1,
          prompt =
            "[Sample Question] During glycolysis, one molecule of glucose is broken down into two molecules of which 3-carbon compound?",
          options = listOf("Acetyl-CoA", "Pyruvate", "Citrate", "Lactate"),
          correctIndex = 1,
          explanation =
            "Glycolysis splits 6-carbon glucose in the cytosol into two 3-carbon pyruvate molecules with a net yield of 2 ATP.",
          isSamplePlaceholder = true,
        ),
        QuestionEntity(
          examId = bioExamId,
          orderIndex = 2,
          prompt =
            "[Sample Question] True or False: Oxygen acts as the final electron acceptor at the end of the mitochondrial electron transport chain.",
          options = listOf("True", "False"),
          correctIndex = 0,
          explanation =
            "True — oxygen accepts electrons and combines with protons to form water; without it, aerobic respiration halts.",
          isSamplePlaceholder = true,
        ),
        QuestionEntity(
          examId = bioExamId,
          orderIndex = 3,
          prompt =
            "[Sample Question] Which stage of cellular respiration produces the largest quantity of ATP per glucose molecule?",
          options = listOf(
            "Glycolysis",
            "Pyruvate oxidation",
            "Citric acid cycle",
            "Oxidative phosphorylation",
          ),
          correctIndex = 3,
          explanation =
            "Oxidative phosphorylation (electron transport + chemiosmosis) generates roughly 26–28 ATP per glucose molecule.",
          isSamplePlaceholder = true,
        ),
      )
    )

    val csExamId =
      examDao.insertExam(
        ExamEntity(
          title = "Algorithms & Complexity Basics",
          pdfFileName = "CS201_Asymptotic_Analysis_Notes.pdf",
          pdfLocalPath = "",
          pdfThumbnailPath = "",
          pdfPageCount = 9,
          pdfSizeBytes = 860_000L,
          difficulty = DifficultyLevel.EASY.label,
          questionStyle = QuestionStyle.MULTIPLE_CHOICE.label,
          durationMinutes = 5,
          isSampleGenerated = true,
        )
      )

    examDao.insertQuestions(
      listOf(
        QuestionEntity(
          examId = csExamId,
          orderIndex = 0,
          prompt =
            "[Sample Question] What is the worst-case time complexity of binary search on a sorted array of n elements?",
          options = listOf("O(1)", "O(log n)", "O(n)", "O(n log n)"),
          correctIndex = 1,
          explanation =
            "Each comparison halves the remaining search space, resulting in O(log n) steps in the worst case.",
          isSamplePlaceholder = true,
        ),
        QuestionEntity(
          examId = csExamId,
          orderIndex = 1,
          prompt =
            "[Sample Question] Which data structure follows Last-In, First-Out (LIFO) ordering for insertions and removals?",
          options = listOf("Queue", "Stack", "Min-Heap", "Hash Table"),
          correctIndex = 1,
          explanation =
            "A stack pushes and pops elements from the top, enforcing Last-In, First-Out access.",
          isSamplePlaceholder = true,
        ),
        QuestionEntity(
          examId = csExamId,
          orderIndex = 2,
          prompt =
            "[Sample Question] Which sorting algorithm guarantees O(n log n) worst-case time complexity using divide-and-conquer merging?",
          options = listOf("Bubble Sort", "Insertion Sort", "Merge Sort", "Selection Sort"),
          correctIndex = 2,
          explanation =
            "Merge Sort recursively halves the array and merges sorted halves in linear time, yielding O(n log n) in all cases.",
          isSamplePlaceholder = true,
        ),
      )
    )
  }
}
