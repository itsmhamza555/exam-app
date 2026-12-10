package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
  @Transaction
  @Query("SELECT * FROM exams ORDER BY createdAtMillis DESC")
  fun observeExamsWithQuestions(): Flow<List<ExamWithQuestions>>

  @Transaction
  @Query("SELECT * FROM exams WHERE id = :examId")
  fun observeExamWithQuestions(examId: Long): Flow<ExamWithQuestions?>

  @Transaction
  @Query("SELECT * FROM exams WHERE id = :examId")
  suspend fun getExamWithQuestions(examId: Long): ExamWithQuestions?

  @Query("SELECT COUNT(*) FROM exams")
  suspend fun getExamCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertExam(exam: ExamEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertQuestions(questions: List<QuestionEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertQuestion(question: QuestionEntity): Long

  @Update
  suspend fun updateQuestion(question: QuestionEntity)

  @Query("DELETE FROM questions WHERE id = :questionId")
  suspend fun deleteQuestionById(questionId: Long)

  @Query("DELETE FROM exams WHERE id = :examId")
  suspend fun deleteExamById(examId: Long)

  @Query("SELECT * FROM exam_attempts ORDER BY completedAtMillis DESC")
  fun observeAllAttempts(): Flow<List<ExamAttemptEntity>>

  @Query("SELECT * FROM exam_attempts WHERE id = :attemptId")
  fun observeAttemptById(attemptId: Long): Flow<ExamAttemptEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAttempt(attempt: ExamAttemptEntity): Long
}
