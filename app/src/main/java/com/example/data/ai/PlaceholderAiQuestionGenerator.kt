package com.example.data.ai

import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle
import kotlinx.coroutines.delay

class PlaceholderAiQuestionGenerator : AiQuestionGenerator {

  override suspend fun generateQuestionsFromPdf(
    request: QuestionGenerationRequest
  ): Result<GenerationResult> {
    delay(750L)

    val cleanTopic =
      request.pdfFileName
        .substringBeforeLast('.')
        .replace('_', ' ')
        .replace('-', ' ')
        .trim()
        .ifBlank { request.examTitle.ifBlank { "Uploaded Study Material" } }

    val pageTotal = request.pdfPageCount.coerceAtLeast(1)
    val difficultyLabel = request.difficulty.label

    val generated =
      List(request.questionCount.coerceIn(1, 25)) { index ->
        val pageRef = ((index * pageTotal) / request.questionCount.coerceAtLeast(1)) + 1
        val useTrueFalse =
          when (request.questionStyle) {
            QuestionStyle.TRUE_FALSE -> true
            QuestionStyle.MULTIPLE_CHOICE -> false
            QuestionStyle.MIXED -> index % 3 == 2
          }

        if (useTrueFalse) {
          buildTrueFalseSample(index, cleanTopic, pageRef, difficultyLabel, request.pdfFileName)
        } else {
          buildMultipleChoiceSample(index, cleanTopic, pageRef, difficultyLabel, request.pdfFileName)
        }
      }

    return Result.success(
      GenerationResult(
        questions = generated,
        isPlaceholderMode = true,
        noticeMessage =
          "Sample Question Mode: Full AI comprehension of PDF contents requires Firebase AI Logic. These sample questions are structured from \"${request.pdfFileName}\" ($pageTotal pages).",
      )
    )
  }

  private fun buildMultipleChoiceSample(
    index: Int,
    topic: String,
    pageRef: Int,
    difficulty: String,
    fileName: String,
  ): GeneratedQuestion {
    val templates =
      listOf(
        Triple(
          "[Sample Q${index + 1} · $difficulty] Based on $topic (page $pageRef), which principle best connects core definitions to practical application?",
          listOf(
            "Integrating foundational concepts with step-by-step verification",
            "Skipping prerequisite definitions in favor of isolated memorization",
            "Treating edge-case exceptions as the primary rule",
            "Ignoring boundary conditions when evaluating outcomes",
          ),
          0,
        ),
        Triple(
          "[Sample Q${index + 1} · $difficulty] When reviewing section $pageRef of $topic, what is the strongest indicator of a valid analytical conclusion?",
          listOf(
            "Relying exclusively on unverified assumptions",
            "Supporting claims with evidence, clear constraints, and consistent logic",
            "Selecting the longest statement regardless of context",
            "Omitting intermediate steps to save calculation time",
          ),
          1,
        ),
        Triple(
          "[Sample Q${index + 1} · $difficulty] In the context of $topic (ref: $fileName, p. $pageRef), which strategy prevents common conceptual errors?",
          listOf(
            "Assuming correlation always proves direct causation",
            "Changing multiple variables simultaneously without controls",
            "Cross-checking units, definitions, and assumptions before finalizing",
            "Applying formulas outside their stated domain",
          ),
          2,
        ),
        Triple(
          "[Sample Q${index + 1} · $difficulty] Which summary statement accurately reflects how key ideas in $topic (page $pageRef) should be synthesized?",
          listOf(
            "Memorizing isolated terms without understanding relationships",
            "Discarding introductory context as irrelevant",
            "Treating all variables as fixed constants",
            "Mapping cause-and-effect links across sections and testing examples",
          ),
          3,
        ),
      )
    val chosen = templates[index % templates.size]
    return GeneratedQuestion(
      prompt = chosen.first,
      options = chosen.second,
      correctIndex = chosen.third,
      explanation =
        "Sample Explanation: Connecting concepts with verification and stated constraints is a hallmark $difficulty-level skill. Connect Firebase AI Logic to extract exact answers directly from \"$fileName\".",
      isSamplePlaceholder = true,
    )
  }

  private fun buildTrueFalseSample(
    index: Int,
    topic: String,
    pageRef: Int,
    difficulty: String,
    fileName: String,
  ): GeneratedQuestion {
    val isTrueAnswer = index % 2 == 0
    val prompt =
      if (isTrueAnswer) {
        "[Sample Q${index + 1} · $difficulty] True or False: Mastering the foundational definitions in $topic (page $pageRef) directly supports solving multi-step problems later in the document."
      } else {
        "[Sample Q${index + 1} · $difficulty] True or False: When studying $topic (page $pageRef), edge cases and stated assumptions can safely be ignored during exam problem solving."
      }
    return GeneratedQuestion(
      prompt = prompt,
      options = listOf("True", "False"),
      correctIndex = if (isTrueAnswer) 0 else 1,
      explanation =
        if (isTrueAnswer) {
          "Sample Explanation: True — foundational concepts consistently anchor advanced sections. Enable Firebase AI Logic to generate questions directly from \"$fileName\"."
        } else {
          "Sample Explanation: False — assumptions and boundary conditions determine whether a rule or method applies. Enable Firebase AI Logic for real PDF-grounded questions."
        },
      isSamplePlaceholder = true,
    )
  }
}
