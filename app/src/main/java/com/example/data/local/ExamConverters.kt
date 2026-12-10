package com.example.data.local

import androidx.room.TypeConverter
import org.json.JSONArray
import org.json.JSONObject

class ExamConverters {
  @TypeConverter
  fun fromStringList(value: List<String>): String {
    val array = JSONArray()
    value.forEach { array.put(it) }
    return array.toString()
  }

  @TypeConverter
  fun toStringList(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val array = JSONArray(raw)
    return List(array.length()) { index -> array.optString(index, "") }
  }

  @TypeConverter
  fun fromAttemptAnswers(value: List<AttemptAnswerRecord>): String {
    val array = JSONArray()
    value.forEach { record ->
      val obj =
        JSONObject().apply {
          put("questionId", record.questionId)
          put("questionPrompt", record.questionPrompt)
          put("options", JSONArray(record.options))
          put("selectedIndex", record.selectedIndex ?: -1)
          put("correctIndex", record.correctIndex)
          put("explanation", record.explanation)
          put("isSamplePlaceholder", record.isSamplePlaceholder)
        }
      array.put(obj)
    }
    return array.toString()
  }

  @TypeConverter
  fun toAttemptAnswers(raw: String): List<AttemptAnswerRecord> {
    if (raw.isBlank()) return emptyList()
    val array = JSONArray(raw)
    return List(array.length()) { index ->
      val obj = array.getJSONObject(index)
      val optionsJson = obj.optJSONArray("options") ?: JSONArray()
      val options = List(optionsJson.length()) { i -> optionsJson.optString(i, "") }
      val selected = obj.optInt("selectedIndex", -1).let { if (it < 0) null else it }
      AttemptAnswerRecord(
        questionId = obj.optLong("questionId", 0L),
        questionPrompt = obj.optString("questionPrompt", ""),
        options = options,
        selectedIndex = selected,
        correctIndex = obj.optInt("correctIndex", 0),
        explanation = obj.optString("explanation", ""),
        isSamplePlaceholder = obj.optBoolean("isSamplePlaceholder", true),
      )
    }
  }
}
