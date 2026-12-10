package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.AttemptAnswerRecord
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val fullName: String = "",
  val rollNumber: String = "",
  val email: String = "",
  val role: String = "student",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudExam(
  @DocumentId val id: String = "",
  val teacherId: String = "",
  val teacherEmail: String = "",
  val title: String = "",
  val pdfFileName: String = "",
  val pdfPageCount: Long = 1L,
  val difficulty: String = "Medium",
  val questionStyle: String = "Mixed",
  val durationMinutes: Long = 10L,
  val questionCount: Long = 0L,
  val published: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudQuestion(
  @DocumentId val id: String = "",
  val examId: String = "",
  val teacherId: String = "",
  val orderIndex: Long = 0L,
  val prompt: String = "",
  val options: List<String> = emptyList(),
  val correctIndex: Long = 0L,
  val explanation: String = "",
  val published: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudSubmission(
  @DocumentId val id: String = "",
  val userId: String = "",
  val studentName: String = "",
  val rollNumber: String = "",
  val studentEmail: String = "",
  val examId: String = "",
  val examTitle: String = "",
  val score: Long = 0L,
  val totalQuestions: Long = 1L,
  val percentage: Long = 0L,
  val gradeLetter: String = "F",
  val passed: Boolean = false,
  val elapsedSeconds: Long = 0L,
  val autoSubmittedByTimer: Boolean = false,
  val answers: List<Map<String, Any?>> = emptyList(),
  @ServerTimestamp val submittedAt: Timestamp? = null,
) {
  fun toAnswerRecords(): List<AttemptAnswerRecord> {
    return answers.map { map ->
      val rawOptions =
        (map["options"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
      val rawSelected = (map["selectedIndex"] as? Number)?.toInt()
      AttemptAnswerRecord(
        questionId = 0L,
        questionPrompt = map["questionPrompt"]?.toString().orEmpty(),
        options = rawOptions,
        selectedIndex = if (rawSelected == null || rawSelected < 0) null else rawSelected,
        correctIndex = (map["correctIndex"] as? Number)?.toInt() ?: 0,
        explanation = map["explanation"]?.toString().orEmpty(),
        isSamplePlaceholder = false,
      )
    }
  }
}
