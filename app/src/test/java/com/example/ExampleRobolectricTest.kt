package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AttemptAnswerRecord
import com.example.data.local.ExamConverters
import com.example.data.remote.CloudSubmission
import com.example.domain.export.StudentResultsExporter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ExamForge", appName)
  }

  @Test
  fun `exam converters round trip attempt answers`() {
    val converters = ExamConverters()
    val original =
      listOf(
        AttemptAnswerRecord(
          questionId = 10L,
          questionPrompt = "Sample prompt?",
          options = listOf("A", "B", "C", "D"),
          selectedIndex = 2,
          correctIndex = 1,
          explanation = "Because B is correct",
          isSamplePlaceholder = false,
        )
      )
    val json = converters.fromAttemptAnswers(original)
    val decoded = converters.toAttemptAnswers(json)
    assertEquals(original, decoded)
  }

  @Test
  fun `student results exporter writes valid xlsx workbook with student rows`() {
    val submissions =
      listOf(
        CloudSubmission(
          id = "sub_1",
          userId = "u1",
          studentName = "Ayesha & Khan",
          rollNumber = "CS-101",
          studentEmail = "ayesha@example.com",
          examId = "exam_1",
          examTitle = "Midterm Biology",
          score = 8L,
          totalQuestions = 10L,
          percentage = 80L,
          gradeLetter = "B",
          passed = true,
          elapsedSeconds = 210L,
        )
      )

    val xlsxOut = ByteArrayOutputStream()
    StudentResultsExporter.writeExcelWorkbook(xlsxOut, "All Exams", submissions)
    val zipEntries = mutableMapOf<String, String>()
    ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        zipEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
        entry = zis.nextEntry
      }
    }
    assertTrue("xl/workbook.xml" in zipEntries)
    val sheetXml = zipEntries["xl/worksheets/sheet1.xml"].orEmpty()
    assertTrue(sheetXml.contains("CS-101"))
    assertTrue(sheetXml.contains("Ayesha &amp; Khan"))
    assertTrue(sheetXml.contains("Midterm Biology"))
  }
}
