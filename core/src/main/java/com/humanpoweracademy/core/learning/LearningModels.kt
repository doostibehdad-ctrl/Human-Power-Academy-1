package com.humanpoweracademy.core.learning

import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.BilingualMessage

enum class StageProgressStatus {
  NOT_AVAILABLE,
  AVAILABLE,
  IN_PROGRESS,
  COMPLETED,
  LOCKED,
}

enum class LessonProgressStatus(val storageKey: String) {
  NOT_STARTED("NOT_STARTED"),
  IN_PROGRESS("IN_PROGRESS"),
  COMPLETED("COMPLETED");

  companion object {
    fun fromStorageKey(value: String?): LessonProgressStatus =
      entries.firstOrNull { it.storageKey == value } ?: NOT_STARTED
  }
}

enum class ReadingTextSize(val storageKey: String, val scaleMultiplier: Float) {
  SMALL("small", 0.90f),
  MEDIUM("medium", 1.00f),
  LARGE("large", 1.15f),
  EXTRA_LARGE("extra_large", 1.30f);

  companion object {
    fun fromStorageKey(value: String?): ReadingTextSize =
      entries.firstOrNull { it.storageKey == value } ?: MEDIUM
  }
}

enum class ReadingLineSpacing(val storageKey: String, val multiplier: Float) {
  COMPACT("compact", 1.45f),
  COMFORTABLE("comfortable", 1.70f),
  RELAXED("relaxed", 1.95f);

  companion object {
    fun fromStorageKey(value: String?): ReadingLineSpacing =
      entries.firstOrNull { it.storageKey == value } ?: COMFORTABLE
  }
}

enum class ReadingThemePreference(val storageKey: String) {
  FOLLOW_APP("follow_app"),
  DARK_OBSIDIAN("dark_obsidian"),
  DARK_GRAPHITE("dark_graphite"),
  SEPIA_PAPER("sepia_paper"),
  LIGHT_EDITORIAL("light_editorial");

  companion object {
    fun fromStorageKey(value: String?): ReadingThemePreference =
      entries.firstOrNull { it.storageKey == value } ?: FOLLOW_APP
  }
}

enum class ReadingContentWidth(val storageKey: String, val maxWidthDp: Int) {
  NARROW("narrow", 540),
  BALANCED("balanced", 660),
  WIDE("wide", 800);

  companion object {
    fun fromStorageKey(value: String?): ReadingContentWidth =
      entries.firstOrNull { it.storageKey == value } ?: BALANCED
  }
}

data class ReadingPreferences(
  val textSize: ReadingTextSize = ReadingTextSize.MEDIUM,
  val lineSpacing: ReadingLineSpacing = ReadingLineSpacing.COMFORTABLE,
  val readingTheme: ReadingThemePreference = ReadingThemePreference.FOLLOW_APP,
  val contentWidth: ReadingContentWidth = ReadingContentWidth.BALANCED,
  val updatedAt: Long = 0L,
)

data class KeyTakeawayItem(
  val takeawayId: String,
  val text: String,
  val explanation: String,
  val kind: String,
)

data class PartContent(
  val partId: String,
  val partNumber: Int,
  val title: String,
  val description: String,
  val chapterIds: List<String>,
  val prerequisiteStageIds: List<String>,
  val packageId: String,
  val isPackageActive: Boolean,
)

data class ChapterContent(
  val chapterId: String,
  val partId: String?,
  val stageId: String?,
  val chapterNumber: Int,
  val title: String,
  val description: String,
  val learningObjectives: List<String>,
  val lessonIds: List<String>,
  val takeaways: List<KeyTakeawayItem>,
  val packageId: String,
  val isPackageActive: Boolean,
)

data class StoryCharacter(
  val characterId: String,
  val name: String,
  val role: String,
  val briefProfile: String,
) {
  val isMainCharacter: Boolean
    get() = characterId == MAIN_CHARACTER_ID

  companion object {
    const val MAIN_CHARACTER_ID = "CHAR_BEHDAD"
  }
}

data class StoryScene(
  val sceneId: String,
  val heading: String?,
  val setting: String?,
  val narrative: String,
  val speaker: String?,
)

data class StoryContinuity(
  val type: String,
  val arcId: String?,
  val sequenceNumber: Int?,
  val previousStoryId: String?,
  val nextStoryId: String?,
)

data class StoryScenarioContext(
  val scenarioId: String,
  val title: String,
  val context: String,
  val prompt: String,
  val learningObjective: String,
)

data class StoryContent(
  val storyId: String,
  val title: String,
  val setting: String,
  val characters: List<StoryCharacter>,
  val narrative: String,
  val scenes: List<StoryScene>,
  val continuity: StoryContinuity,
  val lessonId: String?,
  val lessonTitle: String?,
  val chapterId: String?,
  val stageId: String?,
  val language: String,
  val isPackageActive: Boolean,
  val scenarioContexts: List<StoryScenarioContext> = emptyList(),
)

enum class StoryIntegrityStatus {
  VALID,
  NO_STORY,
  BROKEN_REFERENCE,
  MALFORMED,
}

data class StoryResolution(
  val status: StoryIntegrityStatus,
  val story: StoryContent?,
  val brokenReferenceId: String? = null,
  val issueMessage: BilingualMessage? = null,
)

data class StoryAnalysisBlock(
  val blockId: String,
  val storyReference: String,
  val observations: List<String>,
  val interpretations: List<String>,
  val alternativeExplanations: List<String>,
  val conceptLinks: List<String>,
)

data class TeachingSection(
  val sectionId: String,
  val heading: String,
  val body: String,
  val paragraphs: List<String>,
  val listItems: List<String>,
  val concepts: List<String>,
)

data class ExampleItem(
  val title: String?,
  val context: String?,
  val text: String,
)

data class PracticalTechnique(
  val techniqueId: String,
  val name: String,
  val purpose: String,
  val steps: List<String>,
  val appropriateContexts: List<String>,
  val doNotUseWhen: List<String>,
  val ethicalBoundary: String,
)

data class LimitationItem(
  val title: String?,
  val text: String,
)

data class LessonSourceItem(
  val sourceId: String,
  val title: String,
  val citation: String,
  val note: String?,
)

sealed interface LessonRenderBlock {
  data class OpeningHook(val text: String) : LessonRenderBlock

  data class Introduction(val text: String) : LessonRenderBlock

  data class EmbeddedStory(val resolution: StoryResolution) : LessonRenderBlock

  data class CentralQuestion(val question: String) : LessonRenderBlock

  data class StoryAnalysis(val blocks: List<StoryAnalysisBlock>) : LessonRenderBlock

  data class TeachingSections(val sections: List<TeachingSection>) : LessonRenderBlock

  data class SecondExamples(val examples: List<ExampleItem>) : LessonRenderBlock

  data class PracticalTechniques(val techniques: List<PracticalTechnique>) : LessonRenderBlock

  data class LimitationsAndMisconceptions(val items: List<LimitationItem>) : LessonRenderBlock

  data class KeyTakeaways(val takeaways: List<KeyTakeawayItem>) : LessonRenderBlock

  data class ReflectionQuestions(val questions: List<String>) : LessonRenderBlock

  data class Sources(val sources: List<LessonSourceItem>) : LessonRenderBlock

  data class UnsupportedBlock(val fieldKey: String) : LessonRenderBlock
}

data class LessonContent(
  val lessonId: String,
  val chapterId: String?,
  val stageId: String?,
  val lessonNumber: Int,
  val title: String,
  val subtitle: String,
  val estimatedMinutes: Int?,
  val language: String,
  val packageId: String,
  val isPackageActive: Boolean,
  val learningObjectives: List<String>,
  val storyResolution: StoryResolution,
  val orderedBlocks: List<LessonRenderBlock>,
  val unknownBlockKeys: List<String>,
)

data class ContentIntegrityResult(
  val isValid: Boolean,
  val packageActive: Boolean,
  val itemExists: Boolean,
  val relationshipsValid: Boolean,
  val storyResolved: Boolean,
  val issues: List<BilingualMessage>,
)

data class LessonProgressRecord(
  val lessonId: String,
  val packageId: String,
  val status: LessonProgressStatus,
  val lastOpenedAt: Long?,
  val completedAt: Long?,
  val readingPosition: Float,
  val updatedAt: Long,
  val isOrphaned: Boolean = false,
)

data class BookmarkRecord(
  val lessonId: String,
  val packageId: String,
  val titleSnapshot: String,
  val stageId: String?,
  val createdAt: Long,
)

data class PersonalNoteRecord(
  val id: Long,
  val lessonId: String,
  val packageId: String,
  val noteText: String,
  val createdAt: Long,
  val updatedAt: Long,
)

data class ReadingPositionRecord(
  val lessonId: String,
  val packageId: String,
  val scrollIndex: Int,
  val scrollOffset: Int,
  val progressFraction: Float,
  val updatedAt: Long,
)

data class LessonSummaryItem(
  val lessonId: String,
  val chapterId: String?,
  val chapterTitle: String?,
  val stageId: String?,
  val packageId: String,
  val orderNumber: Int,
  val title: String,
  val subtitle: String,
  val estimatedMinutes: Int?,
  val progressStatus: LessonProgressStatus,
  val readingPosition: Float,
  val lastOpenedAt: Long?,
  val completedAt: Long?,
  val hasStory: Boolean,
  val storyId: String?,
  val storyTitle: String?,
  val isBookmarked: Boolean,
  val notesCount: Int,
)

data class ChapterSummary(
  val chapter: ChapterContent,
  val lessons: List<LessonSummaryItem>,
  val completedLessonsCount: Int,
  val inProgressLessonsCount: Int,
  val progressFraction: Float,
)

data class LearningStageSummary(
  val stage: AscentStage,
  val part: PartContent?,
  val status: StageProgressStatus,
  val chaptersCount: Int,
  val lessonsCount: Int,
  val completedLessonsCount: Int,
  val inProgressLessonsCount: Int,
  val progressFraction: Float,
  val prerequisiteStageIds: List<String>,
)

data class LearningHomeData(
  val currentStage: LearningStageSummary?,
  val stages: List<LearningStageSummary>,
  val lastOpenedLesson: LessonSummaryItem?,
  val continueLesson: LessonSummaryItem?,
  val availableChapters: List<ChapterSummary>,
  val recentLessons: List<LessonSummaryItem>,
  val totalActiveLessons: Int,
  val completedLessonsCount: Int,
  val overallProgressFraction: Float,
  val hasActiveContent: Boolean,
  val bookmarksCount: Int,
  val notesCount: Int,
)

data class StageDetailData(
  val stage: AscentStage,
  val stageSummary: LearningStageSummary,
  val chapters: List<ChapterSummary>,
  val directLessons: List<LessonSummaryItem>,
)

data class ChapterDetailData(
  val chapter: ChapterContent,
  val stage: AscentStage?,
  val lessons: List<LessonSummaryItem>,
  val completedLessonsCount: Int,
  val progressFraction: Float,
  val previousChapterId: String?,
  val nextChapterId: String?,
)

data class LessonReaderData(
  val lesson: LessonContent,
  val chapter: ChapterContent?,
  val stage: AscentStage?,
  val integrity: ContentIntegrityResult,
  val progress: LessonProgressRecord?,
  val readingPosition: ReadingPositionRecord?,
  val isBookmarked: Boolean,
  val notes: List<PersonalNoteRecord>,
  val previousLessonId: String?,
  val nextLessonId: String?,
)

data class StoryViewerData(
  val resolution: StoryResolution,
  val timelineStories: List<StoryContent>,
  val previousStoryId: String?,
  val nextStoryId: String?,
  val relatedLessonId: String?,
  val relatedLessonTitle: String?,
)
