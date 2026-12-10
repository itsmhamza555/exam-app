package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.ai.GeneratedQuestion
import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle
import com.example.data.pdf.ImportedPdfMetadata
import com.example.domain.scoring.ExamScoreResult
import com.example.domain.scoring.ExamScoringEngine
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudExamRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  companion object {
    const val PRIMARY_TEACHER_EMAIL = "itsmhamza555@gmail.com"

    fun isAuthorizedTeacherEmail(email: String?, isEmailVerified: Boolean): Boolean {
      return email?.trim().equals(PRIMARY_TEACHER_EMAIL, ignoreCase = true) && isEmailVerified
    }
  }

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  suspend fun checkIsTeacher(uid: String, email: String?, isEmailVerified: Boolean): Boolean {
    return uid.isNotBlank() && isAuthorizedTeacherEmail(email, isEmailVerified)
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank." }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun saveUserProfile(
    fullName: String,
    rollNumber: String,
    isTeacher: Boolean,
  ): Result<Unit> {
    var path = "users/unauthenticated"
    return try {
      val user = auth.currentUser ?: error("Must be signed in with Google.")
      val uid = user.uid
      val cleanName = fullName.trim().take(80)
      val cleanRoll = rollNumber.trim().take(30)
      require(cleanName.isNotEmpty()) { "Full name is required." }
      require(cleanRoll.isNotEmpty()) { "Roll number is required." }

      val docRef = db.collection("users").document(uid)
      path = docRef.path
      val existing = docRef.get().await()

      if (existing.exists()) {
        docRef
          .update(
            mapOf(
              "fullName" to cleanName,
              "rollNumber" to cleanRoll,
              "email" to (user.email ?: "").take(120),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        val assignedRole = if (isTeacher) "teacher" else "student"
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "fullName" to cleanName,
              "rollNumber" to cleanRoll,
              "email" to (user.email ?: "").take(120),
              "role" to assignedRole,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeExams(isTeacher: Boolean): Flow<List<CloudExam>> = flow {
    val uid = requireUserId()
    val path = "exams"
    val query =
      if (isTeacher) {
        db.collection(path)
      } else {
        db.collection(path).whereEqualTo("published", true)
      }
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(CloudExam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeExam(examId: String): Flow<CloudExam?> = flow {
    val uid = requireUserId()
    val path = "exams/$examId"
    emitAll(
      db.collection("exams")
        .document(examId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(CloudExam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeQuestions(examId: String, isTeacher: Boolean): Flow<List<CloudQuestion>> = flow {
    val uid = requireUserId()
    val path = "exams/$examId/questions"
    val collectionRef = db.collection("exams").document(examId).collection("questions")
    val query =
      if (isTeacher) {
        collectionRef
      } else {
        collectionRef.whereEqualTo("published", true)
      }
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(CloudQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.orderIndex }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun getQuestionsOnce(examId: String, isTeacher: Boolean): Result<List<CloudQuestion>> {
    val path = "exams/$examId/questions"
    return try {
      requireUserId()
      val collectionRef = db.collection("exams").document(examId).collection("questions")
      val query = if (isTeacher) collectionRef else collectionRef.whereEqualTo("published", true)
      val snap = query.get().await()
      val list =
        snap
          .toObjects(CloudQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.orderIndex }
      Result.success(list)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun getExamOnce(examId: String): Result<CloudExam?> {
    val path = "exams/$examId"
    return try {
      requireUserId()
      val snap = db.collection("exams").document(examId).get().await()
      Result.success(
        if (snap.exists()) {
          snap.toObject(CloudExam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun publishExamWithQuestions(
    pdfMetadata: ImportedPdfMetadata,
    examTitle: String,
    difficulty: DifficultyLevel,
    questionStyle: QuestionStyle,
    durationMinutes: Int,
    questions: List<GeneratedQuestion>,
    published: Boolean = true,
  ): Result<String> {
    var path = "exams"
    return try {
      val user = auth.currentUser ?: error("Must be signed in.")
      val uid = user.uid
      val examId = "exam_${UUID.randomUUID().toString().replace("-", "").take(16)}"
      val examRef = db.collection("exams").document(examId)
      path = examRef.path

      val cleanTitle =
        examTitle.trim().ifBlank { pdfMetadata.displayName.substringBeforeLast('.') }.take(120)
      val cleanFileName = pdfMetadata.displayName.trim().ifBlank { "document.pdf" }.take(160)

      val batch = db.batch()
      batch.set(
        examRef,
        mapOf(
          "teacherId" to uid,
          "teacherEmail" to (user.email ?: "").take(120),
          "title" to cleanTitle,
          "pdfFileName" to cleanFileName,
          "pdfPageCount" to pdfMetadata.pageCount.coerceIn(1, 2000),
          "difficulty" to difficulty.label,
          "questionStyle" to questionStyle.label,
          "durationMinutes" to durationMinutes.coerceIn(0, 180),
          "questionCount" to questions.size.coerceIn(0, 100),
          "published" to published,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      questions.forEachIndexed { idx, q ->
        val qId = "q_${idx}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val qRef = examRef.collection("questions").document(qId)
        val safeOptions = q.options.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        val finalOptions = if (safeOptions.size >= 2) safeOptions else listOf("True", "False")
        val safeCorrect = q.correctIndex.coerceIn(0, finalOptions.lastIndex)
        batch.set(
          qRef,
          mapOf(
            "examId" to examId,
            "teacherId" to uid,
            "orderIndex" to idx,
            "prompt" to q.prompt.trim().take(1000).ifBlank { "Question ${idx + 1}" },
            "options" to finalOptions,
            "correctIndex" to safeCorrect,
            "explanation" to q.explanation.trim().take(1000),
            "published" to published,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(examId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun addQuestion(
    examId: String,
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    orderIndex: Int,
    published: Boolean,
  ): Result<Unit> {
    var path = "exams/$examId/questions"
    return try {
      val uid = requireUserId()
      val qId = "q_${UUID.randomUUID().toString().replace("-", "").take(12)}"
      val examRef = db.collection("exams").document(examId)
      val qRef = examRef.collection("questions").document(qId)
      path = qRef.path
      val safeOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
      require(safeOptions.size >= 2) { "Provide at least 2 options." }
      val safeCorrect = correctIndex.coerceIn(0, safeOptions.lastIndex)

      val batch = db.batch()
      batch.set(
        qRef,
        mapOf(
          "examId" to examId,
          "teacherId" to uid,
          "orderIndex" to orderIndex,
          "prompt" to prompt.trim().take(1000),
          "options" to safeOptions,
          "correctIndex" to safeCorrect,
          "explanation" to explanation.trim().take(1000),
          "published" to published,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.update(
        examRef,
        mapOf(
          "questionCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateQuestion(question: CloudQuestion): Result<Unit> {
    val path = "exams/${question.examId}/questions/${question.id}"
    return try {
      requireUserId()
      val safeOptions = question.options.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
      require(safeOptions.size >= 2) { "Provide at least 2 options." }
      val safeCorrect = question.correctIndex.toInt().coerceIn(0, safeOptions.lastIndex)

      db.collection("exams")
        .document(question.examId)
        .collection("questions")
        .document(question.id)
        .update(
          mapOf(
            "orderIndex" to question.orderIndex,
            "prompt" to question.prompt.trim().take(1000),
            "options" to safeOptions,
            "correctIndex" to safeCorrect,
            "explanation" to question.explanation.trim().take(1000),
            "published" to question.published,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteQuestion(examId: String, questionId: String): Result<Unit> {
    val path = "exams/$examId/questions/$questionId"
    return try {
      requireUserId()
      val examRef = db.collection("exams").document(examId)
      val qRef = examRef.collection("questions").document(questionId)
      val batch = db.batch()
      batch.delete(qRef)
      batch.update(
        examRef,
        mapOf(
          "questionCount" to FieldValue.increment(-1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteExam(examId: String): Result<Unit> {
    val path = "exams/$examId"
    return try {
      requireUserId()
      val examRef = db.collection("exams").document(examId)
      val questionsSnap = examRef.collection("questions").get().await()
      val batch = db.batch()
      questionsSnap.documents.forEach { batch.delete(it.reference) }
      batch.delete(examRef)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  fun observeSubmissions(isTeacher: Boolean): Flow<List<CloudSubmission>> = flow {
    val uid = requireUserId()
    val path = "submissions"
    val query =
      if (isTeacher) {
        db.collection(path)
      } else {
        db.collection(path).whereEqualTo("userId", uid)
      }
    emitAll(
      query
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(CloudSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.submittedAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeSubmission(submissionId: String): Flow<CloudSubmission?> = flow {
    val uid = requireUserId()
    val path = "submissions/$submissionId"
    emitAll(
      db.collection("submissions")
        .document(submissionId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(CloudSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun calculateImmediateScore(
    exam: CloudExam,
    questions: List<CloudQuestion>,
    selectedAnswers: Map<String, Int>,
    elapsedSeconds: Long,
    autoSubmittedByTimer: Boolean,
  ): CloudScoreSummary {
    val mappedQuestions =
      questions.mapIndexed { index, q ->
        com.example.data.local.QuestionEntity(
          id = index.toLong() + 1L,
          examId = 0L,
          orderIndex = q.orderIndex.toInt(),
          prompt = q.prompt,
          options = q.options,
          correctIndex = q.correctIndex.toInt(),
          explanation = q.explanation,
          isSamplePlaceholder = false,
        )
      }
    val idToTempId = questions.mapIndexed { idx, q -> q.id to (idx.toLong() + 1L) }.toMap()
    val remappedAnswers =
      selectedAnswers.mapNotNull { (qId, opt) -> idToTempId[qId]?.let { it to opt } }.toMap()

    val coreResult =
      ExamScoringEngine.calculateScore(
        examId = 0L,
        examTitle = exam.title,
        pdfFileName = exam.pdfFileName,
        questions = mappedQuestions,
        selectedAnswers = remappedAnswers,
        elapsedSeconds = elapsedSeconds,
        autoSubmittedByTimer = autoSubmittedByTimer,
        isSampleGenerated = false,
      )

    return CloudScoreSummary(
      cloudExamId = exam.id,
      questions = questions,
      selectedAnswers = selectedAnswers,
      coreResult = coreResult,
    )
  }

  suspend fun saveSubmission(
    summary: CloudScoreSummary,
    studentName: String,
    rollNumber: String,
  ): Result<String> {
    var path = "submissions"
    return try {
      val user = auth.currentUser ?: error("Must be signed in.")
      val uid = user.uid
      val submissionId = "sub_${UUID.randomUUID().toString().replace("-", "").take(16)}"
      val docRef = db.collection("submissions").document(submissionId)
      path = docRef.path

      val answerMaps =
        summary.questions.mapIndexed { idx, q ->
          val selected = summary.selectedAnswers[q.id]
          mapOf(
            "questionId" to q.id,
            "questionPrompt" to q.prompt.take(1000),
            "options" to q.options,
            "selectedIndex" to (selected ?: -1),
            "correctIndex" to q.correctIndex.toInt(),
            "explanation" to q.explanation.take(1000),
          )
        }

      val core = summary.coreResult
      docRef
        .set(
          mapOf(
            "userId" to uid,
            "studentName" to studentName.trim().ifBlank { user.displayName ?: "Student" }.take(80),
            "rollNumber" to rollNumber.trim().ifBlank { "N/A" }.take(30),
            "studentEmail" to (user.email ?: "").take(120),
            "examId" to summary.cloudExamId,
            "examTitle" to core.examTitle.take(120),
            "score" to core.correctCount,
            "totalQuestions" to core.totalQuestions,
            "percentage" to core.percentage,
            "gradeLetter" to core.gradeLetter,
            "passed" to core.passed,
            "elapsedSeconds" to core.elapsedSeconds,
            "autoSubmittedByTimer" to core.autoSubmittedByTimer,
            "answers" to answerMaps,
            "submittedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(submissionId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }
}

data class CloudScoreSummary(
  val cloudExamId: String,
  val questions: List<CloudQuestion>,
  val selectedAnswers: Map<String, Int>,
  val coreResult: ExamScoreResult,
)
