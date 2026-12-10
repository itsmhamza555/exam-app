package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities = [ExamEntity::class, QuestionEntity::class, ExamAttemptEntity::class],
  version = 1,
  exportSchema = false,
)
@TypeConverters(ExamConverters::class)
abstract class ExamDatabase : RoomDatabase() {
  abstract fun examDao(): ExamDao

  companion object {
    @Volatile private var instance: ExamDatabase? = null

    fun getInstance(context: Context): ExamDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                ExamDatabase::class.java,
                "examforge.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
