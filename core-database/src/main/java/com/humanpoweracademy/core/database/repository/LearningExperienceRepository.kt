package com.humanpoweracademy.core.database.repository

import com.humanpoweracademy.core.content.ContentItemType
import com.humanpoweracademy.core.coroutines.DispatcherProvider
import com.humanpoweracademy.core.database.HumanPowerDatabase
import com.humanpoweracademy.core.database.entity.BookmarkEntity
import com.humanpoweracademy.core.database.entity.ContentItemEntity
import com.humanpoweracademy.core.database.entity.ContentPackageEntity
import com.humanpoweracademy.core.database.entity.LessonProgressEntity
import com.humanpoweracademy.core.database.entity.PersonalNoteEntity
import com.humanpoweracademy.core.database.entity.ReadingPositionEntity
import com.humanpoweracademy.core.database.entity.ReadingPreferenceEntity
import com.humanpoweracademy.core.database.entity.UserContentProgressEntity
import com.humanpoweracademy.core.learning.BookmarkRecord
import com.humanpoweracademy.core.learning.ChapterContent
import com.humanpoweracademy.core.learning.ChapterDetailData
import com.humanpoweracademy.core.learning.ChapterSummary
import com.humanpoweracademy.core.learning.ContentIntegrityResult
import com.humanpoweracademy.core.learning.LearningContentParser
import com.humanpoweracademy.core.learning.LearningHomeData
import com.humanpoweracademy.core.learning.LearningStageSummary
import com.humanpoweracademy.core.learning.LessonContent
import com.humanpoweracademy.core.learning.LessonProgressRecord
import com.humanpoweracademy.core.learning.LessonProgressStatus
import com.humanpoweracademy.core.learning.LessonReaderData
import com.humanpoweracademy.core.learning.LessonSourceItem
import com.humanpoweracademy.core.learning.LessonSummaryItem
import com.humanpoweracademy.core.learning.PartContent
import com.humanpoweracademy.core.learning.PersonalNoteRecord
import com.humanpoweracademy.core.learning.ReadingContentWidth
import com.humanpoweracademy.core.learning.ReadingLineSpacing
import com.humanpoweracademy.core.learning.ReadingPositionRecord
import com.humanpoweracademy.core.learning.ReadingPreferences
import com.humanpoweracademy.core.learning.ReadingTextSize
import com.humanpoweracademy.core.learning.ReadingThemePreference
import com.humanpoweracademy.core.learning.StageDetailData
import com.humanpoweracademy.core.learning.StageProgressStatus
import com.humanpoweracademy.core.learning.StoryContent
import com.humanpoweracademy.core.learning.StoryIntegrityStatus
import com.humanpoweracademy.core.learning.StoryResolution
import com.humanpoweracademy.core.learning.StoryScenarioContext
import com.humanpoweracademy.core.learning.StoryViewerData
import com.humanpoweracademy.core.model.AscentStage
import com.humanpoweracademy.core.reference.BilingualMessage
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface LearningExperienceRepository {
  val homeDataFlow: Flow<LearningHomeData>
  val stagesFlow: Flow<List<LearningStageSummary>>
  val bookmarksFlow: Flow<List<BookmarkRecord>>
  val allNotesFlow: Flow<List<PersonalNoteRecord>>
  val readingPreferencesFlow: Flow<ReadingPreferences>

  fun observeStageDetail(stageId: String): Flow<StageDetailData?>

  fun observeChapterDetail(chapterId: String): Flow<ChapterDetailData?>

  fun observeLessonReader(lessonId: String): Flow<LessonReaderData?>

  fun observeStoryViewer(storyId: String? = null, lessonId: String? = null): Flow<StoryViewerData>

  suspend fun markLessonOpened(lessonId: String)

  suspend fun setLessonCompleted(lessonId: String, completed: Boolean)

  suspend fun updateReadingPosition(
    lessonId: String,
    scrollIndex: Int,
    scrollOffset: Int,
    progressFraction: Float,
  )

  suspend fun toggleBookmark(lessonId: String): Boolean

  suspend fun removeBookmark(lessonId: String)

  suspend fun addNote(lessonId: String, noteText: String): Long?

  suspend fun updateNote(noteId: Long, noteText: String)

  suspend fun deleteNote(noteId: Long)

  suspend fun updateReadingPreferences(transform: (ReadingPreferences) -> ReadingPreferences)
}

class RoomLearningExperienceRepository(
  database: HumanPowerDatabase,
  private val dispatchers: DispatcherProvider,
  private val contentParser: LearningContentParser = LearningContentParser(),
  private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : LearningExperienceRepository {

  private val packageDao = database.contentPackageDao()
  private val itemDao = database.contentItemDao()
  private val lessonProgressDao = database.lessonProgressDao()
  private val userProgressDao = database.userContentProgressDao()
  private val bookmarkDao = database.bookmarkDao()
  private val noteDao = database.personalNoteDao()
  private val readingPositionDao = database.readingPositionDao()
  private val readingPreferenceDao = database.readingPreferenceDao()

  private val lessonCache = ConcurrentHashMap<String, CachedLesson>()
  private val partCache = ConcurrentHashMap<String, CachedPart>()
  private val chapterCache = ConcurrentHashMap<String, CachedChapter>()

  private data class CachedLesson(val cacheKey: String, val content: LessonContent)

  private data class CachedPart(val cacheKey: String, val content: PartContent)

  private data class CachedChapter(val cacheKey: String, val content: ChapterContent)

  private data class CurriculumIndex(
    val packagesById: Map<String, ContentPackageEntity>,
    val partsByStageId: Map<String, PartContent>,
    val chapters: List<ChapterContent>,
    val chaptersById: Map<String, ChapterContent>,
    val lessons: List<LessonContent>,
    val lessonsById: Map<String, LessonContent>,
    val allStories: List<StoryContent>,
    val storiesById: Map<String, StoryContent>,
    val progressByLessonId: Map<String, LessonProgressRecord>,
    val bookmarksByLessonId: Map<String, BookmarkRecord>,
    val notesByLessonId: Map<String, List<PersonalNoteRecord>>,
    val positionsByLessonId: Map<String, ReadingPositionRecord>,
  )

  private val curriculumBaseFlow: Flow<CurriculumIndex> =
    combine(
      packageDao.observeAllPackages(),
      itemDao.observeAllItems(),
      lessonProgressDao.observeAllLessonProgress(),
      bookmarkDao.observeAllBookmarks(),
      noteDao.observeAllNotes(),
      readingPositionDao.observeAllPositions(),
    ) { values ->
      @Suppress("UNCHECKED_CAST")
      val packages = values[0] as List<ContentPackageEntity>
      @Suppress("UNCHECKED_CAST")
      val items = values[1] as List<ContentItemEntity>
      @Suppress("UNCHECKED_CAST")
      val progressEntities = values[2] as List<LessonProgressEntity>
      @Suppress("UNCHECKED_CAST")
      val bookmarkEntities = values[3] as List<BookmarkEntity>
      @Suppress("UNCHECKED_CAST")
      val noteEntities = values[4] as List<PersonalNoteEntity>
      @Suppress("UNCHECKED_CAST")
      val positionEntities = values[5] as List<ReadingPositionEntity>

      buildCurriculumIndex(
        packages = packages,
        items = items,
        progressEntities = progressEntities,
        bookmarkEntities = bookmarkEntities,
        noteEntities = noteEntities,
        positionEntities = positionEntities,
      )
    }.flowOn(dispatchers.default)

  override val stagesFlow: Flow<List<LearningStageSummary>> =
    curriculumBaseFlow.map { index -> buildStageSummaries(index) }.flowOn(dispatchers.default)

  override val homeDataFlow: Flow<LearningHomeData> =
    curriculumBaseFlow
      .map { index ->
        val stages = buildStageSummaries(index)
        val allActiveChapters = buildChapterSummaries(index, stageIdFilter = null)
        val allActiveLessons =
          index.lessons
            .sortedWith(
              compareBy<LessonContent> { AscentStage.fromStableId(it.stageId)?.orderIndex ?: Int.MAX_VALUE }
                .thenBy { index.chaptersById[it.chapterId]?.chapterNumber ?: Int.MAX_VALUE }
                .thenBy { it.lessonNumber }
            )
            .map { toLessonSummary(it, index) }

        val recentLessons =
          allActiveLessons
            .filter { it.lastOpenedAt != null }
            .sortedByDescending { it.lastOpenedAt ?: 0L }
            .take(5)

        val lastOpened = recentLessons.firstOrNull()
        val continueLesson =
          lastOpened?.takeIf { it.progressStatus != LessonProgressStatus.COMPLETED }
            ?: allActiveLessons.firstOrNull { it.progressStatus == LessonProgressStatus.IN_PROGRESS }
            ?: allActiveLessons.firstOrNull { it.progressStatus == LessonProgressStatus.NOT_STARTED }
            ?: lastOpened

        val currentStage =
          lastOpened?.stageId?.let { sId -> stages.firstOrNull { it.stage.stableId == sId } }
            ?: stages.firstOrNull { it.status == StageProgressStatus.IN_PROGRESS }
            ?: stages.firstOrNull { it.status == StageProgressStatus.AVAILABLE }
            ?: stages.firstOrNull()

        val totalLessons = allActiveLessons.size
        val completedLessons =
          allActiveLessons.count { it.progressStatus == LessonProgressStatus.COMPLETED }
        val overallProgress =
          if (totalLessons == 0) 0f else completedLessons.toFloat() / totalLessons.toFloat()

        LearningHomeData(
          currentStage = currentStage,
          stages = stages,
          lastOpenedLesson = lastOpened,
          continueLesson = continueLesson,
          availableChapters = allActiveChapters,
          recentLessons = recentLessons,
          totalActiveLessons = totalLessons,
          completedLessonsCount = completedLessons,
          overallProgressFraction = overallProgress,
          hasActiveContent = totalLessons > 0 || allActiveChapters.isNotEmpty(),
          bookmarksCount = index.bookmarksByLessonId.size,
          notesCount = index.notesByLessonId.values.sumOf { it.size },
        )
      }
      .flowOn(dispatchers.default)

  override val bookmarksFlow: Flow<List<BookmarkRecord>> =
    bookmarkDao.observeAllBookmarks().map { list -> list.map { it.toRecord() } }

  override val allNotesFlow: Flow<List<PersonalNoteRecord>> =
    noteDao.observeAllNotes().map { list -> list.map { it.toRecord() } }

  override val readingPreferencesFlow: Flow<ReadingPreferences> =
    readingPreferenceDao.observeReadingPreferences().map { entity ->
      entity?.toDomain() ?: ReadingPreferences()
    }

  override fun observeStageDetail(stageId: String): Flow<StageDetailData?> =
    curriculumBaseFlow
      .map { index ->
        val stage = AscentStage.fromStableId(stageId) ?: return@map null
        val stages = buildStageSummaries(index)
        val stageSummary = stages.first { it.stage == stage }
        val chapters = buildChapterSummaries(index, stageIdFilter = stageId)
        val chapterIds = chapters.map { it.chapter.chapterId }.toSet()
        val directLessons =
          index.lessons
            .filter { it.stageId == stageId && (it.chapterId == null || it.chapterId !in chapterIds) }
            .sortedBy { it.lessonNumber }
            .map { toLessonSummary(it, index) }

        StageDetailData(
          stage = stage,
          stageSummary = stageSummary,
          chapters = chapters,
          directLessons = directLessons,
        )
      }
      .flowOn(dispatchers.default)

  override fun observeChapterDetail(chapterId: String): Flow<ChapterDetailData?> =
    curriculumBaseFlow
      .map { index ->
        val chapter = index.chaptersById[chapterId] ?: return@map null
        val summary = buildChapterSummary(chapter, index)
        val stageChapters =
          index.chapters
            .filter { it.stageId == chapter.stageId }
            .sortedBy { it.chapterNumber }
        val idx = stageChapters.indexOfFirst { it.chapterId == chapterId }
        val prevId = if (idx > 0) stageChapters[idx - 1].chapterId else null
        val nextId = if (idx in 0 until stageChapters.lastIndex) stageChapters[idx + 1].chapterId else null

        ChapterDetailData(
          chapter = chapter,
          stage = AscentStage.fromStableId(chapter.stageId),
          lessons = summary.lessons,
          completedLessonsCount = summary.completedLessonsCount,
          progressFraction = summary.progressFraction,
          previousChapterId = prevId,
          nextChapterId = nextId,
        )
      }
      .flowOn(dispatchers.default)

  override fun observeLessonReader(lessonId: String): Flow<LessonReaderData?> =
    curriculumBaseFlow
      .map { index ->
        val lesson = index.lessonsById[lessonId] ?: return@map null
        val chapter = lesson.chapterId?.let { index.chaptersById[it] }
        val stage = AscentStage.fromStableId(lesson.stageId ?: chapter?.stageId)
        val integrity = evaluateLessonIntegrity(lesson, chapter, index)

        val chapterLessons =
          if (chapter != null) {
            val orderIds = chapter.lessonIds
            val lessonsInChapter = index.lessons.filter { it.chapterId == chapter.chapterId }
            if (orderIds.isNotEmpty()) {
              val byId = lessonsInChapter.associateBy { it.lessonId }
              val inOrder = orderIds.mapNotNull { byId[it] }
              val extras = lessonsInChapter.filter { it.lessonId !in orderIds }.sortedBy { it.lessonNumber }
              inOrder + extras
            } else {
              lessonsInChapter.sortedBy { it.lessonNumber }
            }
          } else {
            index.lessons.filter { it.stageId == lesson.stageId }.sortedBy { it.lessonNumber }
          }

        val currentIdx = chapterLessons.indexOfFirst { it.lessonId == lessonId }
        val prevLessonId = if (currentIdx > 0) chapterLessons[currentIdx - 1].lessonId else null
        val nextLessonId =
          if (currentIdx in 0 until chapterLessons.lastIndex) chapterLessons[currentIdx + 1].lessonId
          else null

        LessonReaderData(
          lesson = lesson,
          chapter = chapter,
          stage = stage,
          integrity = integrity,
          progress = index.progressByLessonId[lessonId],
          readingPosition = index.positionsByLessonId[lessonId],
          isBookmarked = index.bookmarksByLessonId.containsKey(lessonId),
          notes = index.notesByLessonId[lessonId].orEmpty(),
          previousLessonId = prevLessonId,
          nextLessonId = nextLessonId,
        )
      }
      .flowOn(dispatchers.default)

  override fun observeStoryViewer(storyId: String?, lessonId: String?): Flow<StoryViewerData> =
    curriculumBaseFlow
      .map { index ->
        val timeline = sortStoriesChronologically(index.allStories, index)
        val lesson = lessonId?.let { index.lessonsById[it] }

        val resolution: StoryResolution =
          when {
            storyId != null -> {
              val matched = index.storiesById[storyId]
              if (matched != null) {
                StoryResolution(status = StoryIntegrityStatus.VALID, story = matched)
              } else {
                StoryResolution(
                  status = StoryIntegrityStatus.BROKEN_REFERENCE,
                  story = null,
                  brokenReferenceId = storyId,
                  issueMessage =
                    BilingualMessage(
                      fa = "داستان با شناسه «$storyId» در بسته‌های فعال پیدا نشد یا ارجاع آن معیوب است.",
                      en = "Story '$storyId' could not be resolved in active content packages.",
                    ),
                )
              }
            }
            lesson != null -> lesson.storyResolution
            timeline.isNotEmpty() ->
              StoryResolution(status = StoryIntegrityStatus.VALID, story = timeline.first())
            else -> StoryResolution(status = StoryIntegrityStatus.NO_STORY, story = null)
          }

        val resolvedStory = resolution.story
        val prevStoryId =
          resolvedStory?.continuity?.previousStoryId
            ?: resolvedStory?.let { current ->
              val idx = timeline.indexOfFirst { it.storyId == current.storyId }
              if (idx > 0) timeline[idx - 1].storyId else null
            }
        val nextStoryId =
          resolvedStory?.continuity?.nextStoryId
            ?: resolvedStory?.let { current ->
              val idx = timeline.indexOfFirst { it.storyId == current.storyId }
              if (idx in 0 until timeline.lastIndex) timeline[idx + 1].storyId else null
            }

        val ownerLessonId = resolvedStory?.lessonId ?: lesson?.lessonId
        val ownerLessonTitle = resolvedStory?.lessonTitle ?: lesson?.title

        StoryViewerData(
          resolution = resolution,
          timelineStories = timeline,
          previousStoryId = prevStoryId,
          nextStoryId = nextStoryId,
          relatedLessonId = ownerLessonId,
          relatedLessonTitle = ownerLessonTitle,
        )
      }
      .flowOn(dispatchers.default)

  override suspend fun markLessonOpened(lessonId: String) {
    withContext(dispatchers.io) {
      val item = itemDao.getAllItemsOnce().firstOrNull { it.contentId == lessonId } ?: return@withContext
      val now = nowProvider()
      val existing = lessonProgressDao.getLessonProgressOnce(lessonId)
      val newStatus =
        when (LessonProgressStatus.fromStorageKey(existing?.status)) {
          LessonProgressStatus.COMPLETED -> LessonProgressStatus.COMPLETED
          LessonProgressStatus.IN_PROGRESS, LessonProgressStatus.NOT_STARTED -> LessonProgressStatus.IN_PROGRESS
        }
      lessonProgressDao.upsertLessonProgress(
        LessonProgressEntity(
          lessonId = lessonId,
          packageId = item.packageId,
          status = newStatus.storageKey,
          lastOpenedAt = now,
          completedAt = existing?.completedAt,
          readingPosition = existing?.readingPosition ?: 0f,
          updatedAt = now,
          isOrphaned = false,
        )
      )
      syncUserContentProgress(
        lessonId = lessonId,
        status = newStatus,
        existingNote = userProgressDao.getProgressForContentIds(listOf(lessonId)).firstOrNull()?.noteText,
        now = now,
      )
    }
  }

  override suspend fun setLessonCompleted(lessonId: String, completed: Boolean) {
    withContext(dispatchers.io) {
      val item = itemDao.getAllItemsOnce().firstOrNull { it.contentId == lessonId }
      val packageId =
        item?.packageId ?: lessonProgressDao.getLessonProgressOnce(lessonId)?.packageId ?: return@withContext
      val now = nowProvider()
      val existing = lessonProgressDao.getLessonProgressOnce(lessonId)
      val newStatus = if (completed) LessonProgressStatus.COMPLETED else LessonProgressStatus.IN_PROGRESS
      lessonProgressDao.upsertLessonProgress(
        LessonProgressEntity(
          lessonId = lessonId,
          packageId = packageId,
          status = newStatus.storageKey,
          lastOpenedAt = existing?.lastOpenedAt ?: now,
          completedAt = if (completed) now else null,
          readingPosition = if (completed) 1f else (existing?.readingPosition ?: 0f),
          updatedAt = now,
          isOrphaned = false,
        )
      )
      syncUserContentProgress(
        lessonId = lessonId,
        status = newStatus,
        existingNote = userProgressDao.getProgressForContentIds(listOf(lessonId)).firstOrNull()?.noteText,
        now = now,
      )
    }
  }

  override suspend fun updateReadingPosition(
    lessonId: String,
    scrollIndex: Int,
    scrollOffset: Int,
    progressFraction: Float,
  ) {
    withContext(dispatchers.io) {
      val clamped = progressFraction.coerceIn(0f, 1f)
      val existingPos = readingPositionDao.getPositionOnce(lessonId)
      val packageId =
        existingPos?.packageId
          ?: itemDao.getAllItemsOnce().firstOrNull { it.contentId == lessonId }?.packageId
          ?: return@withContext
      val now = nowProvider()
      readingPositionDao.upsertPosition(
        ReadingPositionEntity(
          lessonId = lessonId,
          packageId = packageId,
          scrollIndex = scrollIndex.coerceAtLeast(0),
          scrollOffset = scrollOffset.coerceAtLeast(0),
          progressFraction = clamped,
          updatedAt = now,
        )
      )
      val existingProg = lessonProgressDao.getLessonProgressOnce(lessonId)
      if (existingProg != null) {
        lessonProgressDao.upsertLessonProgress(
          existingProg.copy(
            readingPosition = maxOf(existingProg.readingPosition, clamped),
            updatedAt = now,
          )
        )
      }
    }
  }

  override suspend fun toggleBookmark(lessonId: String): Boolean =
    withContext(dispatchers.io) {
      val existing = bookmarkDao.getBookmarkOnce(lessonId)
      if (existing != null) {
        bookmarkDao.deleteBookmark(lessonId)
        false
      } else {
        val item = itemDao.getAllItemsOnce().firstOrNull { it.contentId == lessonId }
        val now = nowProvider()
        bookmarkDao.upsertBookmark(
          BookmarkEntity(
            lessonId = lessonId,
            packageId = item?.packageId ?: "unknown",
            titleSnapshot = item?.title ?: lessonId,
            stageId = item?.stageId,
            createdAt = now,
          )
        )
        true
      }
    }

  override suspend fun removeBookmark(lessonId: String) {
    withContext(dispatchers.io) { bookmarkDao.deleteBookmark(lessonId) }
  }

  override suspend fun addNote(lessonId: String, noteText: String): Long? =
    withContext(dispatchers.io) {
      val trimmed = noteText.trim()
      if (trimmed.isEmpty()) return@withContext null
      val item = itemDao.getAllItemsOnce().firstOrNull { it.contentId == lessonId }
      val now = nowProvider()
      noteDao.insertNote(
        PersonalNoteEntity(
          lessonId = lessonId,
          packageId = item?.packageId ?: "unknown",
          noteText = trimmed,
          createdAt = now,
          updatedAt = now,
        )
      )
    }

  override suspend fun updateNote(noteId: Long, noteText: String) {
    withContext(dispatchers.io) {
      val trimmed = noteText.trim()
      if (trimmed.isNotEmpty()) {
        noteDao.updateNoteText(noteId = noteId, noteText = trimmed, updatedAt = nowProvider())
      }
    }
  }

  override suspend fun deleteNote(noteId: Long) {
    withContext(dispatchers.io) { noteDao.deleteNoteById(noteId) }
  }

  override suspend fun updateReadingPreferences(transform: (ReadingPreferences) -> ReadingPreferences) {
    withContext(dispatchers.io) {
      val current = readingPreferenceDao.getReadingPreferencesOnce()?.toDomain() ?: ReadingPreferences()
      val updated = transform(current).copy(updatedAt = nowProvider())
      readingPreferenceDao.upsertReadingPreferences(
        ReadingPreferenceEntity(
          id = ReadingPreferenceEntity.SINGLETON_ID,
          textSize = updated.textSize.storageKey,
          lineSpacing = updated.lineSpacing.storageKey,
          readingTheme = updated.readingTheme.storageKey,
          contentWidth = updated.contentWidth.storageKey,
          updatedAt = updated.updatedAt,
        )
      )
    }
  }

  private suspend fun syncUserContentProgress(
    lessonId: String,
    status: LessonProgressStatus,
    existingNote: String?,
    now: Long,
  ) {
    userProgressDao.upsertProgress(
      UserContentProgressEntity(
        contentId = lessonId,
        itemType = ContentItemType.LESSON.name,
        progressState = status.storageKey,
        noteText = existingNote,
        scorePercent = if (status == LessonProgressStatus.COMPLETED) 100 else null,
        isOrphaned = false,
        updatedAt = now,
      )
    )
  }

  private fun buildCurriculumIndex(
    packages: List<ContentPackageEntity>,
    items: List<ContentItemEntity>,
    progressEntities: List<LessonProgressEntity>,
    bookmarkEntities: List<BookmarkEntity>,
    noteEntities: List<PersonalNoteEntity>,
    positionEntities: List<ReadingPositionEntity>,
  ): CurriculumIndex {
    val packagesById = packages.associateBy { it.packageId }
    val activeItems =
      items.filter { packagesById[it.packageId]?.activeStatus == true }

    val sourcesById =
      activeItems
        .filter { it.itemType == ContentItemType.SOURCE.name }
        .associate { item ->
          item.contentId to
            contentParser.parseSourceItem(
              contentId = item.contentId,
              rawJsonObject = item.rawJsonObject,
              fallbackTitle = item.title,
              fallbackDescription = item.description,
            )
        }
    val sourcesSignature = sourcesById.keys.sorted().joinToString(",")

    val scenarioContextsByLessonId =
      activeItems
        .filter { it.itemType == ContentItemType.SCENARIO.name && it.parentId != null }
        .groupBy { it.parentId!! }
        .mapValues { (_, list) ->
          list.mapNotNull { item ->
            contentParser.parseScenarioContext(
              contentId = item.contentId,
              rawJsonObject = item.rawJsonObject,
              fallbackTitle = item.title,
              fallbackDescription = item.description,
            )
          }
        }

    val partsByStageId = linkedMapOf<String, PartContent>()
    activeItems
      .filter { it.itemType == ContentItemType.PART.name }
      .forEach { entity ->
        val isActive = packagesById[entity.packageId]?.activeStatus == true
        val key = "${entity.checksum}|$isActive"
        val parsed =
          partCache[entity.contentId]?.takeIf { it.cacheKey == key }?.content
            ?: contentParser.parsePart(
              contentId = entity.contentId,
              packageId = entity.packageId,
              isPackageActive = isActive,
              orderNumber = entity.orderNumber,
              fallbackTitle = entity.title,
              fallbackDescription = entity.description,
              rawJsonObject = entity.rawJsonObject,
            ).also { partCache[entity.contentId] = CachedPart(key, it) }
        val stageKey = entity.stageId ?: parsed.partId
        partsByStageId[stageKey] = parsed
      }

    val chapters =
      activeItems
        .filter { it.itemType == ContentItemType.CHAPTER.name }
        .map { entity ->
          val isActive = packagesById[entity.packageId]?.activeStatus == true
          val key = "${entity.checksum}|$isActive"
          chapterCache[entity.contentId]?.takeIf { it.cacheKey == key }?.content
            ?: contentParser.parseChapter(
              contentId = entity.contentId,
              packageId = entity.packageId,
              isPackageActive = isActive,
              parentId = entity.parentId,
              stageId = entity.stageId,
              orderNumber = entity.orderNumber,
              fallbackTitle = entity.title,
              fallbackDescription = entity.description,
              rawJsonObject = entity.rawJsonObject,
            ).also { chapterCache[entity.contentId] = CachedChapter(key, it) }
        }
        .sortedWith(
          compareBy<ChapterContent> { AscentStage.fromStableId(it.stageId)?.orderIndex ?: Int.MAX_VALUE }
            .thenBy { it.chapterNumber }
            .thenBy { it.chapterId }
        )
    val chaptersById = chapters.associateBy { it.chapterId }

    val lessonEntities = activeItems.filter { it.itemType == ContentItemType.LESSON.name }

    // First pass for standalone/inline stories across all active lessons so cross-references resolve
    val preliminaryStoriesById = linkedMapOf<String, StoryContent>()
    lessonEntities.forEach { entity ->
      val pkg = packagesById[entity.packageId]
      val obj = contentParser.parseObject(entity.rawJsonObject)
      val storyEl = obj?.get("story")
      val lessonId = obj?.let { entity.contentId } ?: entity.contentId
      val parsedStory =
        contentParser.parseInlineOrStandaloneStory(
          storyElement = storyEl,
          lessonId = lessonId,
          lessonTitle = entity.title,
          chapterId = entity.parentId,
          stageId = entity.stageId,
          language = pkg?.language ?: "fa",
          isPackageActive = pkg?.activeStatus == true,
          scenarioContexts = scenarioContextsByLessonId[lessonId].orEmpty(),
        )
      if (parsedStory != null) {
        preliminaryStoriesById[parsedStory.storyId] = parsedStory
      }
    }

    val lessons =
      lessonEntities.map { entity ->
        val pkg = packagesById[entity.packageId]
        val isActive = pkg?.activeStatus == true
        val scenarioSig = scenarioContextsByLessonId[entity.contentId].orEmpty().joinToString(",") { it.scenarioId }
        val key = "${entity.checksum}|$isActive|$sourcesSignature|${preliminaryStoriesById.keys.size}|$scenarioSig"
        lessonCache[entity.contentId]?.takeIf { it.cacheKey == key }?.content
          ?: contentParser.parseLesson(
            contentId = entity.contentId,
            packageId = entity.packageId,
            isPackageActive = isActive,
            parentId = entity.parentId,
            stageId = entity.stageId,
            orderNumber = entity.orderNumber,
            language = pkg?.language ?: "fa",
            fallbackTitle = entity.title,
            fallbackSubtitle = entity.description,
            rawJsonObject = entity.rawJsonObject,
            sourcesById = sourcesById,
            storiesById = preliminaryStoriesById,
            scenarioContextsByLessonId = scenarioContextsByLessonId,
          ).also { lessonCache[entity.contentId] = CachedLesson(key, it) }
      }
    val lessonsById = lessons.associateBy { it.lessonId }

    val allStories = preliminaryStoriesById.values.toList()

    return CurriculumIndex(
      packagesById = packagesById,
      partsByStageId = partsByStageId,
      chapters = chapters,
      chaptersById = chaptersById,
      lessons = lessons,
      lessonsById = lessonsById,
      allStories = allStories,
      storiesById = preliminaryStoriesById,
      progressByLessonId = progressEntities.associateBy({ it.lessonId }, { it.toRecord() }),
      bookmarksByLessonId = bookmarkEntities.associateBy({ it.lessonId }, { it.toRecord() }),
      notesByLessonId = noteEntities.map { it.toRecord() }.groupBy { it.lessonId },
      positionsByLessonId = positionEntities.associateBy({ it.lessonId }, { it.toRecord() }),
    )
  }

  private fun buildStageSummaries(index: CurriculumIndex): List<LearningStageSummary> {
    val preliminaryByStage =
      AscentStage.entries.associateWith { stage ->
        val part = index.partsByStageId[stage.stableId]
        val stageChapters = index.chapters.filter { it.stageId == stage.stableId }
        val stageLessons = index.lessons.filter { it.stageId == stage.stableId }
        val completed =
          stageLessons.count {
            index.progressByLessonId[it.lessonId]?.status == LessonProgressStatus.COMPLETED
          }
        val inProgress =
          stageLessons.count {
            index.progressByLessonId[it.lessonId]?.status == LessonProgressStatus.IN_PROGRESS
          }
        val fraction =
          if (stageLessons.isEmpty()) 0f else completed.toFloat() / stageLessons.size.toFloat()

        val baseStatus =
          when {
            stageLessons.isEmpty() && stageChapters.isEmpty() -> StageProgressStatus.NOT_AVAILABLE
            stageLessons.isNotEmpty() && completed == stageLessons.size -> StageProgressStatus.COMPLETED
            completed > 0 || inProgress > 0 -> StageProgressStatus.IN_PROGRESS
            else -> StageProgressStatus.AVAILABLE
          }

        LearningStageSummary(
          stage = stage,
          part = part,
          status = baseStatus,
          chaptersCount = stageChapters.size,
          lessonsCount = stageLessons.size,
          completedLessonsCount = completed,
          inProgressLessonsCount = inProgress,
          progressFraction = fraction,
          prerequisiteStageIds = part?.prerequisiteStageIds.orEmpty(),
        )
      }

    // Apply LOCKED status ONLY when explicit prerequisites exist in imported metadata
    return AscentStage.entries.map { stage ->
      val current = preliminaryByStage.getValue(stage)
      val hasUnmetPrereq =
        current.prerequisiteStageIds.any { prereqId ->
          val prereqStage = AscentStage.fromStableId(prereqId)
          val prereqSummary = prereqStage?.let { preliminaryByStage[it] }
          prereqSummary?.status != StageProgressStatus.COMPLETED
        }
      if (hasUnmetPrereq) current.copy(status = StageProgressStatus.LOCKED) else current
    }
  }

  private fun buildChapterSummaries(
    index: CurriculumIndex,
    stageIdFilter: String?,
  ): List<ChapterSummary> {
    val filtered =
      if (stageIdFilter == null) index.chapters
      else index.chapters.filter { it.stageId == stageIdFilter }
    return filtered.map { buildChapterSummary(it, index) }
  }

  private fun buildChapterSummary(
    chapter: ChapterContent,
    index: CurriculumIndex,
  ): ChapterSummary {
    val chapterLessons = index.lessons.filter { it.chapterId == chapter.chapterId }
    val ordered =
      if (chapter.lessonIds.isNotEmpty()) {
        val byId = chapterLessons.associateBy { it.lessonId }
        val inList = chapter.lessonIds.mapNotNull { byId[it] }
        val remaining = chapterLessons.filter { it.lessonId !in chapter.lessonIds }.sortedBy { it.lessonNumber }
        inList + remaining
      } else {
        chapterLessons.sortedBy { it.lessonNumber }
      }

    val lessonItems = ordered.map { toLessonSummary(it, index) }
    val completed = lessonItems.count { it.progressStatus == LessonProgressStatus.COMPLETED }
    val inProgress = lessonItems.count { it.progressStatus == LessonProgressStatus.IN_PROGRESS }
    val fraction = if (lessonItems.isEmpty()) 0f else completed.toFloat() / lessonItems.size.toFloat()
    return ChapterSummary(
      chapter = chapter,
      lessons = lessonItems,
      completedLessonsCount = completed,
      inProgressLessonsCount = inProgress,
      progressFraction = fraction,
    )
  }

  private fun toLessonSummary(
    lesson: LessonContent,
    index: CurriculumIndex,
  ): LessonSummaryItem {
    val prog = index.progressByLessonId[lesson.lessonId]
    val pos = index.positionsByLessonId[lesson.lessonId]
    val story = lesson.storyResolution.story
    return LessonSummaryItem(
      lessonId = lesson.lessonId,
      chapterId = lesson.chapterId,
      chapterTitle = lesson.chapterId?.let { index.chaptersById[it]?.title },
      stageId = lesson.stageId,
      packageId = lesson.packageId,
      orderNumber = lesson.lessonNumber,
      title = lesson.title,
      subtitle = lesson.subtitle,
      estimatedMinutes = lesson.estimatedMinutes,
      progressStatus = prog?.status ?: LessonProgressStatus.NOT_STARTED,
      readingPosition = pos?.progressFraction ?: prog?.readingPosition ?: 0f,
      lastOpenedAt = prog?.lastOpenedAt,
      completedAt = prog?.completedAt,
      hasStory = story != null,
      storyId = story?.storyId,
      storyTitle = story?.title,
      isBookmarked = index.bookmarksByLessonId.containsKey(lesson.lessonId),
      notesCount = index.notesByLessonId[lesson.lessonId].orEmpty().size,
    )
  }

  private fun evaluateLessonIntegrity(
    lesson: LessonContent,
    chapter: ChapterContent?,
    index: CurriculumIndex,
  ): ContentIntegrityResult {
    val issues = mutableListOf<BilingualMessage>()
    val pkgActive = index.packagesById[lesson.packageId]?.activeStatus == true
    if (!pkgActive) {
      issues +=
        BilingualMessage(
          fa = "بسته محتوایی این درس («${lesson.packageId}») غیرفعال است.",
          en = "The content package ('${lesson.packageId}') for this lesson is inactive.",
        )
    }

    val relationshipsValid =
      (lesson.chapterId == null || chapter != null) &&
        (lesson.stageId == null || AscentStage.fromStableId(lesson.stageId) != null)
    if (!relationshipsValid) {
      issues +=
        BilingualMessage(
          fa = "پیوند این درس با فصل یا مرحله متناظر در بسته‌های فعال کامل نیست.",
          en = "Lesson chapter or Ascent stage link could not be verified in active packages.",
        )
    }

    val storyOk =
      lesson.storyResolution.status == StoryIntegrityStatus.VALID ||
        lesson.storyResolution.status == StoryIntegrityStatus.NO_STORY
    if (!storyOk) {
      lesson.storyResolution.issueMessage?.let { issues += it }
    }

    return ContentIntegrityResult(
      isValid = issues.isEmpty(),
      packageActive = pkgActive,
      itemExists = true,
      relationshipsValid = relationshipsValid,
      storyResolved = storyOk,
      issues = issues,
    )
  }

  private fun sortStoriesChronologically(
    stories: List<StoryContent>,
    index: CurriculumIndex,
  ): List<StoryContent> {
    if (stories.size <= 1) return stories
    return stories.sortedWith(
      compareBy<StoryContent> { it.continuity.sequenceNumber ?: Int.MAX_VALUE }
        .thenBy { AscentStage.fromStableId(it.stageId)?.orderIndex ?: Int.MAX_VALUE }
        .thenBy { it.chapterId?.let { chId -> index.chaptersById[chId]?.chapterNumber } ?: Int.MAX_VALUE }
        .thenBy { it.lessonId?.let { lId -> index.lessonsById[lId]?.lessonNumber } ?: Int.MAX_VALUE }
        .thenBy { it.storyId }
    )
  }
}

private fun LessonProgressEntity.toRecord(): LessonProgressRecord =
  LessonProgressRecord(
    lessonId = lessonId,
    packageId = packageId,
    status = LessonProgressStatus.fromStorageKey(status),
    lastOpenedAt = lastOpenedAt,
    completedAt = completedAt,
    readingPosition = readingPosition,
    updatedAt = updatedAt,
    isOrphaned = isOrphaned,
  )

private fun BookmarkEntity.toRecord(): BookmarkRecord =
  BookmarkRecord(
    lessonId = lessonId,
    packageId = packageId,
    titleSnapshot = titleSnapshot,
    stageId = stageId,
    createdAt = createdAt,
  )

private fun PersonalNoteEntity.toRecord(): PersonalNoteRecord =
  PersonalNoteRecord(
    id = id,
    lessonId = lessonId,
    packageId = packageId,
    noteText = noteText,
    createdAt = createdAt,
    updatedAt = updatedAt,
  )

private fun ReadingPositionEntity.toRecord(): ReadingPositionRecord =
  ReadingPositionRecord(
    lessonId = lessonId,
    packageId = packageId,
    scrollIndex = scrollIndex,
    scrollOffset = scrollOffset,
    progressFraction = progressFraction,
    updatedAt = updatedAt,
  )

private fun ReadingPreferenceEntity.toDomain(): ReadingPreferences =
  ReadingPreferences(
    textSize = ReadingTextSize.fromStorageKey(textSize),
    lineSpacing = ReadingLineSpacing.fromStorageKey(lineSpacing),
    readingTheme = ReadingThemePreference.fromStorageKey(readingTheme),
    contentWidth = ReadingContentWidth.fromStorageKey(contentWidth),
    updatedAt = updatedAt,
  )
