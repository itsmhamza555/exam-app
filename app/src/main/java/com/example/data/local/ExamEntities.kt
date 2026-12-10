package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class DifficultyLevel(val label: String) {
  EASY("Easy"),
  MEDIUM("Medium"),
  HARD("Hard");

  companion object {
    fun fromLabel(label: String): DifficultyLevel =
      entries.firstOrNull { it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true) }
        ?: MEDIUM
  }
}

enum class QuestionStyle(val label: String) {
  MULTIPLE_CHOICE("Multiple Choice"),
  TRUE_FALSE("True / False"),
  MIXED("Mixed");

  companion object {
    fun fromLabel(label: String): QuestionStyle =
      entries.firstOrNull { it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true) }
        ?: MULTIPLE_CHOICE
  }
}

@Entity(tableName = "exams")
data class ExamEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val pdfFileName: String,
  val pdfLocalPath: String,
  val pdfThumbnailPath: String = "",
  val pdfPageCount: Int,
  val pdfSizeBytes: Long,
  val difficulty: String,
  val questionStyle: String,
  val durationMinutes: Int,
  val isSampleGenerated: Boolean = true,
  val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "questions",
  foreignKeys = [
    ForeignKey(
      entity = ExamEntity::class,
      parentColumns = ["id"],
      childColumns = ["examId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["examId"])],
)
data class QuestionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val examId: Long,
  val orderIndex: Int,
  val prompt: String,
  val options: List<String>,
  val correctIndex: Int,
  val explanation: String,
  val isSamplePlaceholder: Boolean = true,
)

data class AttemptAnswerRecord(
  val questionId: Long,
  val questionPrompt: String,
  val options: List<String>,
  val selectedIndex: Int?,
  val correctIndex: Int,
  val explanation: String,
  val isSamplePlaceholder: Boolean,
)

@Entity(
  tableName = "exam_attempts",
  indices = [Index(value = ["examId"])],
)
data class ExamAttemptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val examId: Long,
  val examTitle: String,
  val pdfFileName: String,
  val score: Int,
  val totalQuestions: Int,
  val elapsedSeconds: Long,
  val completedAtMillis: Long = System.currentTimeMillis(),
  val isSampleGenerated: Boolean = true,
  val answers: List<AttemptAnswerRecord>,
)

data class ExamWithQuestions(
  @Embedded val exam: ExamEntity,
  @Relation(parentColumn = "id", entityColumn = "examId")
  val questions: List<QuestionEntity>,
) {
  val orderedQuestions: List<QuestionEntity>
    get() = questions.sortedBy { it.orderIndex }
}
