package com.example.domain.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.remote.CloudSubmission
import com.example.ui.components.formatDurationSeconds
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object StudentResultsExporter {

  fun writePdfReport(
    outputStream: OutputStream,
    examFilterTitle: String,
    submissions: List<CloudSubmission>,
  ) {
    val pageWidth = 595
    val pageHeight = 842
    val margin = 36f
    val usableWidth = pageWidth - margin * 2f

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 40, 62)
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subtitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(86, 101, 119)
        textSize = 10.5f
      }
    val headerBgPaint =
      Paint().apply {
        color = Color.rgb(15, 40, 62)
        style = Paint.Style.FILL
      }
    val headerTextPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val rowTextPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(20, 30, 43)
        textSize = 9.5f
      }
    val passPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(21, 128, 61)
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val failPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(185, 28, 28)
        textSize = 9.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val stripePaint =
      Paint().apply {
        color = Color.rgb(245, 243, 239)
        style = Paint.Style.FILL
      }
    val linePaint =
      Paint().apply {
        color = Color.rgb(216, 210, 200)
        strokeWidth = 0.8f
      }

    val generatedAt =
      DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())
    val avgPct =
      if (submissions.isEmpty()) 0
      else submissions.sumOf { it.percentage.toInt() } / submissions.size
    val passedCount = submissions.count { it.passed }

    val rowHeight = 24f
    val headerHeight = 26f
    val colX =
      floatArrayOf(
        margin + 4f, // #
        margin + 26f, // Roll No
        margin + 96f, // Name
        margin + 226f, // Exam
        margin + 362f, // Score
        margin + 412f, // %
        margin + 448f, // Grade
        margin + 482f, // Status
      )

    fun drawPageHeader(canvas: Canvas, pageNum: Int): Float {
      var y = 46f
      canvas.drawText("ExamForge — Student Results Report", margin, y, titlePaint)
      y += 18f
      canvas.drawText(
        "Scope: $examFilterTitle  |  Generated: $generatedAt  |  Page $pageNum",
        margin,
        y,
        subtitlePaint,
      )
      y += 16f
      canvas.drawText(
        "Total Submissions: ${submissions.size}   |   Average Score: $avgPct%   |   Passed: $passedCount/${submissions.size}",
        margin,
        y,
        subtitlePaint,
      )
      y += 16f

      canvas.drawRect(margin, y, margin + usableWidth, y + headerHeight, headerBgPaint)
      val textY = y + 17f
      canvas.drawText("#", colX[0], textY, headerTextPaint)
      canvas.drawText("Roll No.", colX[1], textY, headerTextPaint)
      canvas.drawText("Student Name", colX[2], textY, headerTextPaint)
      canvas.drawText("Exam", colX[3], textY, headerTextPaint)
      canvas.drawText("Score", colX[4], textY, headerTextPaint)
      canvas.drawText("%", colX[5], textY, headerTextPaint)
      canvas.drawText("Grade", colX[6], textY, headerTextPaint)
      canvas.drawText("Status", colX[7], textY, headerTextPaint)
      return y + headerHeight
    }

    val pdf = PdfDocument()
    try {
      var pageNumber = 1
      var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
      var page = pdf.startPage(pageInfo)
      var y = drawPageHeader(page.canvas, pageNumber)

      if (submissions.isEmpty()) {
        page.canvas.drawText("No student submissions recorded yet.", margin, y + 28f, rowTextPaint)
      } else {
        submissions.forEachIndexed { index, sub ->
          if (y + rowHeight > pageHeight - 40f) {
            pdf.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            page = pdf.startPage(pageInfo)
            y = drawPageHeader(page.canvas, pageNumber)
          }

          val c = page.canvas
          if (index % 2 == 1) {
            c.drawRect(margin, y, margin + usableWidth, y + rowHeight, stripePaint)
          }
          val textY = y + 16f
          c.drawText("${index + 1}", colX[0], textY, rowTextPaint)
          c.drawText(truncate(sub.rollNumber, 11), colX[1], textY, rowTextPaint)
          c.drawText(truncate(sub.studentName, 22), colX[2], textY, rowTextPaint)
          c.drawText(truncate(sub.examTitle, 22), colX[3], textY, rowTextPaint)
          c.drawText("${sub.score}/${sub.totalQuestions}", colX[4], textY, rowTextPaint)
          c.drawText("${sub.percentage}%", colX[5], textY, rowTextPaint)
          c.drawText(sub.gradeLetter, colX[6], textY, rowTextPaint)
          c.drawText(
            if (sub.passed) "Pass" else "Review",
            colX[7],
            textY,
            if (sub.passed) passPaint else failPaint,
          )
          c.drawLine(margin, y + rowHeight, margin + usableWidth, y + rowHeight, linePaint)
          y += rowHeight
        }
      }

      pdf.finishPage(page)
      pdf.writeTo(outputStream)
    } finally {
      pdf.close()
    }
  }

  fun writeExcelWorkbook(
    outputStream: OutputStream,
    examFilterTitle: String,
    submissions: List<CloudSubmission>,
  ) {
    val dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

    val sheetXml = buildString {
      append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
      append(
        """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">"""
      )
      append("""<cols>""")
      append("""<col min="1" max="1" width="16" customWidth="1"/>""")
      append("""<col min="2" max="2" width="24" customWidth="1"/>""")
      append("""<col min="3" max="3" width="28" customWidth="1"/>""")
      append("""<col min="4" max="4" width="26" customWidth="1"/>""")
      append("""<col min="5" max="7" width="14" customWidth="1"/>""")
      append("""<col min="8" max="9" width="12" customWidth="1"/>""")
      append("""<col min="10" max="11" width="20" customWidth="1"/>""")
      append("""</cols>""")
      append("""<sheetData>""")

      // Row 1: Report Header
      append(
        stringRow(
          1,
          listOf("ExamForge Student Results ($examFilterTitle)"),
          styleIndex = 1,
        )
      )

      // Row 2: Column Headers
      val headers =
        listOf(
          "Roll Number",
          "Student Name",
          "Email",
          "Exam Title",
          "Score",
          "Total Questions",
          "Percentage (%)",
          "Grade",
          "Status",
          "Time Spent",
          "Submitted At",
        )
      append(stringRow(2, headers, styleIndex = 1))

      // Data Rows starting at row 3
      submissions.forEachIndexed { idx, sub ->
        val rowNum = idx + 3
        val submittedStr =
          sub.submittedAt?.toDate()?.let { dateFormat.format(it) } ?: "Recent"
        append("""<row r="$rowNum">""")
        append(inlineStringCell("A$rowNum", sub.rollNumber))
        append(inlineStringCell("B$rowNum", sub.studentName))
        append(inlineStringCell("C$rowNum", sub.studentEmail))
        append(inlineStringCell("D$rowNum", sub.examTitle))
        append(numericCell("E$rowNum", sub.score))
        append(numericCell("F$rowNum", sub.totalQuestions))
        append(numericCell("G$rowNum", sub.percentage))
        append(inlineStringCell("H$rowNum", sub.gradeLetter))
        append(inlineStringCell("I$rowNum", if (sub.passed) "Pass" else "Needs Review"))
        append(inlineStringCell("J$rowNum", formatDurationSeconds(sub.elapsedSeconds)))
        append(inlineStringCell("K$rowNum", submittedStr))
        append("""</row>""")
      }

      append("""</sheetData></worksheet>""")
    }

    val contentTypesXml =
      """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
        <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
        <Default Extension="xml" ContentType="application/xml"/>
        <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
        <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
        <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
      </Types>
      """.trimIndent()

    val rootRelsXml =
      """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
        <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
      </Relationships>
      """.trimIndent()

    val workbookXml =
      """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
        <sheets>
          <sheet name="Student Results" sheetId="1" r:id="rId1"/>
        </sheets>
      </workbook>
      """.trimIndent()

    val workbookRelsXml =
      """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
        <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
        <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
      </Relationships>
      """.trimIndent()

    val stylesXml =
      """
      <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
      <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
        <fonts count="2">
          <font><sz val="11"/><name val="Calibri"/></font>
          <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
        </fonts>
        <fills count="3">
          <fill><patternFill patternType="none"/></fill>
          <fill><patternFill patternType="gray125"/></fill>
          <fill><patternFill patternType="solid"><fgColor rgb="FF0F283E"/></patternFill></fill>
        </fills>
        <borders count="1">
          <border><left/><right/><top/><bottom/><diagonal/></border>
        </borders>
        <cellStyleXfs count="1">
          <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
        </cellStyleXfs>
        <cellXfs count="2">
          <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
          <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
        </cellXfs>
      </styleSheet>
      """.trimIndent()

    ZipOutputStream(outputStream).use { zip ->
      writeZipEntry(zip, "[Content_Types].xml", contentTypesXml)
      writeZipEntry(zip, "_rels/.rels", rootRelsXml)
      writeZipEntry(zip, "xl/workbook.xml", workbookXml)
      writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml)
      writeZipEntry(zip, "xl/styles.xml", stylesXml)
      writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml)
    }
  }

  private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
    zip.putNextEntry(ZipEntry(name))
    zip.write(content.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
  }

  private fun stringRow(rowNum: Int, values: List<String>, styleIndex: Int = 0): String =
    buildString {
      append("""<row r="$rowNum">""")
      values.forEachIndexed { idx, value ->
        val col = ('A' + idx).toString()
        append(inlineStringCell("$col$rowNum", value, styleIndex))
      }
      append("""</row>""")
    }

  private fun inlineStringCell(ref: String, value: String, styleIndex: Int = 0): String {
    val styleAttr = if (styleIndex > 0) """ s="$styleIndex"""" else ""
    return """<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(value)}</t></is></c>"""
  }

  private fun numericCell(ref: String, value: Long): String {
    return """<c r="$ref"><v>$value</v></c>"""
  }

  private fun escapeXml(raw: String): String =
    buildString(raw.length) {
      raw.forEach { ch ->
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          '"' -> append("&quot;")
          '\'' -> append("&apos;")
          else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') append(ch)
        }
      }
    }

  private fun truncate(text: String, maxChars: Int): String =
    if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
