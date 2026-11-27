package com.humanpoweracademy.core.learning

import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.reference.BilingualMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

class LearningContentParser(
  private val json: Json = Json { ignoreUnknownKeys = true },
) {

  fun parseObject(rawJsonObject: String): JsonObject? =
    runCatching { json.parseToJsonElement(rawJsonObject) as? JsonObject }.getOrNull()

  fun parsePart(
    contentId: String,
    packageId: String,
    isPackageActive: Boolean,
    orderNumber: Int,
    fallbackTitle: String,
    fallbackDescription: String,
    rawJsonObject: String,
  ): PartContent {
    val obj = parseObject(rawJsonObject) ?: JsonObject(emptyMap())
    return PartContent(
      partId = obj.str("part_id") ?: contentId,
      partNumber = obj.int("part_number") ?: orderNumber,
      title = obj.str("title") ?: fallbackTitle,
      description = obj.str("description") ?: fallbackDescription,
      chapterIds = obj.strList("chapter_ids"),
      prerequisiteStageIds =
        (obj.strList("prerequisite_stage_ids") +
            obj.strList("prerequisites") +
            listOfNotNull(obj.str("requires_stage_id")))
          .distinct(),
      packageId = packageId,
      isPackageActive = isPackageActive,
    )
  }

  fun parseChapter(
    contentId: String,
    packageId: String,
    isPackageActive: Boolean,
    parentId: String?,
    stageId: String?,
    orderNumber: Int,
    fallbackTitle: String,
    fallbackDescription: String,
    rawJsonObject: String,
  ): ChapterContent {
    val obj = parseObject(rawJsonObject) ?: JsonObject(emptyMap())
    return ChapterContent(
      chapterId = obj.str("chapter_id") ?: contentId,
      partId = obj.str("part_id") ?: parentId,
      stageId = stageId,
      chapterNumber = obj.int("chapter_number") ?: orderNumber,
      title = obj.str("title") ?: fallbackTitle,
      description = obj.str("description") ?: fallbackDescription,
      learningObjectives = obj.strList("learning_objectives"),
      lessonIds = obj.strList("lesson_ids"),
      takeaways = parseKeyTakeaways(obj["chapter_takeaways"], prefix = "${contentId}_takeaway"),
      packageId = packageId,
      isPackageActive = isPackageActive,
    )
  }

  fun parseLesson(
    contentId: String,
    packageId: String,
    isPackageActive: Boolean,
    parentId: String?,
    stageId: String?,
    orderNumber: Int,
    language: String,
    fallbackTitle: String,
    fallbackSubtitle: String,
    rawJsonObject: String,
    sourcesById: Map<String, LessonSourceItem>,
    storiesById: Map<String, StoryContent>,
    scenarioContextsByLessonId: Map<String, List<StoryScenarioContext>>,
  ): LessonContent {
    val obj = parseObject(rawJsonObject)
    if (obj == null) {
      return LessonContent(
        lessonId = contentId,
        chapterId = parentId,
        stageId = stageId,
        lessonNumber = orderNumber,
        title = fallbackTitle,
        subtitle = fallbackSubtitle,
        estimatedMinutes = null,
        language = language,
        packageId = packageId,
        isPackageActive = isPackageActive,
        learningObjectives = emptyList(),
        storyResolution = StoryResolution(status = StoryIntegrityStatus.NO_STORY, story = null),
        orderedBlocks = emptyList(),
        unknownBlockKeys = emptyList(),
      )
    }

    val lessonId = obj.str("lesson_id") ?: contentId
    val lessonTitle = obj.str("title") ?: fallbackTitle
    val chapterId = obj.str("chapter_id") ?: parentId
    val scenarios = scenarioContextsByLessonId[lessonId].orEmpty()

    val storyResolution =
      resolveLessonStory(
        lessonObj = obj,
        lessonId = lessonId,
        lessonTitle = lessonTitle,
        chapterId = chapterId,
        stageId = stageId,
        language = language,
        isPackageActive = isPackageActive,
        storiesById = storiesById,
        scenarioContexts = scenarios,
      )

    val orderedBlocks = mutableListOf<LessonRenderBlock>()
    val unknownBlockKeys = mutableListOf<String>()
    var teachingRendered = false
    var sourcesRendered = false

    for (key in obj.keys) {
      when (key) {
        in IGNORED_LESSON_METADATA_KEYS -> Unit
        "opening_hook" -> {
          val text = obj.str("opening_hook")?.takeIf { it.isNotBlank() }
          if (text != null) orderedBlocks += LessonRenderBlock.OpeningHook(text)
        }
        "introduction" -> {
          val text = obj.str("introduction")?.takeIf { it.isNotBlank() }
          if (text != null) orderedBlocks += LessonRenderBlock.Introduction(text)
        }
        "story", "story_reference" -> {
          val shouldAttachStory =
            key == "story" || !obj.containsKey("story")
          if (shouldAttachStory && storyResolution.status != StoryIntegrityStatus.NO_STORY) {
            orderedBlocks += LessonRenderBlock.EmbeddedStory(storyResolution)
          }
        }
        "central_question" -> {
          val text = obj.str("central_question")?.takeIf { it.isNotBlank() }
          if (text != null) orderedBlocks += LessonRenderBlock.CentralQuestion(text)
        }
        "story_analysis" -> {
          val blocks = parseStoryAnalysis(obj["story_analysis"])
          if (blocks.isNotEmpty()) orderedBlocks += LessonRenderBlock.StoryAnalysis(blocks)
        }
        "teaching_sections", "sections" -> {
          if (!teachingRendered) {
            val sections =
              (parseTeachingSections(obj["teaching_sections"]) +
                parseTeachingSections(obj["sections"]))
            if (sections.isNotEmpty()) {
              orderedBlocks += LessonRenderBlock.TeachingSections(sections)
              teachingRendered = true
            }
          }
        }
        "second_examples" -> {
          val examples = parseExamples(obj["second_examples"])
          if (examples.isNotEmpty()) orderedBlocks += LessonRenderBlock.SecondExamples(examples)
        }
        "practical_techniques" -> {
          val techniques = parseTechniques(obj["practical_techniques"])
          if (techniques.isNotEmpty()) {
            orderedBlocks += LessonRenderBlock.PracticalTechniques(techniques)
          }
        }
        "limitations_and_misconceptions" -> {
          val items = parseLimitations(obj["limitations_and_misconceptions"])
          if (items.isNotEmpty()) {
            orderedBlocks += LessonRenderBlock.LimitationsAndMisconceptions(items)
          }
        }
        "key_takeaways" -> {
          val takeaways = parseKeyTakeaways(obj["key_takeaways"], prefix = "${lessonId}_takeaway")
          if (takeaways.isNotEmpty()) orderedBlocks += LessonRenderBlock.KeyTakeaways(takeaways)
        }
        "reflection_questions" -> {
          val questions = obj.strList("reflection_questions")
          if (questions.isNotEmpty()) {
            orderedBlocks += LessonRenderBlock.ReflectionQuestions(questions)
          }
        }
        "sources", "additional_reading", "source_ids" -> {
          if (!sourcesRendered) {
            val resolvedSources =
              resolveLessonSources(
                lessonObj = obj,
                sourcesById = sourcesById,
                fallbackPrefix = lessonId,
              )
            if (resolvedSources.isNotEmpty()) {
              orderedBlocks += LessonRenderBlock.Sources(resolvedSources)
              sourcesRendered = true
            }
          }
        }
        else -> {
          val el = obj[key]
          if (el is JsonObject || (el is JsonArray && el.isNotEmpty())) {
            unknownBlockKeys += key
            orderedBlocks += LessonRenderBlock.UnsupportedBlock(key)
          }
        }
      }
    }

    return LessonContent(
      lessonId = lessonId,
      chapterId = chapterId,
      stageId = stageId,
      lessonNumber = obj.int("lesson_number") ?: orderNumber,
      title = lessonTitle,
      subtitle = obj.str("subtitle") ?: fallbackSubtitle,
      estimatedMinutes = obj.int("estimated_minutes"),
      language = obj.str("language") ?: language,
      packageId = packageId,
      isPackageActive = isPackageActive,
      learningObjectives = obj.strList("learning_objectives"),
      storyResolution = storyResolution,
      orderedBlocks = orderedBlocks,
      unknownBlockKeys = unknownBlockKeys,
    )
  }

  fun parseInlineOrStandaloneStory(
    storyElement: JsonElement?,
    lessonId: String?,
    lessonTitle: String?,
    chapterId: String?,
    stageId: String?,
    language: String,
    isPackageActive: Boolean,
    scenarioContexts: List<StoryScenarioContext> = emptyList(),
  ): StoryContent? {
    val obj = storyElement as? JsonObject ?: return null
    val storyId = obj.str("story_id") ?: return null
    val title = obj.str("title")?.takeIf { it.isNotBlank() } ?: storyId
    val setting = obj.str("setting") ?: ""
    val narrative = obj.str("narrative") ?: ""

    val characters =
      (obj["characters"] as? JsonArray)
        ?.mapNotNull { el ->
          val c = el as? JsonObject ?: return@mapNotNull null
          val cId = c.str("character_id") ?: return@mapNotNull null
          val name = c.str("name") ?: cId
          StoryCharacter(
            characterId = cId,
            name = name,
            role = c.str("role") ?: "",
            briefProfile = c.str("brief_profile") ?: "",
          )
        }
        .orEmpty()

    val scenes =
      (obj["scenes"] as? JsonArray)
        ?.mapIndexedNotNull { index, el ->
          val s = el as? JsonObject ?: return@mapIndexedNotNull null
          val text = s.str("narrative") ?: s.str("text") ?: s.str("dialogue") ?: ""
          if (text.isBlank()) return@mapIndexedNotNull null
          StoryScene(
            sceneId = s.str("scene_id") ?: "${storyId}_scene_${index + 1}",
            heading = s.str("heading") ?: s.str("title"),
            setting = s.str("setting"),
            narrative = text,
            speaker = s.str("speaker"),
          )
        }
        .orEmpty()

    if (narrative.isBlank() && scenes.isEmpty()) return null

    val continuityObj = obj["continuity"] as? JsonObject
    val continuity =
      StoryContinuity(
        type = continuityObj?.str("type") ?: "standalone",
        arcId = continuityObj?.str("arc_id"),
        sequenceNumber = continuityObj?.int("sequence_number"),
        previousStoryId = continuityObj?.str("previous_story_id"),
        nextStoryId = continuityObj?.str("next_story_id"),
      )

    return StoryContent(
      storyId = storyId,
      title = title,
      setting = setting,
      characters = characters,
      narrative = narrative,
      scenes = scenes,
      continuity = continuity,
      lessonId = lessonId,
      lessonTitle = lessonTitle,
      chapterId = chapterId,
      stageId = stageId,
      language = language,
      isPackageActive = isPackageActive,
      scenarioContexts = scenarioContexts,
    )
  }

  fun parseSourceItem(
    contentId: String,
    rawJsonObject: String,
    fallbackTitle: String,
    fallbackDescription: String,
  ): LessonSourceItem {
    val obj = parseObject(rawJsonObject)
    return LessonSourceItem(
      sourceId = obj?.str("source_id") ?: obj?.str("id") ?: contentId,
      title = obj?.str("title") ?: fallbackTitle,
      citation = obj?.str("citation") ?: obj?.str("author") ?: fallbackDescription,
      note = obj?.str("note") ?: obj?.str("description"),
    )
  }

  fun parseScenarioContext(
    contentId: String,
    rawJsonObject: String,
    fallbackTitle: String,
    fallbackDescription: String,
  ): StoryScenarioContext? {
    val obj = parseObject(rawJsonObject) ?: return null
    return StoryScenarioContext(
      scenarioId = obj.str("scenario_id") ?: contentId,
      title = obj.str("title") ?: fallbackTitle,
      context = obj.str("context") ?: fallbackDescription,
      prompt = obj.str("prompt") ?: "",
      learningObjective = obj.str("learning_objective") ?: "",
    )
  }

  private fun resolveLessonStory(
    lessonObj: JsonObject,
    lessonId: String,
    lessonTitle: String,
    chapterId: String?,
    stageId: String?,
    language: String,
    isPackageActive: Boolean,
    storiesById: Map<String, StoryContent>,
    scenarioContexts: List<StoryScenarioContext>,
  ): StoryResolution {
    val storyElement = lessonObj["story"]
    val storyRef = lessonObj.str("story_reference")?.takeIf { it.isNotBlank() }

    if (storyElement == null && storyRef == null) {
      return StoryResolution(status = StoryIntegrityStatus.NO_STORY, story = null)
    }

    if (storyElement is JsonPrimitive) {
      val refId = storyElement.contentOrNull?.takeIf { it.isNotBlank() }
      return if (refId != null && storiesById[refId] != null) {
        StoryResolution(status = StoryIntegrityStatus.VALID, story = storiesById[refId])
      } else {
        StoryResolution(
          status = StoryIntegrityStatus.BROKEN_REFERENCE,
          story = null,
          brokenReferenceId = refId,
          issueMessage =
            BilingualMessage(
              fa = "ارجاع داستان ($refId) در بسته‌های فعال یافت نشد.",
              en = "Referenced story ($refId) could not be found in active packages.",
            ),
        )
      }
    }

    if (storyElement is JsonObject) {
      val parsed =
        parseInlineOrStandaloneStory(
          storyElement = storyElement,
          lessonId = lessonId,
          lessonTitle = lessonTitle,
          chapterId = chapterId,
          stageId = stageId,
          language = language,
          isPackageActive = isPackageActive,
          scenarioContexts = scenarioContexts,
        )
      return if (parsed != null) {
        StoryResolution(status = StoryIntegrityStatus.VALID, story = parsed)
      } else {
        StoryResolution(
          status = StoryIntegrityStatus.MALFORMED,
          story = null,
          brokenReferenceId = storyElement.str("story_id"),
          issueMessage =
            BilingualMessage(
              fa = "ساختار داستان پیوست‌شده ناقص یا نامعتبر است.",
              en = "Embedded story data is incomplete or malformed.",
            ),
        )
      }
    }

    if (storyRef != null) {
      val matched = storiesById[storyRef]
      return if (matched != null) {
        StoryResolution(status = StoryIntegrityStatus.VALID, story = matched)
      } else {
        StoryResolution(
          status = StoryIntegrityStatus.BROKEN_REFERENCE,
          story = null,
          brokenReferenceId = storyRef,
          issueMessage =
            BilingualMessage(
              fa = "ارجاع داستان ($storyRef) در بسته‌های فعال یافت نشد.",
              en = "Story reference ($storyRef) is missing from active packages.",
            ),
        )
      }
    }

    return StoryResolution(
      status = StoryIntegrityStatus.MALFORMED,
      story = null,
      issueMessage =
        BilingualMessage(
          fa = "قالب بخش داستان در این درس پشتیبانی نمی‌شود.",
          en = "Story payload format is invalid.",
        ),
    )
  }

  private fun parseStoryAnalysis(element: JsonElement?): List<StoryAnalysisBlock> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapIndexedNotNull { idx, item ->
      val obj = item as? JsonObject ?: return@mapIndexedNotNull null
      StoryAnalysisBlock(
        blockId = obj.str("block_id") ?: "analysis_${idx + 1}",
        storyReference = obj.str("story_reference") ?: "",
        observations = obj.strList("observations"),
        interpretations = obj.strList("interpretations"),
        alternativeExplanations = obj.strList("alternative_explanations"),
        conceptLinks = obj.strList("concept_links"),
      )
    }
  }

  private fun parseTeachingSections(element: JsonElement?): List<TeachingSection> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapIndexedNotNull { idx, item ->
      val obj = item as? JsonObject ?: return@mapIndexedNotNull null
      val heading = obj.str("heading") ?: obj.str("title") ?: ""
      val body = obj.str("body") ?: ""
      val paragraphs = obj.strList("paragraphs")
      val listItems = (obj.strList("list_items") + obj.strList("lists") + obj.strList("bullets"))
      if (heading.isBlank() && body.isBlank() && paragraphs.isEmpty() && listItems.isEmpty()) {
        return@mapIndexedNotNull null
      }
      TeachingSection(
        sectionId = obj.str("section_id") ?: "section_${idx + 1}",
        heading = heading,
        body = body,
        paragraphs = paragraphs,
        listItems = listItems,
        concepts = obj.strList("concepts"),
      )
    }
  }

  private fun parseExamples(element: JsonElement?): List<ExampleItem> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapNotNull { item ->
      when (item) {
        is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() }?.let { ExampleItem(null, null, it) }
        is JsonObject -> {
          val text =
            item.str("example")
              ?: item.str("description")
              ?: item.str("body")
              ?: item.str("text")
              ?: ""
          if (text.isBlank()) null
          else ExampleItem(
            title = item.str("title") ?: item.str("heading"),
            context = item.str("context"),
            text = text,
          )
        }
        else -> null
      }
    }
  }

  private fun parseTechniques(element: JsonElement?): List<PracticalTechnique> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapIndexedNotNull { idx, item ->
      val obj = item as? JsonObject ?: return@mapIndexedNotNull null
      val name = obj.str("name") ?: obj.str("title") ?: return@mapIndexedNotNull null
      PracticalTechnique(
        techniqueId = obj.str("technique_id") ?: "tech_${idx + 1}",
        name = name,
        purpose = obj.str("purpose") ?: "",
        steps = obj.strList("steps"),
        appropriateContexts = obj.strList("appropriate_contexts"),
        doNotUseWhen = obj.strList("do_not_use_when"),
        ethicalBoundary = obj.str("ethical_boundary") ?: "",
      )
    }
  }

  private fun parseLimitations(element: JsonElement?): List<LimitationItem> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapNotNull { item ->
      when (item) {
        is JsonPrimitive -> item.contentOrNull?.takeIf { it.isNotBlank() }?.let { LimitationItem(null, it) }
        is JsonObject -> {
          val text =
            item.str("description")
              ?: item.str("explanation")
              ?: item.str("text")
              ?: item.str("correction")
              ?: item.str("misconception")
              ?: ""
          if (text.isBlank()) null
          else LimitationItem(
            title = item.str("title") ?: item.str("misconception")?.takeIf { text != it },
            text = text,
          )
        }
        else -> null
      }
    }
  }

  private fun parseKeyTakeaways(element: JsonElement?, prefix: String): List<KeyTakeawayItem> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapIndexedNotNull { idx, item ->
      when (item) {
        is JsonPrimitive -> {
          val text = item.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
          KeyTakeawayItem(
            takeawayId = "${prefix}_${idx + 1}",
            text = text,
            explanation = "",
            kind = "principle",
          )
        }
        is JsonObject -> {
          val text = item.str("text") ?: item.str("title") ?: return@mapIndexedNotNull null
          KeyTakeawayItem(
            takeawayId = item.str("takeaway_id") ?: "${prefix}_${idx + 1}",
            text = text,
            explanation = item.str("explanation") ?: "",
            kind = item.str("kind") ?: "principle",
          )
        }
        else -> null
      }
    }
  }

  private fun resolveLessonSources(
    lessonObj: JsonObject,
    sourcesById: Map<String, LessonSourceItem>,
    fallbackPrefix: String,
  ): List<LessonSourceItem> {
    val result = mutableListOf<LessonSourceItem>()
    val seenIds = mutableSetOf<String>()

    fun addSource(item: LessonSourceItem) {
      if (seenIds.add(item.sourceId)) result += item
    }

    lessonObj.strList("source_ids").forEach { id ->
      sourcesById[id]?.let(::addSource)
        ?: addSource(LessonSourceItem(sourceId = id, title = id, citation = "", note = null))
    }

    listOf("sources", "additional_reading").forEach { key ->
      val array = lessonObj[key] as? JsonArray ?: return@forEach
      array.forEachIndexed { idx, el ->
        when (el) {
          is JsonPrimitive -> {
            val value = el.contentOrNull?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
            val resolved = sourcesById[value]
            if (resolved != null) {
              addSource(resolved)
            } else {
              addSource(
                LessonSourceItem(
                  sourceId = "${fallbackPrefix}_${key}_${idx + 1}",
                  title = value,
                  citation = "",
                  note = null,
                )
              )
            }
          }
          is JsonObject -> {
            val id = el.str("source_id") ?: el.str("id") ?: "${fallbackPrefix}_${key}_${idx + 1}"
            val resolved = sourcesById[id]
            addSource(
              LessonSourceItem(
                sourceId = id,
                title = el.str("title") ?: resolved?.title ?: id,
                citation = el.str("citation") ?: el.str("author") ?: resolved?.citation ?: "",
                note = el.str("note") ?: el.str("description") ?: resolved?.note,
              )
            )
          }
          else -> Unit
        }
      }
    }
    return result
  }

  companion object {
    val IGNORED_LESSON_METADATA_KEYS =
      setOf(
        "lesson_id",
        "chapter_id",
        "lesson_number",
        "title",
        "subtitle",
        "estimated_minutes",
        "language",
        "learning_objectives",
        "practice_ids",
        "scenario_ids",
        "exam_ids",
      )

    fun itemTypeOrNull(raw: String): ContentItemType? =
      runCatching { ContentItemType.valueOf(raw) }.getOrNull()
  }
}

private fun JsonObject.str(key: String): String? =
  (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.int(key: String): Int? =
  (this[key] as? JsonPrimitive)?.intOrNull

private fun JsonObject.strList(key: String): List<String> =
  (this[key] as? JsonArray)
    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
    .orEmpty()
