package eu.kanade.tachiyomi.ui.reader

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.entries.manga.model.readerOrientation
import eu.kanade.domain.track.auto.AutoTrackStart
import eu.kanade.presentation.reader.ReaderNavigationOverlay
import eu.kanade.presentation.reader.ReaderNavigationOverlayState
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.data.library.MergedChapters
import eu.kanade.tachiyomi.data.library.MergedEntryStore
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.novel.LocalNovelSource
import eu.kanade.tachiyomi.source.novel.NovelSource
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.reader.novel.NovelBrightnessAndColor
import eu.kanade.tachiyomi.ui.reader.novel.NovelChapterLink
import eu.kanade.tachiyomi.ui.reader.novel.NovelChapterLinkMenu
import eu.kanade.tachiyomi.ui.reader.novel.NovelColorFilterSettings
import eu.kanade.tachiyomi.ui.reader.novel.NovelPagePaddingBottom
import eu.kanade.tachiyomi.ui.reader.novel.NovelPagePaddingTop
import eu.kanade.tachiyomi.ui.reader.novel.NovelPagedPreferences
import eu.kanade.tachiyomi.ui.reader.novel.NovelPagedSettings
import eu.kanade.tachiyomi.ui.reader.novel.NovelPager
import eu.kanade.tachiyomi.ui.reader.novel.NovelPagination
import eu.kanade.tachiyomi.ui.reader.novel.NovelParagraphPadding
import eu.kanade.tachiyomi.ui.reader.novel.NovelSkipSettings
import eu.kanade.tachiyomi.ui.reader.novel.novelChapterLink
import eu.kanade.tachiyomi.ui.reader.novel.novelChapterToDelete
import eu.kanade.tachiyomi.ui.reader.novel.novelNavigation
import eu.kanade.tachiyomi.ui.reader.novel.novelNeighbour
import eu.kanade.tachiyomi.ui.reader.novel.novelPageColors
import eu.kanade.tachiyomi.ui.reader.novel.novelReadingIds
import eu.kanade.tachiyomi.ui.reader.novel.rememberNovelPages
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.viewer.ViewerNavigation
import eu.kanade.tachiyomi.ui.reader.viewer.navigation.DisabledNavigation
import eu.kanade.tachiyomi.util.chapter.removeDuplicates
import eu.kanade.tachiyomi.util.view.setComposeContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.app.di.AppGraph
import mihon.core.metro.metroGraph
import org.jsoup.Jsoup
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.history.manga.model.MangaHistoryUpdate
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.i18n.MR
import tachiyomi.i18n.tail.TLMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.source.local.entries.manga.isLocal
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class NovelReaderActivity : BaseActivity() {

    private val graph: AppGraph by lazy { metroGraph() }

    companion object {
        private const val EXTRA_MANGA_ID = "manga"
        private const val EXTRA_CHAPTER_ID = "chapter"

        fun newIntent(context: Context, mangaId: Long, chapterId: Long): Intent {
            return Intent(context, NovelReaderActivity::class.java).apply {
                putExtra(EXTRA_MANGA_ID, mangaId)
                putExtra(EXTRA_CHAPTER_ID, chapterId)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }

    private enum class NovelTheme(
        val label: StringResource,
        val background: Color,
        val text: Color,
        val barSurface: Color,
        val barText: Color,
        val ttsHighlight: Color,
    ) {
        LIGHT(
            label = TLMR.strings.novel_reader_theme_light,
            background = Color(0xFFFAFAFA),
            text = Color(0xFF1A1A1A),
            barSurface = Color(0xFFF0F0F0),
            barText = Color(0xFF1A1A1A),
            ttsHighlight = Color(0x223B82F6),
        ),
        PAPER(
            label = TLMR.strings.novel_reader_theme_paper,
            background = Color(0xFFFBF8F1),
            text = Color(0xFF2B2620),
            barSurface = Color(0xFFF2ECE0),
            barText = Color(0xFF2B2620),
            ttsHighlight = Color(0x24D97706),
        ),
        SEPIA(
            label = TLMR.strings.novel_reader_theme_sepia,
            background = Color(0xFFF4ECD8),
            text = Color(0xFF3E3121),
            barSurface = Color(0xFFE9DEC4),
            barText = Color(0xFF3E3121),
            ttsHighlight = Color(0x28B45309),
        ),
        TWILIGHT(
            label = TLMR.strings.novel_reader_theme_twilight,
            background = Color(0xFF1E293B),
            text = Color(0xFFE2E8F0),
            barSurface = Color(0xFF0F172A),
            barText = Color(0xFFF8FAFC),
            ttsHighlight = Color(0x3338BDF8),
        ),
        DARK(
            label = TLMR.strings.novel_reader_theme_dark,
            background = Color(0xFF18181B),
            text = Color(0xFFE4E4E7),
            barSurface = Color(0xFF27272A),
            barText = Color(0xFFF4F4F5),
            ttsHighlight = Color(0x3360A5FA),
        ),
        AMOLED(
            label = TLMR.strings.novel_reader_theme_amoled,
            background = Color(0xFF000000),
            text = Color(0xFFD4D4D8),
            barSurface = Color(0xFF121212),
            barText = Color(0xFFF4F4F5),
            ttsHighlight = Color(0x3360A5FA),
        ),
    }

    private enum class NovelFont(val label: StringResource, val family: FontFamily) {
        SANS(TLMR.strings.novel_reader_font_sans, FontFamily.SansSerif),
        SERIF(TLMR.strings.novel_reader_font_serif, FontFamily.Serif),
        MONO(TLMR.strings.novel_reader_font_mono, FontFamily.Monospace),
    }

    private enum class NovelAlign(val label: StringResource, val align: TextAlign) {
        LEFT(TLMR.strings.novel_reader_align_left, TextAlign.Start),
        JUSTIFY(TLMR.strings.novel_reader_align_justify, TextAlign.Justify),
        CENTER(TLMR.strings.novel_reader_align_center, TextAlign.Center),
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val mangaId = intent.getLongExtra(EXTRA_MANGA_ID, -1L)
        val initialChapterId = intent.getLongExtra(EXTRA_CHAPTER_ID, -1L)
        if (mangaId == -1L) {
            finish()
            return
        }

        val prefs = graph.preferenceStore
        val themePref = prefs.getString("novel_reader_theme", NovelTheme.DARK.name)
        val fontPref = prefs.getString("novel_reader_font", NovelFont.SERIF.name)
        val alignPref = prefs.getString("novel_reader_align", NovelAlign.LEFT.name)
        val fontSizePref = prefs.getFloat("novel_reader_font_size", 18f)
        val lineHeightPref = prefs.getFloat("novel_reader_line_height", 1.6f)
        val paraSpacingPref = prefs.getFloat("novel_reader_para_spacing", 14f)
        val paddingPref = prefs.getFloat("novel_reader_padding", 20f)
        val keepScreenOnPref = prefs.getBoolean("novel_reader_keep_screen_on", true)
        val fullscreenPref = prefs.getBoolean("novel_reader_fullscreen", false)
        val volumeScrollPref = prefs.getBoolean("novel_reader_volume_scroll", true)
        val showProgressPref = prefs.getBoolean("novel_reader_show_progress", true)
        val ttsSpeedPref = prefs.getFloat("novel_reader_tts_speed", 1.0f)
        val ttsPitchPref = prefs.getFloat("novel_reader_tts_pitch", 1.0f)
        val ttsAutoNextPref = prefs.getBoolean("novel_reader_tts_auto_next", true)
        val ttsTapJumpPref = prefs.getBoolean("novel_reader_tts_tap_jump", true)
        val ttsVoicePref = prefs.getString("novel_reader_tts_voice", "")

        setComposeContent {
            NovelReaderScreen(
                mangaId = mangaId,
                initialChapterId = initialChapterId,
                initialTheme = runCatching { NovelTheme.valueOf(themePref.get()) }.getOrDefault(NovelTheme.DARK),
                initialFont = runCatching { NovelFont.valueOf(fontPref.get()) }.getOrDefault(NovelFont.SERIF),
                initialAlign = runCatching { NovelAlign.valueOf(alignPref.get()) }.getOrDefault(NovelAlign.LEFT),
                initialFontSize = fontSizePref.get(),
                initialLineHeight = lineHeightPref.get(),
                initialParaSpacing = paraSpacingPref.get(),
                initialPadding = paddingPref.get(),
                initialKeepScreenOn = keepScreenOnPref.get(),
                initialFullscreen = fullscreenPref.get(),
                initialVolumeScroll = volumeScrollPref.get(),
                initialShowProgress = showProgressPref.get(),
                initialTtsSpeed = ttsSpeedPref.get(),
                initialTtsPitch = ttsPitchPref.get(),
                initialTtsAutoNext = ttsAutoNextPref.get(),
                initialTtsTapJump = ttsTapJumpPref.get(),
                initialTtsVoice = ttsVoicePref.get(),
                onSaveTheme = { themePref.set(it.name) },
                onSaveFont = { fontPref.set(it.name) },
                onSaveAlign = { alignPref.set(it.name) },
                onSaveFontSize = { fontSizePref.set(it) },
                onSaveLineHeight = { lineHeightPref.set(it) },
                onSaveParaSpacing = { paraSpacingPref.set(it) },
                onSavePadding = { paddingPref.set(it) },
                onSaveKeepScreenOn = { keepScreenOnPref.set(it) },
                onSaveFullscreen = { fullscreenPref.set(it) },
                onSaveVolumeScroll = { volumeScrollPref.set(it) },
                onSaveShowProgress = { showProgressPref.set(it) },
                onSaveTtsSpeed = { ttsSpeedPref.set(it) },
                onSaveTtsPitch = { ttsPitchPref.set(it) },
                onSaveTtsAutoNext = { ttsAutoNextPref.set(it) },
                onSaveTtsTapJump = { ttsTapJumpPref.set(it) },
                onSaveTtsVoice = { ttsVoicePref.set(it) },
                onBack = { finish() },
            )
        }
    }

    override fun onPause() {
        // Chapters finished with "delete after reading" on are removed once the reader closes
        if (isFinishing) {
            lifecycleScope.launchNonCancellable { graph.mangaDownloadManager.deletePendingChapters() }
        }
        super.onPause()
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    private fun NovelReaderScreen(
        mangaId: Long,
        initialChapterId: Long,
        initialTheme: NovelTheme,
        initialFont: NovelFont,
        initialAlign: NovelAlign,
        initialFontSize: Float,
        initialLineHeight: Float,
        initialParaSpacing: Float,
        initialPadding: Float,
        initialKeepScreenOn: Boolean,
        initialFullscreen: Boolean,
        initialVolumeScroll: Boolean,
        initialShowProgress: Boolean,
        initialTtsSpeed: Float,
        initialTtsPitch: Float,
        initialTtsAutoNext: Boolean,
        initialTtsTapJump: Boolean,
        initialTtsVoice: String,
        onSaveTheme: (NovelTheme) -> Unit,
        onSaveFont: (NovelFont) -> Unit,
        onSaveAlign: (NovelAlign) -> Unit,
        onSaveFontSize: (Float) -> Unit,
        onSaveLineHeight: (Float) -> Unit,
        onSaveParaSpacing: (Float) -> Unit,
        onSavePadding: (Float) -> Unit,
        onSaveKeepScreenOn: (Boolean) -> Unit,
        onSaveFullscreen: (Boolean) -> Unit,
        onSaveVolumeScroll: (Boolean) -> Unit,
        onSaveShowProgress: (Boolean) -> Unit,
        onSaveTtsSpeed: (Float) -> Unit,
        onSaveTtsPitch: (Float) -> Unit,
        onSaveTtsAutoNext: (Boolean) -> Unit,
        onSaveTtsTapJump: (Boolean) -> Unit,
        onSaveTtsVoice: (String) -> Unit,
        onBack: () -> Unit,
    ) {
        val scope = rememberCoroutineScope()
        val listState = rememberLazyListState()

        var mangaTitle by remember { mutableStateOf("") }
        var chapters by remember { mutableStateOf<List<Chapter>>(emptyList()) }
        var currentChapterIndex by remember { mutableIntStateOf(-1) }
        var novelSource by remember { mutableStateOf<NovelSource?>(null) }
        var incognito by remember { mutableStateOf(false) }
        val trackedChapters = remember { mutableSetOf<Long>() }
        val autoTrackStart = remember { AutoTrackStart() }

        var paragraphs by remember { mutableStateOf<List<String>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        var showBars by remember { mutableStateOf(false) }
        var showChaptersSheet by remember { mutableStateOf(false) }
        var showSettingsSheet by remember { mutableStateOf(false) }
        var settingsTabIndex by remember { mutableIntStateOf(1) }

        val readerPreferences = remember { graph.readerPreferences }
        var orientation by remember { mutableStateOf<ReaderOrientation?>(null) }

        var theme by remember { mutableStateOf(initialTheme) }
        var font by remember { mutableStateOf(initialFont) }
        var align by remember { mutableStateOf(initialAlign) }
        var fontSize by remember { mutableFloatStateOf(initialFontSize) }
        var lineHeight by remember { mutableFloatStateOf(initialLineHeight) }
        var paraSpacing by remember { mutableFloatStateOf(initialParaSpacing) }
        var sidePadding by remember { mutableFloatStateOf(initialPadding) }
        var keepScreenOn by remember { mutableStateOf(initialKeepScreenOn) }
        var fullscreen by remember { mutableStateOf(initialFullscreen) }
        var volumeScroll by remember { mutableStateOf(initialVolumeScroll) }
        var showProgress by remember { mutableStateOf(initialShowProgress) }
        var autoScroll by remember { mutableStateOf(false) }
        var autoScrollSpeed by remember { mutableFloatStateOf(1.0f) }

        var ttsSpeed by remember { mutableFloatStateOf(initialTtsSpeed) }
        var ttsPitch by remember { mutableFloatStateOf(initialTtsPitch) }
        var ttsAutoNext by remember { mutableStateOf(initialTtsAutoNext) }
        var ttsTapJump by remember { mutableStateOf(initialTtsTapJump) }
        var selectedVoiceName by remember { mutableStateOf(initialTtsVoice) }
        var availableVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }

        // Paged modes and tap zones
        val pagedPreferences = remember { NovelPagedPreferences(graph.preferenceStore) }
        val readingMode by pagedPreferences.readingMode.collectAsState()
        val navigationMode by pagedPreferences.navigationMode.collectAsState()
        val tappingInverted by pagedPreferences.tappingInverted.collectAsState()
        val smallerTapZone by readerPreferences.smallerTapZone.collectAsState()
        val navigation = remember(readingMode, navigationMode, tappingInverted) {
            novelNavigation(readingMode, navigationMode, tappingInverted)
        }
        ViewerNavigation.smallerTapZone = smallerTapZone
        val navigationOverlay = remember { ReaderNavigationOverlayState() }
        var viewport by remember { mutableStateOf(IntSize.Zero) }
        var tapPosition by remember { mutableStateOf(Offset.Zero) }
        // Where the reader is, counted like the scrolling list: 0 is the title, paragraph n is item n + 1
        var anchorItem by remember { mutableIntStateOf(0) }

        // Skipping, downloading ahead and deleting, as in the manga reader and with its settings
        var novel by remember { mutableStateOf<Manga?>(null) }
        var owners by remember { mutableStateOf<Map<Long, Manga>>(emptyMap()) }
        var allowedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var readingIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var currentDownloaded by remember { mutableStateOf(false) }
        val finishedChapters = remember { mutableSetOf<Long>() }
        val downloadedAhead = remember { mutableSetOf<Long>() }
        val skipRead by readerPreferences.skipRead.collectAsState()
        val skipFiltered by readerPreferences.skipFiltered.collectAsState()
        val skipDupe by readerPreferences.skipDupe.collectAsState()

        var chapterLink by remember { mutableStateOf<NovelChapterLink?>(null) }

        // TTS State
        var ttsReady by remember { mutableStateOf(false) }
        var ttsInitFailed by remember { mutableStateOf(false) }
        var isTtsActive by remember { mutableStateOf(false) }
        var isTtsPaused by remember { mutableStateOf(false) }
        var ttsParagraphIndex by remember { mutableIntStateOf(-1) }
        var sessionStartTime by remember { mutableStateOf(System.currentTimeMillis()) }

        var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

        // Fullscreen / System bars
        LaunchedEffect(fullscreen, showBars) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen && !showBars) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }

        // The novel's own rotation, or the reader's default
        LaunchedEffect(orientation) {
            val chosen = orientation ?: return@LaunchedEffect
            val applied = if (chosen == ReaderOrientation.DEFAULT) {
                ReaderOrientation.fromPreference(readerPreferences.defaultOrientationType.get())
            } else {
                chosen
            }
            requestedOrientation = applied.flag
        }

        LaunchedEffect(navigation) {
            navigationOverlay.setNavigation(navigation, readerPreferences.showNavigationOverlayOnStart.get())
        }

        // Auto-scroll loop
        LaunchedEffect(autoScroll, autoScrollSpeed, isLoading, readingMode) {
            if (!autoScroll || isLoading || readingMode.isPaged) return@LaunchedEffect
            while (autoScroll) {
                delay((80L / autoScrollSpeed).toLong().coerceIn(20L, 200L))
                val cur = listState.firstVisibleItemIndex
                val off = listState.firstVisibleItemScrollOffset
                listState.scrollToItem(cur, off + 3)
            }
        }

        fun neighbour(forward: Boolean): Int =
            novelNeighbour(chapters, readingIds, currentChapterIndex, forward, skipDupe)

        fun isDownloaded(chapter: Chapter): Boolean {
            val owner = owners[chapter.mangaId] ?: return false
            if (owner.isLocal() || owner.source == LocalNovelSource.ID) return true
            return graph.mangaDownloadManager.isChapterDownloaded(
                chapter.name,
                chapter.scanlator,
                chapter.url,
                owner.title,
                owner.source,
            )
        }

        // Only once the next chapter is downloaded too, as in the manga reader
        suspend fun downloadAhead(chapter: Chapter) {
            val amount = graph.downloadPreferences.autoDownloadWhileReading.get()
            if (amount == 0 || !currentDownloaded || !downloadedAhead.add(chapter.id)) return
            val next = chapters.getOrNull(neighbour(forward = true)) ?: return
            val owner = owners[next.mangaId] ?: return
            withContext(Dispatchers.IO) {
                if (!isDownloaded(next)) return@withContext
                val following = graph.getNextChapters.await(owner.id, next.id)
                val wanted = if (skipDupe) following.removeDuplicates(next) else following
                graph.mangaDownloadManager.downloadChapters(owner, wanted.take(amount))
            }
        }

        suspend fun deleteIfNeeded(chapter: Chapter) {
            if (!finishedChapters.add(chapter.id)) return
            val target = novelChapterToDelete(
                chapters = chapters,
                readingIds = readingIds,
                current = chapter,
                slots = graph.downloadPreferences.removeAfterReadSlots.get(),
                finished = finishedChapters,
            ) ?: return
            val owner = owners[target.mangaId] ?: return
            // Deleted when the reader closes
            graph.mangaDownloadManager.enqueueChaptersToDelete(listOf(target), owner)
        }

        suspend fun markProgress(
            chapter: Chapter,
            paragraphIdx: Int,
            totalParagraphs: Int,
            completed: Boolean = totalParagraphs > 0 && paragraphIdx >= totalParagraphs - 2,
        ) {
            if (totalParagraphs > 0 && (paragraphIdx + 1f) / totalParagraphs > 0.25f) {
                runCatching { downloadAhead(chapter) }
            }
            if (incognito) return
            runCatching {
                graph.updateChapter.await(
                    ChapterUpdate(chapter.id) {
                        lastPageRead = paragraphIdx.toLong()
                        if (completed) read = true
                    },
                )
                val duration = (System.currentTimeMillis() - sessionStartTime).coerceAtLeast(0L)
                graph.upsertMangaHistory.await(
                    MangaHistoryUpdate(chapter.id, Date(), duration),
                )
                graph.readerPreferences.setRereadPartway(chapter.id, chapter.read && !completed)
            }
            if (completed) runCatching { deleteIfNeeded(chapter) }
            val begun = autoTrackStart.paragraph(chapter.mangaId, paragraphIdx, totalParagraphs)
            if (begun || completed) graph.autoTrackQueue.manga(chapter.mangaId)
            // The end of a chapter is reached many times while scrolling, but trackers only need it once
            if (completed && graph.trackPreferences.autoUpdateTrack.get() && trackedChapters.add(chapter.id)) {
                lifecycleScope.launchNonCancellable {
                    graph.trackChapter.await(applicationContext, chapter.mangaId, chapter.chapterNumber)
                }
            }
        }

        fun showTtsNotification(playing: Boolean) {
            val chapter = chapters.getOrNull(currentChapterIndex) ?: return
            NovelTtsService.show(this@NovelReaderActivity, mangaTitle, chapter.name, playing, mangaId, chapter.id)
        }

        fun speakParagraph(index: Int, engine: TextToSpeech? = ttsEngine) {
            if (ttsInitFailed) {
                Toast.makeText(
                    this@NovelReaderActivity,
                    "Text-to-Speech engine not available on this device",
                    Toast.LENGTH_SHORT,
                ).show()
                return
            }
            if (engine == null || !ttsReady) {
                Toast.makeText(
                    this@NovelReaderActivity,
                    "Initializing Text-to-Speech…",
                    Toast.LENGTH_SHORT,
                ).show()
                return
            }
            if (index !in paragraphs.indices) {
                isTtsActive = false
                isTtsPaused = false
                ttsParagraphIndex = -1
                return
            }
            ttsParagraphIndex = index
            isTtsActive = true
            isTtsPaused = false
            engine.setSpeechRate(ttsSpeed)
            engine.setPitch(ttsPitch)
            engine.speak(
                paragraphs[index],
                TextToSpeech.QUEUE_FLUSH,
                null,
                "para_$index",
            )
            showTtsNotification(playing = true)
            // Listening with the screen off doesn't scroll, so save the place here too
            chapters.getOrNull(currentChapterIndex)?.let { chapter ->
                val total = paragraphs.size
                scope.launch { markProgress(chapter, index, total) }
            }
            // Paged modes follow the voice from the composition, the list isn't there to scroll
            if (!readingMode.isPaged) {
                scope.launch {
                    listState.animateScrollToItem(index)
                }
            }
        }

        fun pauseTts() {
            ttsEngine?.stop()
            isTtsPaused = true
            showTtsNotification(playing = false)
        }

        fun stopTts() {
            NovelTtsService.hide(this@NovelReaderActivity)
            ttsEngine?.stop()
            isTtsActive = false
            isTtsPaused = false
            ttsParagraphIndex = -1
        }

        suspend fun loadChapterAt(index: Int, autoStartTts: Boolean = false) {
            val chapter = chapters.getOrNull(index) ?: return
            val source = novelSource ?: return
            if (!autoStartTts) stopTts()
            currentChapterIndex = index
            sessionStartTime = System.currentTimeMillis()
            isLoading = true
            errorMessage = null
            paragraphs = emptyList()

            runCatching {
                val sChapter = SChapter.create().apply {
                    url = chapter.url
                    name = chapter.name
                    chapter_number = chapter.chapterNumber.toFloat()
                }
                // A merged chapter is read through its own entry's source
                val owner = graph.getManga.await(chapter.mangaId)
                val downloaded = withContext(Dispatchers.IO) {
                    owner?.let {
                        graph.mangaDownloadManager.readNovelChapter(
                            graph.mangaSourceManager.getOrStub(it.source),
                            it,
                            chapter,
                        )
                    }
                }
                val ownerSource = owner?.let { graph.mangaSourceManager.get(it.source) as? NovelSource }
                currentDownloaded = downloaded != null
                chapterLink = novelChapterLink(ownerSource ?: source, sChapter)
                val html = downloaded ?: (ownerSource ?: source).getChapterText(sChapter)
                parseHtmlToParagraphs(html)
            }.onSuccess { parsed ->
                val lastIndex = (parsed.size - 1).coerceAtLeast(0)
                val savedIdx = if (autoStartTts) 0 else chapter.lastPageRead.toInt().coerceIn(0, lastIndex)
                anchorItem = savedIdx
                paragraphs = parsed
                isLoading = false
                if (autoStartTts && parsed.isNotEmpty()) {
                    speakParagraph(0)
                }
                listState.requestScrollToItem(savedIdx)
            }.onFailure { err ->
                // formattedMessage words this for both modes, never as a raw stack trace
                errorMessage = with(this@NovelReaderActivity) { err.formattedMessage }
                isLoading = false
            }
        }

        DisposableEffect(Unit) {
            NovelTtsService.onCommand = { command ->
                when (command) {
                    NovelTtsService.Command.TOGGLE -> if (isTtsActive && !isTtsPaused) {
                        pauseTts()
                    } else {
                        speakParagraph(ttsParagraphIndex.coerceAtLeast(0))
                    }
                    NovelTtsService.Command.PREVIOUS -> speakParagraph((ttsParagraphIndex - 1).coerceAtLeast(0))
                    NovelTtsService.Command.NEXT ->
                        speakParagraph((ttsParagraphIndex + 1).coerceAtMost(paragraphs.lastIndex))
                    NovelTtsService.Command.STOP -> stopTts()
                }
            }
            onDispose {
                NovelTtsService.onCommand = null
                NovelTtsService.hide(this@NovelReaderActivity)
            }
        }

        DisposableEffect(Unit) {
            lateinit var tts: TextToSpeech
            tts = TextToSpeech(this@NovelReaderActivity) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    val res = tts.setLanguage(Locale.getDefault())
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts.language = Locale.US
                    }
                    val voices = runCatching {
                        tts.voices
                            ?.filter { !it.isNetworkConnectionRequired }
                            ?.sortedBy { it.name }
                            ?: emptyList()
                    }.getOrDefault(emptyList())
                    availableVoices = voices
                    if (selectedVoiceName.isNotBlank()) {
                        voices.firstOrNull { it.name == selectedVoiceName }?.let { tts.voice = it }
                    }
                    ttsReady = true
                } else {
                    ttsInitFailed = true
                }
            }
            tts.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onError(utteranceId: String?) {
                        runOnUiThread {
                            Toast.makeText(
                                this@NovelReaderActivity,
                                "TTS playback error",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    override fun onDone(utteranceId: String?) {
                        val idx = utteranceId?.removePrefix("para_")?.toIntOrNull() ?: return
                        runOnUiThread {
                            if (isTtsActive && !isTtsPaused) {
                                val next = idx + 1
                                if (next < paragraphs.size) {
                                    speakParagraph(next, tts)
                                } else if (ttsAutoNext && neighbour(forward = true) >= 0) {
                                    scope.launch { loadChapterAt(neighbour(forward = true), autoStartTts = true) }
                                } else {
                                    stopTts()
                                }
                            }
                        }
                    }
                },
            )
            ttsEngine = tts
            onDispose {
                tts.stop()
                tts.shutdown()
            }
        }

        // Initial load
        LaunchedEffect(mangaId, initialChapterId) {
            val manga = graph.getManga.await(mangaId)
            if (manga == null) {
                errorMessage = "Novel not found"
                isLoading = false
                return@LaunchedEffect
            }
            mangaTitle = manga.title
            orientation = ReaderOrientation.fromPreference(manga.readerOrientation.toInt())
            novelSource = graph.mangaSourceManager.get(manga.source) as? NovelSource
            incognito = graph.getMangaIncognitoState.await(manga.source)
            val mergedIds = MergedEntryStore.getMergedIds(this@NovelReaderActivity, isManga = true, primaryId = mangaId)
            val allChapters = MergedChapters.load(
                primaryId = mangaId,
                primaryChapters = graph.getChaptersByMangaId.await(mangaId),
                mergedIds = mergedIds,
            ) { graph.getChaptersByMangaId.await(it) }
                .sortedWith(compareBy({ it.chapterNumber }, { it.sourceOrder }))
            novel = manga
            owners = allChapters.map { it.mangaId }.distinct()
                .mapNotNull { graph.getManga.await(it) }
                .associateBy { it.id }
            allowedIds = (listOf(mangaId) + mergedIds)
                .flatMap { graph.getChaptersByMangaId.await(it, applyScanlatorFilter = true) }
                .mapTo(mutableSetOf()) { it.id }
            chapters = allChapters

            if (novelSource == null || allChapters.isEmpty()) {
                errorMessage = if (novelSource == null) "Novel source not loaded" else "No chapters found"
                isLoading = false
                return@LaunchedEffect
            }

            val startIdx = allChapters.indexOfFirst { it.id == initialChapterId }
                .takeIf { it >= 0 } ?: 0
            loadChapterAt(startIdx)
        }

        LaunchedEffect(chapters, skipRead, skipFiltered, skipDupe) {
            val entry = novel ?: return@LaunchedEffect
            val selected = chapters.getOrNull(currentChapterIndex) ?: return@LaunchedEffect
            readingIds = withContext(Dispatchers.IO) {
                novelReadingIds(
                    chapters = chapters,
                    selected = selected,
                    novel = entry,
                    settings = NovelSkipSettings(skipRead, skipFiltered, skipDupe),
                    allowed = allowedIds,
                    downloadedOnly = graph.basePreferences.downloadedOnly.get(),
                    isDownloaded = ::isDownloaded,
                )
            }
        }

        val currentChapter = chapters.getOrNull(currentChapterIndex)

        val bodyStyle = TextStyle(
            fontFamily = font.family,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * lineHeight).sp,
            textAlign = align.align,
        )
        val headerStyle = TextStyle(
            fontFamily = font.family,
            fontSize = (fontSize + 4f).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = ((fontSize + 4f) * 1.3f).sp,
        )
        val pages = rememberNovelPages(
            paragraphs = if (readingMode.isPaged) paragraphs else emptyList(),
            header = currentChapter?.name.orEmpty(),
            style = bodyStyle,
            headerStyle = headerStyle,
            viewport = viewport,
            sidePadding = sidePadding.dp,
            paragraphSpacing = paraSpacing.dp,
        )
        // One page more than the text, for the previous and next chapter buttons
        val pagerState = remember(pages) {
            PagerState(currentPage = NovelPagination.pageOfItem(pages, anchorItem)) { pages.size + 1 }
        }

        // Leaving a paged mode, the list takes over at the same paragraph
        LaunchedEffect(readingMode.isPaged) {
            if (!readingMode.isPaged) listState.requestScrollToItem(anchorItem)
        }

        // Save scroll progress
        LaunchedEffect(listState, pagerState, currentChapterIndex, paragraphs, readingMode.isPaged) {
            if (readingMode.isPaged) {
                if (pages.isEmpty()) return@LaunchedEffect
                snapshotFlow { pagerState.currentPage }
                    .distinctUntilChanged()
                    .collect { page ->
                        val chapter = chapters.getOrNull(currentChapterIndex) ?: return@collect
                        anchorItem = NovelPagination.itemOfPage(pages, page)
                        markProgress(chapter, anchorItem, paragraphs.size, completed = page >= pages.lastIndex)
                    }
            } else {
                snapshotFlow { listState.firstVisibleItemIndex }
                    .distinctUntilChanged()
                    .collect { visibleIdx ->
                        val chapter = chapters.getOrNull(currentChapterIndex) ?: return@collect
                        if (paragraphs.isNotEmpty()) {
                            anchorItem = visibleIdx
                            markProgress(chapter, visibleIdx, paragraphs.size)
                        }
                    }
            }
        }

        LaunchedEffect(ttsParagraphIndex, pagerState) {
            if (readingMode.isPaged && isTtsActive && ttsParagraphIndex >= 0 && pages.isNotEmpty()) {
                pagerState.animateScrollToPage(NovelPagination.pageOfItem(pages, ttsParagraphIndex + 1))
            }
        }

        fun turnPage(forward: Boolean) {
            val atEnd = if (readingMode.isPaged) {
                if (forward) pagerState.currentPage >= pages.size else pagerState.currentPage <= 0
            } else {
                if (forward) !listState.canScrollForward else !listState.canScrollBackward
            }
            scope.launch {
                when {
                    atEnd -> {
                        val index = neighbour(forward)
                        if (index >= 0) loadChapterAt(index)
                    }
                    readingMode.isPaged -> {
                        pagerState.animateScrollToPage(pagerState.currentPage + if (forward) 1 else -1)
                    }
                    else -> listState.animateScrollBy(viewport.height * 0.75f * if (forward) 1 else -1)
                }
            }
        }

        fun onReaderTap() {
            if (showBars || viewport == IntSize.Zero) {
                showBars = !showBars
                return
            }
            val position = Offset(tapPosition.x / viewport.width, tapPosition.y / viewport.height)
            when (navigation.getAction(position)) {
                ViewerNavigation.Action.MENU -> showBars = true
                ViewerNavigation.Action.FORWARD -> turnPage(forward = true)
                ViewerNavigation.Action.BACKWARD -> turnPage(forward = false)
            }
        }

        // The paragraph shown at the top, where reading aloud starts from
        fun ttsStartParagraph(): Int {
            val index = if (readingMode.isPaged) {
                NovelPagination.itemOfPage(pages, pagerState.currentPage) - 1
            } else {
                listState.firstVisibleItemIndex
            }
            return index.coerceIn(0, (paragraphs.size - 1).coerceAtLeast(0))
        }

        fun progressPercent(): Int {
            val read = if (readingMode.isPaged) {
                (pagerState.currentPage + 1).toFloat() / pages.size.coerceAtLeast(1)
            } else {
                (listState.firstVisibleItemIndex + 1).toFloat() / paragraphs.size.coerceAtLeast(1)
            }
            return (read * 100).roundToInt().coerceIn(0, 100)
        }

        val paragraphText: @Composable (Int, String) -> Unit = { index, paragraph ->
            val isSpoken = isTtsActive && index == ttsParagraphIndex
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSpoken) theme.ttsHighlight else Color.Transparent)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (isTtsActive && ttsTapJump) speakParagraph(index) else onReaderTap()
                        },
                        onLongClick = { speakParagraph(index) },
                    )
                    // Pages are measured at full width, so the highlight can't narrow the text there
                    .padding(
                        horizontal = if (isSpoken && !readingMode.isPaged) 8.dp else 0.dp,
                        vertical = NovelParagraphPadding,
                    ),
            ) {
                Text(
                    text = paragraph,
                    color = theme.text,
                    style = LocalTextStyle.current.merge(bodyStyle),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val chapterButtons: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Button(
                    enabled = neighbour(forward = false) >= 0,
                    onClick = { scope.launch { loadChapterAt(neighbour(forward = false)) } },
                ) {
                    Text(stringResource(MR.strings.action_previous_chapter))
                }
                Button(
                    enabled = neighbour(forward = true) >= 0,
                    onClick = { scope.launch { loadChapterAt(neighbour(forward = true)) } },
                ) {
                    Text(stringResource(MR.strings.action_next_chapter))
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .novelPageColors(readerPreferences)
                .background(theme.background)
                .then(if (keepScreenOn) Modifier.keepScreenOn() else Modifier)
                .onSizeChanged { viewport = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        tapPosition = down.position
                        navigationOverlay.hide()
                    }
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (!volumeScroll || keyEvent.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) {
                        false
                    } else if (readingMode.isPaged) {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                                turnPage(forward = true)
                                true
                            }
                            KeyEvent.KEYCODE_VOLUME_UP -> {
                                turnPage(forward = false)
                                true
                            }
                            else -> false
                        }
                    } else {
                        when (keyEvent.nativeKeyEvent.keyCode) {
                            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                                val next = (listState.firstVisibleItemIndex + 2).coerceAtMost((paragraphs.size - 1).coerceAtLeast(0))
                                scope.launch { listState.animateScrollToItem(next) }
                                true
                            }
                            KeyEvent.KEYCODE_VOLUME_UP -> {
                                val prev = (listState.firstVisibleItemIndex - 2).coerceAtLeast(0)
                                scope.launch { listState.animateScrollToItem(prev) }
                                true
                            }
                            else -> false
                        }
                    }
                },
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = errorMessage ?: stringResource(MR.strings.unknown_error),
                            color = theme.text,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { scope.launch { loadChapterAt(currentChapterIndex.coerceAtLeast(0)) } }) {
                            Text(stringResource(MR.strings.action_retry))
                        }
                    }
                }

                readingMode.isPaged -> {
                    NovelPager(readingMode, pagerState, Modifier.fillMaxSize()) { page ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onReaderTap() }
                                .padding(
                                    start = sidePadding.dp,
                                    end = sidePadding.dp,
                                    top = NovelPagePaddingTop,
                                    bottom = NovelPagePaddingBottom,
                                ),
                            verticalArrangement = Arrangement.spacedBy(paraSpacing.dp),
                        ) {
                            if (page == 0 && currentChapter != null) {
                                Text(
                                    text = currentChapter.name,
                                    color = theme.text,
                                    style = LocalTextStyle.current.merge(headerStyle),
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                            }
                            val segments = pages.getOrNull(page)
                            if (segments == null) {
                                if (pages.isNotEmpty()) chapterButtons()
                            } else {
                                segments.forEach { segment ->
                                    val text = paragraphs.getOrNull(segment.paragraph) ?: return@forEach
                                    paragraphText(
                                        segment.paragraph,
                                        text.substring(segment.start, segment.end.coerceAtMost(text.length)),
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (navigation is DisabledNavigation) {
                                    Modifier
                                } else {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onReaderTap() }
                                },
                            ),
                        contentPadding = PaddingValues(
                            start = sidePadding.dp,
                            end = sidePadding.dp,
                            top = 72.dp,
                            bottom = 140.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(paraSpacing.dp),
                    ) {
                        if (currentChapter != null) {
                            item(key = "chapter_header") {
                                Text(
                                    text = currentChapter.name,
                                    color = theme.text,
                                    style = LocalTextStyle.current.merge(headerStyle),
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                            }
                        }

                        itemsIndexed(paragraphs) { index, paragraph -> paragraphText(index, paragraph) }

                        item(key = "chapter_footer") { chapterButtons() }
                    }
                }
            }

            NovelBrightnessAndColor(readerPreferences, window)

            ReaderNavigationOverlay(state = navigationOverlay)

            // Persistent subtle footer progress (when bars hidden)
            if (showProgress && !showBars && paragraphs.isNotEmpty() && !isLoading) {
                Text(
                    text = "${progressPercent()}%",
                    color = theme.text.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            // Top Bar
            AnimatedVisibility(
                visible = showBars,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Surface(
                    color = theme.barSurface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(MR.strings.action_bar_up_description),
                                tint = theme.barText,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mangaTitle,
                                color = theme.barText,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = currentChapter?.name ?: "",
                                color = theme.barText.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (paragraphs.isNotEmpty()) {
                            Text(
                                text = "${progressPercent()}%",
                                color = theme.barText.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(end = 12.dp),
                            )
                        }
                        chapterLink?.let { link ->
                            NovelChapterLinkMenu(link, mangaTitle, this@NovelReaderActivity, theme.barText)
                        }
                    }
                }
            }

            // Clean LNReader + IReader Bottom Bar
            AnimatedVisibility(
                visible = showBars,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Surface(
                    color = theme.barSurface,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                enabled = neighbour(forward = false) >= 0,
                                onClick = { scope.launch { loadChapterAt(neighbour(forward = false)) } },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = stringResource(MR.strings.action_previous_chapter),
                                    tint = theme.barText,
                                )
                            }

                            val count = if (readingMode.isPaged) pages.size else paragraphs.size
                            val maxIdx = (count - 1).coerceAtLeast(1)
                            val position = if (readingMode.isPaged) {
                                pagerState.currentPage
                            } else {
                                listState.firstVisibleItemIndex
                            }
                            Slider(
                                value = position.toFloat().coerceIn(0f, maxIdx.toFloat()),
                                onValueChange = { pos ->
                                    scope.launch {
                                        if (readingMode.isPaged) {
                                            pagerState.scrollToPage(pos.roundToInt())
                                        } else {
                                            listState.scrollToItem(pos.roundToInt())
                                        }
                                    }
                                },
                                valueRange = 0f..maxIdx.toFloat(),
                                modifier = Modifier.weight(1f),
                            )

                            IconButton(
                                enabled = neighbour(forward = true) >= 0,
                                onClick = { scope.launch { loadChapterAt(neighbour(forward = true)) } },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = stringResource(MR.strings.action_next_chapter),
                                    tint = theme.barText,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        if (readingMode.isPaged) {
                                            pagerState.animateScrollToPage(0)
                                        } else {
                                            listState.animateScrollToItem(0)
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = stringResource(TLMR.strings.novel_reader_scroll_to_top),
                                    tint = theme.barText,
                                )
                            }

                            val bookmarked = currentChapter?.bookmark == true
                            IconButton(
                                onClick = {
                                    val chapter = currentChapter ?: return@IconButton
                                    chapters = chapters.map {
                                        if (it.id == chapter.id) it.copy(bookmark = !bookmarked) else it
                                    }
                                    scope.launch {
                                        graph.updateChapter.await(ChapterUpdate(chapter.id) { bookmark = !bookmarked })
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = if (bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark chapter",
                                    tint = theme.barText,
                                )
                            }

                            IconButton(onClick = { showChaptersSheet = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    contentDescription = stringResource(MR.strings.chapters),
                                    tint = theme.barText,
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (!isTtsActive) {
                                            speakParagraph(ttsStartParagraph())
                                        } else if (isTtsPaused) {
                                            speakParagraph(ttsParagraphIndex.coerceAtLeast(0))
                                        } else {
                                            pauseTts()
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = when {
                                            !isTtsActive -> Icons.Default.RecordVoiceOver
                                            isTtsPaused -> Icons.Default.PlayArrow
                                            else -> Icons.Default.Pause
                                        },
                                        contentDescription = stringResource(TLMR.strings.novel_reader_read_aloud),
                                        tint = if (isTtsActive) MaterialTheme.colorScheme.primary else theme.barText,
                                    )
                                }
                                if (isTtsActive) {
                                    IconButton(onClick = { stopTts() }) {
                                        Icon(
                                            imageVector = Icons.Default.Stop,
                                            contentDescription = stringResource(TLMR.strings.novel_reader_stop_reading),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { showSettingsSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = stringResource(TLMR.strings.novel_reader_settings),
                                    tint = theme.barText,
                                )
                            }
                        }
                    }
                }
            }

            // Chapters Bottom Sheet
            if (showChaptersSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showChaptersSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    Text(
                        text = stringResource(TLMR.strings.novel_reader_chapter_count, chapters.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp),
                    ) {
                        itemsIndexed(chapters) { index, ch ->
                            val isCurrent = index == currentChapterIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showChaptersSheet = false
                                        scope.launch { loadChapterAt(index) }
                                    }
                                    .background(
                                        if (isCurrent) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (ch.read && !isCurrent) {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // LNReader-style 3-Tab Reader Settings Bottom Sheet (General | Theme & Text | TTS)
            if (showSettingsSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showSettingsSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                ) {
                    val settingsTabs = listOf(
                        stringResource(TLMR.strings.novel_reader_tab_general),
                        stringResource(TLMR.strings.novel_reader_tab_reader),
                        stringResource(TLMR.strings.novel_reader_tab_read_aloud),
                        stringResource(MR.strings.custom_filter),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        PrimaryTabRow(selectedTabIndex = settingsTabIndex) {
                            settingsTabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = settingsTabIndex == idx,
                                    onClick = { settingsTabIndex = idx },
                                    text = { Text(label) },
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (settingsTabIndex) {
                                0 -> {
                                    NovelPagedSettings(pagedPreferences, readerPreferences)
                                    HorizontalDivider()
                                    CheckboxItem(
                                        label = stringResource(MR.strings.pref_skip_read_chapters),
                                        pref = readerPreferences.skipRead,
                                    )
                                    CheckboxItem(
                                        label = stringResource(MR.strings.pref_skip_filtered_chapters),
                                        pref = readerPreferences.skipFiltered,
                                    )
                                    CheckboxItem(
                                        label = stringResource(MR.strings.pref_skip_dupe_chapters),
                                        pref = readerPreferences.skipDupe,
                                    )
                                    HorizontalDivider()
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_keep_screen_on),
                                        subtitle = stringResource(TLMR.strings.novel_reader_keep_screen_on_summary),
                                        checked = keepScreenOn,
                                        onCheckedChange = {
                                            keepScreenOn = it
                                            onSaveKeepScreenOn(it)
                                        },
                                    )
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_fullscreen),
                                        subtitle = stringResource(TLMR.strings.novel_reader_fullscreen_summary),
                                        checked = fullscreen,
                                        onCheckedChange = {
                                            fullscreen = it
                                            onSaveFullscreen(it)
                                        },
                                    )
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_volume_scroll),
                                        subtitle = stringResource(TLMR.strings.novel_reader_volume_scroll_summary),
                                        checked = volumeScroll,
                                        onCheckedChange = {
                                            volumeScroll = it
                                            onSaveVolumeScroll(it)
                                        },
                                    )
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_show_progress),
                                        subtitle = stringResource(TLMR.strings.novel_reader_show_progress_summary),
                                        checked = showProgress,
                                        onCheckedChange = {
                                            showProgress = it
                                            onSaveShowProgress(it)
                                        },
                                    )
                                    Text(
                                        stringResource(MR.strings.rotation_type),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ReaderOrientation.entries.forEach { option ->
                                            FilterChip(
                                                selected = orientation == option,
                                                onClick = {
                                                    orientation = option
                                                    scope.launch {
                                                        graph.setMangaViewerFlags.awaitSetOrientation(
                                                            mangaId,
                                                            option.flagValue.toLong(),
                                                        )
                                                    }
                                                },
                                                label = { Text(stringResource(option.stringRes)) },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    if (!readingMode.isPaged) {
                                        SettingSwitchRow(
                                            title = stringResource(TLMR.strings.novel_reader_auto_scroll),
                                            subtitle = stringResource(TLMR.strings.novel_reader_auto_scroll_summary),
                                            checked = autoScroll,
                                            onCheckedChange = { autoScroll = it },
                                        )
                                        if (autoScroll) {
                                            SliderLabelRow(
                                                stringResource(TLMR.strings.novel_reader_auto_scroll_speed),
                                                "${((autoScrollSpeed * 10).roundToInt() / 10f)}x",
                                            )
                                            Slider(
                                                value = autoScrollSpeed,
                                                onValueChange = { autoScrollSpeed = it },
                                                valueRange = 0.4f..3.0f,
                                            )
                                        }
                                    }
                                }

                                1 -> {
                                    Text(stringResource(TLMR.strings.novel_reader_theme), style = MaterialTheme.typography.labelLarge)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        NovelTheme.entries.forEach { t ->
                                            val selected = theme == t
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        theme = t
                                                        onSaveTheme(t)
                                                    }
                                                    .padding(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .background(t.background)
                                                        .border(
                                                            BorderStroke(
                                                                if (selected) 2.5.dp else 1.dp,
                                                                if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                                            ),
                                                            CircleShape,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "Aa",
                                                        color = t.text,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = stringResource(t.label),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }

                                    Text(stringResource(TLMR.strings.novel_reader_font_family), style = MaterialTheme.typography.labelLarge)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        NovelFont.entries.forEach { f ->
                                            FilterChip(
                                                selected = font == f,
                                                onClick = {
                                                    font = f
                                                    onSaveFont(f)
                                                },
                                                label = { Text(stringResource(f.label), fontFamily = f.family) },
                                            )
                                        }
                                    }

                                    Text(stringResource(TLMR.strings.novel_reader_text_alignment), style = MaterialTheme.typography.labelLarge)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        NovelAlign.entries.forEach { a ->
                                            FilterChip(
                                                selected = align == a,
                                                onClick = {
                                                    align = a
                                                    onSaveAlign(a)
                                                },
                                                label = { Text(stringResource(a.label)) },
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Font size (${fontSize.roundToInt()} sp)",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = {
                                            val next = (fontSize - 1f).coerceAtLeast(12f)
                                            fontSize = next
                                            onSaveFontSize(next)
                                        }) {
                                            Icon(Icons.Default.Remove, contentDescription = stringResource(TLMR.strings.novel_reader_font_smaller))
                                        }
                                        IconButton(onClick = {
                                            val next = (fontSize + 1f).coerceAtMost(32f)
                                            fontSize = next
                                            onSaveFontSize(next)
                                        }) {
                                            Icon(Icons.Default.Add, contentDescription = stringResource(TLMR.strings.novel_reader_font_larger))
                                        }
                                    }
                                    Slider(
                                        value = fontSize,
                                        onValueChange = {
                                            fontSize = it
                                            onSaveFontSize(it)
                                        },
                                        valueRange = 12f..32f,
                                    )

                                    SliderLabelRow(
                                        stringResource(TLMR.strings.novel_reader_line_height),
                                        "${((lineHeight * 10).roundToInt() / 10f)}x",
                                    )
                                    Slider(
                                        value = lineHeight,
                                        onValueChange = {
                                            lineHeight = it
                                            onSaveLineHeight(it)
                                        },
                                        valueRange = 1.2f..2.2f,
                                    )

                                    SliderLabelRow(
                                        stringResource(TLMR.strings.novel_reader_paragraph_spacing),
                                        "${paraSpacing.roundToInt()} dp",
                                    )
                                    Slider(
                                        value = paraSpacing,
                                        onValueChange = {
                                            paraSpacing = it
                                            onSaveParaSpacing(it)
                                        },
                                        valueRange = 4f..28f,
                                    )

                                    SliderLabelRow(
                                        stringResource(TLMR.strings.novel_reader_side_margins),
                                        "${sidePadding.roundToInt()} dp",
                                    )
                                    Slider(
                                        value = sidePadding,
                                        onValueChange = {
                                            sidePadding = it
                                            onSavePadding(it)
                                        },
                                        valueRange = 8f..40f,
                                    )
                                }

                                3 -> NovelColorFilterSettings(readerPreferences)

                                2 -> {
                                    // TTS Playback Controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                if (!isTtsActive || isTtsPaused) {
                                                    val idx = if (isTtsPaused && ttsParagraphIndex >= 0) {
                                                        ttsParagraphIndex
                                                    } else {
                                                        ttsStartParagraph()
                                                    }
                                                    speakParagraph(idx)
                                                } else {
                                                    pauseTts()
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = if (isTtsActive && !isTtsPaused) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = null,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isTtsActive && !isTtsPaused) "Pause" else "Speak from here")
                                        }
                                        if (isTtsActive) {
                                            OutlinedButton(onClick = { stopTts() }) {
                                                Icon(Icons.Default.Stop, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(TLMR.strings.novel_reader_stop))
                                            }
                                        }
                                    }

                                    // Voice selector
                                    if (availableVoices.isNotEmpty()) {
                                        var showVoiceMenu by remember { mutableStateOf(false) }
                                        val currentLabel = availableVoices
                                            .firstOrNull { it.name == selectedVoiceName }
                                            ?.let { "${it.locale.displayLanguage} (${it.name.takeLast(12)})" }
                                            ?: stringResource(TLMR.strings.novel_reader_system_voice)
                                        Box {
                                            OutlinedButton(
                                                onClick = { showVoiceMenu = true },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(stringResource(TLMR.strings.novel_reader_voice, currentLabel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            DropdownMenu(
                                                expanded = showVoiceMenu,
                                                onDismissRequest = { showVoiceMenu = false },
                                            ) {
                                                availableVoices.take(25).forEach { v ->
                                                    DropdownMenuItem(
                                                        text = { Text("${v.locale.displayName} — ${v.name}") },
                                                        leadingIcon = {
                                                            if (v.name == selectedVoiceName) {
                                                                Icon(Icons.Default.Check, contentDescription = null)
                                                            }
                                                        },
                                                        onClick = {
                                                            selectedVoiceName = v.name
                                                            onSaveTtsVoice(v.name)
                                                            ttsEngine?.voice = v
                                                            showVoiceMenu = false
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Speech speed (${((ttsSpeed * 10).roundToInt() / 10f)}x)",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            ttsSpeed = 1.0f
                                            onSaveTtsSpeed(1.0f)
                                            ttsEngine?.setSpeechRate(1.0f)
                                        }) {
                                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(MR.strings.action_reset))
                                        }
                                    }
                                    Slider(
                                        value = ttsSpeed,
                                        onValueChange = {
                                            ttsSpeed = it
                                            onSaveTtsSpeed(it)
                                            ttsEngine?.setSpeechRate(it)
                                        },
                                        valueRange = 0.5f..2.5f,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            "Pitch (${((ttsPitch * 10).roundToInt() / 10f)}x)",
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            ttsPitch = 1.0f
                                            onSaveTtsPitch(1.0f)
                                            ttsEngine?.setPitch(1.0f)
                                        }) {
                                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(MR.strings.action_reset))
                                        }
                                    }
                                    Slider(
                                        value = ttsPitch,
                                        onValueChange = {
                                            ttsPitch = it
                                            onSaveTtsPitch(it)
                                            ttsEngine?.setPitch(it)
                                        },
                                        valueRange = 0.6f..1.6f,
                                    )

                                    HorizontalDivider()
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_auto_continue),
                                        subtitle = stringResource(TLMR.strings.novel_reader_auto_continue_summary),
                                        checked = ttsAutoNext,
                                        onCheckedChange = {
                                            ttsAutoNext = it
                                            onSaveTtsAutoNext(it)
                                        },
                                    )
                                    SettingSwitchRow(
                                        title = stringResource(TLMR.strings.novel_reader_tap_to_jump),
                                        subtitle = stringResource(TLMR.strings.novel_reader_tap_to_jump_summary),
                                        checked = ttsTapJump,
                                        onCheckedChange = {
                                            ttsTapJump = it
                                            onSaveTtsTapJump(it)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }

    @Composable
    private fun SliderLabelRow(label: String, value: String) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }

    private fun parseHtmlToParagraphs(html: String): List<String> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        doc.select("script, style, noscript").remove()
        val blocks = doc.select("p, h1, h2, h3, h4, h5, h6, li, blockquote, pre")
            .map { it.text().trim() }
            .filter { it.isNotEmpty() }
        if (blocks.isNotEmpty()) return blocks
        return doc.body().wholeText()
            .split(Regex("\\r?\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }
}
