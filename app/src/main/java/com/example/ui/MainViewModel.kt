package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.ai.GeminiAiRepository
import com.example.data.AppLang
import com.example.data.AspectPreset
import com.example.data.AutoLanguageOption
import com.example.data.BrandingSettings
import com.example.data.ExtractedFrame
import com.example.data.GeminiVoiceOption
import com.example.data.HistoryRepository
import com.example.data.HistoryVideoEntity
import com.example.data.ImageAnimation
import com.example.data.NoticeAssetLoader
import com.example.data.PreferencesRepository
import com.example.data.SeoAndGrowthEngine
import com.example.data.SlideTransition
import com.example.data.StudioDatabase
import com.example.data.StudioPreferences
import com.example.data.StudioTab
import com.example.data.TitleAnalysisResult
import com.example.data.VideoClipItem
import com.example.data.VideoFilter
import com.example.data.VideoMetadataInfo
import com.example.data.VoiceMode
import com.example.media.DeviceVoiceInfo
import com.example.media.TtsAndMicHelper
import com.example.media.VideoProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "MainViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val status: String) : AiTaskState
    data class Success(val message: String, val audioFile: File? = null) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class StudioUiState(
    val currentTab: StudioTab = StudioTab.HOME,
    val notices: List<String> = emptyList(),
    val sliderAssets: List<String> = emptyList(),
    // Slideshow Studio
    val pickedVideoUri: Uri? = null,
    val videoMeta: VideoMetadataInfo? = null,
    val frameIntervalSec: String = "3",
    val slideDurationSec: String = "3",
    val isExtracting: Boolean = false,
    val extractProgress: Int = 0,
    val extractCurrent: Int = 0,
    val extractTotal: Int = 0,
    val extractStatus: String = "",
    val frames: List<ExtractedFrame> = emptyList(),
    // Voice over
    val voiceMode: VoiceMode = VoiceMode.NONE,
    val voiceAudioUri: Uri? = null,
    val voiceAudioName: String = "",
    val generatedVoiceFile: File? = null,
    val autoTargetLang: AutoLanguageOption = AutoLanguageOption.BN_BD,
    val deviceVoices: List<DeviceVoiceInfo> = emptyList(),
    val selectedDeviceVoice: String? = null,
    val isAnalyzingAudio: Boolean = false,
    val analyzeStatus: String = "",
    val autoSegments: List<String> = emptyList(),
    val micCountdown: Int = 0,
    val isRecordingMic: Boolean = false,
    val micRecordedFile: File? = null,
    // Studio Render & Preview
    val aspectPreset: AspectPreset = AspectPreset.RATIO_16_9,
    val slideTransition: SlideTransition = SlideTransition.RAND,
    val imageAnimation: ImageAnimation = ImageAnimation.RAND,
    val videoFilter: VideoFilter = VideoFilter.NONE,
    val bgmUri: Uri? = null,
    val bgmName: String = "",
    val bgmVolume: Float = 0.25f,
    val videoAudioVolume: Float = 1.0f,
    val isPreviewPlaying: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val isRenderingSlideshow: Boolean = false,
    val renderProgress: Int = 0,
    val renderStatus: String = "",
    val latestRenderedFile: File? = null,
    val studioMessage: String = "",
    val studioError: Boolean = false,
    // AI Voice-Over tab
    val aiScript: String = "",
    val aiState: AiTaskState = AiTaskState.Idle,
    val aiPreviewFile: File? = null,
    // Auto Clip Cut tab
    val clipVideoUri: Uri? = null,
    val clipVideoMeta: VideoMetadataInfo? = null,
    val clipLengthSec: String = "3",
    val clipShuffle: Boolean = false,
    val clips: List<VideoClipItem> = emptyList(),
    val isRenderingClips: Boolean = false,
    val clipRenderProgress: Int = 0,
    val clipRenderStatus: String = "",
    // SEO & Growth tab
    val seoTitle: String = "",
    val seoTitleKeyword: String = "",
    val seoTitleAnalysis: TitleAnalysisResult = TitleAnalysisResult(0, emptyList()),
    val tagsKeyword: String = "",
    val tagsOutput: String = "",
    val descTitle: String = "",
    val descKeyword: String = "",
    val descLink: String = "",
    val descOutput: String = "",
    val subsCurrent: String = "",
    val subsTarget: String = "",
    val subsGrowthPct: String = "",
    val subsOutput: String = "",
    val earnViews: String = "",
    val earnRpmLow: String = "",
    val earnRpmHigh: String = "",
    val earnOutput: String = "",
    val ideaNiche: String = "",
    val ideaOutput: String = "",
    // History filter
    val historyQuery: String = "",
    // Transient toast
    val toastMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext: Context = application.applicationContext
    private val prefsRepo = PreferencesRepository(appContext)
    private val historyRepo = HistoryRepository(StudioDatabase.getInstance(appContext).historyDao())
    private val geminiRepo = GeminiAiRepository(appContext)
    private val ttsHelper = TtsAndMicHelper(appContext)

    val preferences: StateFlow<StudioPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = StudioPreferences()
    )

    val historyVideos: StateFlow<List<HistoryVideoEntity>> = historyRepo.allVideos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _ui = MutableStateFlow(StudioUiState())
    val ui: StateFlow<StudioUiState> = _ui.asStateFlow()

    private var previewJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val notices = NoticeAssetLoader.loadNotices(appContext)
            val sliders = NoticeAssetLoader.loadSliderAssetNames(appContext)
            _ui.update { it.copy(notices = notices, sliderAssets = sliders) }
        }
        loadDeviceVoices(AutoLanguageOption.BN_BD)
    }

    fun selectTab(tab: StudioTab) {
        _ui.update { it.copy(currentTab = tab) }
    }

    fun toggleLang() {
        val next = if (preferences.value.lang == AppLang.BN) AppLang.EN else AppLang.BN
        viewModelScope.launch { prefsRepo.setLang(next) }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch { prefsRepo.setDarkMode(!currentlyDark) }
    }

    fun shuffleAccentColor() {
        val hue = Random.nextFloat() * 360f
        viewModelScope.launch { prefsRepo.setAccentHue(hue) }
        showToast(if (preferences.value.lang == AppLang.EN) "Theme palette updated" else "থিমের রং বদলানো হয়েছে")
    }

    fun clearToast() {
        _ui.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
        _ui.update { it.copy(toastMessage = msg) }
    }

    // ---------- Slideshow Studio ----------

    fun onVideoPicked(uri: Uri) {
        viewModelScope.launch {
            try {
                val meta = withContext(Dispatchers.IO) { VideoProcessor.readVideoMetadata(appContext, uri) }
                _ui.update {
                    it.copy(
                        pickedVideoUri = uri,
                        videoMeta = meta,
                        studioMessage = "",
                        studioError = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video metadata error", e)
                _ui.update {
                    it.copy(
                        studioMessage = Strings.errReadVideo(preferences.value.lang),
                        studioError = true
                    )
                }
            }
        }
    }

    fun updateFrameInterval(v: String) {
        _ui.update { it.copy(frameIntervalSec = v) }
    }

    fun updateSlideDuration(v: String) {
        _ui.update { it.copy(slideDurationSec = v) }
    }

    fun extractFrames() {
        val uri = _ui.value.pickedVideoUri ?: return
        val interval = _ui.value.frameIntervalSec.toFloatOrNull()?.coerceAtLeast(0.5f) ?: 3f
        val preset = _ui.value.aspectPreset
        val lang = preferences.value.lang

        stopPreview()
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isExtracting = true,
                    extractProgress = 0,
                    extractCurrent = 0,
                    extractTotal = 0,
                    extractStatus = if (lang == AppLang.EN) "Getting ready…" else "প্রস্তুত হচ্ছে…",
                    frames = emptyList(),
                    autoSegments = emptyList(),
                    latestRenderedFile = null,
                    studioMessage = "",
                    studioError = false
                )
            }
            try {
                val list = VideoProcessor.extractFrames(
                    context = appContext,
                    uri = uri,
                    intervalSec = interval,
                    maxW = preset.width,
                    maxH = preset.height
                ) { cur, tot, frame ->
                    val pct = if (tot > 0) (cur * 100) / tot else 0
                    val status = if (lang == AppLang.EN) {
                        "Extracting frame $cur ($pct%)"
                    } else {
                        "ফ্রেম $cur বের হচ্ছে… ($pct%)"
                    }
                    _ui.update { state ->
                        state.copy(
                            extractCurrent = cur,
                            extractTotal = tot,
                            extractProgress = pct,
                            extractStatus = status,
                            frames = state.frames + frame
                        )
                    }
                }
                val doneMsg = if (lang == AppLang.EN) {
                    "✅ Done: ${list.size} frames extracted"
                } else {
                    "✅ সম্পন্ন: মোট ${list.size}টি ফ্রেম পাওয়া গেছে"
                }
                _ui.update {
                    it.copy(
                        isExtracting = false,
                        extractProgress = 100,
                        extractStatus = doneMsg,
                        studioMessage = if (lang == AppLang.EN) {
                            "${list.size} frames ready. Choose a voice mode and create your video."
                        } else {
                            "${list.size}টি ফ্রেম প্রস্তুত। এখন ভয়েস বেছে ভিডিও তৈরি করুন।"
                        },
                        studioError = false
                    )
                }
                renderStillPreview(0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Frame extraction failed", e)
                _ui.update {
                    it.copy(
                        isExtracting = false,
                        extractStatus = if (lang == AppLang.EN) "❌ Extraction failed" else "❌ ফ্রেম বের করা ব্যর্থ",
                        studioMessage = "${e.localizedMessage ?: e}",
                        studioError = true
                    )
                }
            }
        }
    }

    fun deleteFrame(index: Int) {
        val state = _ui.value
        if (index !in state.frames.indices) return
        val framesMutable = state.frames.toMutableList()
        val removed = framesMutable.removeAt(index)
        runCatching { File(removed.imagePath).delete() }

        val segsMutable = state.autoSegments.toMutableList()
        if (segsMutable.size == state.frames.size) {
            val removedText = segsMutable[index].trim()
            if (removedText.isNotEmpty()) {
                val targetIdx = if (index > 0) index - 1 else if (segsMutable.size > 1) 1 else -1
                if (targetIdx >= 0) {
                    val existing = segsMutable[targetIdx].trim()
                    segsMutable[targetIdx] = if (index > 0) {
                        "$existing $removedText".trim()
                    } else {
                        "$removedText $existing".trim()
                    }
                }
            }
            segsMutable.removeAt(index)
        }

        val lang = preferences.value.lang
        _ui.update {
            it.copy(
                frames = framesMutable,
                autoSegments = segsMutable,
                extractCurrent = framesMutable.size,
                extractTotal = framesMutable.size,
                studioMessage = if (framesMutable.isEmpty()) {
                    if (lang == AppLang.EN) "All frames removed. Extract frames again." else "সব ফ্রেম মুছে গেছে। আবার “ফ্রেম বের করুন” চাপুন।"
                } else {
                    if (lang == AppLang.EN) "${framesMutable.size} frames remaining." else "বর্তমানে মোট ${framesMutable.size}টি ফ্রেম আছে।"
                },
                studioError = framesMutable.isEmpty()
            )
        }
        if (framesMutable.isNotEmpty()) {
            renderStillPreview(min(index, framesMutable.lastIndex))
        } else {
            _ui.update { it.copy(previewBitmap = null) }
        }
    }

    fun setVoiceMode(mode: VoiceMode) {
        _ui.update { it.copy(voiceMode = mode) }
        if (mode == VoiceMode.AUTO && _ui.value.deviceVoices.isEmpty()) {
            loadDeviceVoices(_ui.value.autoTargetLang)
        }
    }

    fun setAutoLanguage(langOpt: AutoLanguageOption) {
        _ui.update { it.copy(autoTargetLang = langOpt) }
        loadDeviceVoices(langOpt)
    }

    fun setDeviceVoice(voiceName: String) {
        _ui.update { it.copy(selectedDeviceVoice = voiceName) }
    }

    private fun loadDeviceVoices(langOpt: AutoLanguageOption) {
        viewModelScope.launch {
            val voices = runCatching { ttsHelper.getVoicesForLanguage(langOpt.code) }.getOrDefault(emptyList())
            _ui.update {
                it.copy(
                    deviceVoices = voices,
                    selectedDeviceVoice = voices.firstOrNull()?.name ?: it.selectedDeviceVoice
                )
            }
        }
    }

    fun onVoiceAudioPicked(uri: Uri) {
        val name = uri.lastPathSegment ?: "audio"
        _ui.update {
            it.copy(
                voiceAudioUri = uri,
                voiceAudioName = name,
                generatedVoiceFile = null
            )
        }
    }

    fun analyzeVideoAudioForAutoVoice() {
        val uri = _ui.value.pickedVideoUri ?: return
        val frames = _ui.value.frames
        val lang = preferences.value.lang
        if (frames.isEmpty()) {
            _ui.update {
                it.copy(
                    studioMessage = if (lang == AppLang.EN) "Extract frames first" else "আগে ফ্রেম বের করুন",
                    studioError = true
                )
            }
            return
        }

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isAnalyzingAudio = true,
                    analyzeStatus = if (lang == AppLang.EN) "Extracting audio track…" else "ভিডিও থেকে অডিও আলাদা হচ্ছে…",
                    studioMessage = "",
                    studioError = false
                )
            }
            try {
                val audioFile = VideoProcessor.extractAudioSnippetForAi(appContext, uri)
                    ?: throw IllegalStateException(
                        if (lang == AppLang.EN) "No audio track found in video." else "ভিডিওতে কোনো অডিও ট্র্যাক পাওয়া যায়নি।"
                    )
                _ui.update {
                    it.copy(
                        analyzeStatus = if (lang == AppLang.EN) {
                            "Analyzing speech & translating with Gemini AI…"
                        } else {
                            "Gemini AI দিয়ে কথা শনাক্ত ও অনুবাদ হচ্ছে…"
                        }
                    )
                }
                val timestamps = frames.map { it.timestampMs / 1000.0 }
                val segs = geminiRepo.analyzeAudioForSegments(audioFile, timestamps, _ui.value.autoTargetLang)
                runCatching { audioFile.delete() }
                if (segs.all { it.isBlank() }) {
                    throw IllegalStateException(
                        if (lang == AppLang.EN) "No speech detected in video." else "ভিডিওতে কোনো কথা শনাক্ত হয়নি।"
                    )
                }
                _ui.update {
                    it.copy(
                        isAnalyzingAudio = false,
                        autoSegments = segs,
                        analyzeStatus = if (lang == AppLang.EN) {
                            "✅ Analysis complete: review text and create video"
                        } else {
                            "✅ বিশ্লেষণ সম্পন্ন: টেক্সট দরকারে ঠিক করে ভিডিও তৈরি করুন"
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto audio analysis failed", e)
                _ui.update {
                    it.copy(
                        isAnalyzingAudio = false,
                        analyzeStatus = if (lang == AppLang.EN) "❌ Analysis failed" else "❌ ব্যর্থ",
                        studioMessage = e.localizedMessage ?: "Audio analysis failed",
                        studioError = true
                    )
                }
            }
        }
    }

    fun updateAutoSegment(index: Int, text: String) {
        val list = _ui.value.autoSegments.toMutableList()
        if (index in list.indices) {
            list[index] = text
            _ui.update { it.copy(autoSegments = list) }
        }
    }

    fun startMicRecordingWithCountdown() {
        if (_ui.value.isRecordingMic || _ui.value.micCountdown > 0) return
        viewModelScope.launch {
            try {
                for (c in 3 downTo 1) {
                    _ui.update { it.copy(micCountdown = c) }
                    delay(1000L)
                }
                _ui.update { it.copy(micCountdown = 0, isRecordingMic = true) }
                val out = ttsHelper.startMicRecording()
                _ui.update { it.copy(micRecordedFile = out) }
                // Start live preview alongside recording if frames exist
                if (_ui.value.frames.isNotEmpty()) {
                    toggleAnimationPreview()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mic recording failed", e)
                _ui.update {
                    it.copy(
                        micCountdown = 0,
                        isRecordingMic = false,
                        studioMessage = e.localizedMessage ?: "Mic recording failed",
                        studioError = true
                    )
                }
            }
        }
    }

    fun stopMicRecording() {
        stopPreview()
        val f = ttsHelper.stopMicRecording()
        val lang = preferences.value.lang
        _ui.update {
            it.copy(
                isRecordingMic = false,
                micCountdown = 0,
                micRecordedFile = f,
                studioMessage = if (f != null) {
                    if (lang == AppLang.EN) "🎙 Microphone voice recorded!" else "🎙 মাইক্রোফোন ভয়েস রেকর্ড সম্পন্ন!"
                } else "",
                studioError = false
            )
        }
    }

    fun setAspectPreset(preset: AspectPreset) {
        _ui.update { it.copy(aspectPreset = preset) }
        if (_ui.value.frames.isNotEmpty()) renderStillPreview(0)
        showToast("${preset.label} (${preset.width}×${preset.height})")
    }

    fun setSlideTransition(t: SlideTransition) {
        _ui.update { it.copy(slideTransition = t) }
    }

    fun setImageAnimation(a: ImageAnimation) {
        _ui.update { it.copy(imageAnimation = a) }
    }

    fun setVideoFilter(f: VideoFilter) {
        _ui.update { it.copy(videoFilter = f) }
        if (_ui.value.frames.isNotEmpty()) renderStillPreview(0)
    }

    fun onBgmPicked(uri: Uri) {
        _ui.update { it.copy(bgmUri = uri, bgmName = uri.lastPathSegment ?: "music") }
    }

    fun setBgmVolume(vol: Float) {
        _ui.update { it.copy(bgmVolume = vol.coerceIn(0f, 1f)) }
    }

    fun setVideoAudioVolume(vol: Float) {
        _ui.update { it.copy(videoAudioVolume = vol.coerceIn(0f, 1f)) }
    }

    fun renderStillPreview(frameIndex: Int) {
        val state = _ui.value
        val frame = state.frames.getOrNull(frameIndex) ?: return
        val branding = preferences.value.branding
        viewModelScope.launch(Dispatchers.Default) {
            val w = state.aspectPreset.width / 2
            val h = state.aspectPreset.height / 2
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val fBmp = BitmapFactory.decodeFile(frame.imagePath) ?: return@launch
            val logoBmp = branding.logoPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
            val tf = runCatching { ResourcesCompat.getFont(appContext, R.font.hind_siliguri) }.getOrNull()
            VideoProcessor.drawComposedScene(
                canvas = canvas,
                w = w,
                h = h,
                frameA = fBmp,
                frameB = null,
                slideProgress = 0.5f,
                transProgress = 0f,
                slideIndex = frameIndex,
                animMode = state.imageAnimation,
                transMode = state.slideTransition,
                filter = state.videoFilter,
                branding = branding,
                logoBitmap = logoBmp,
                elapsedSec = branding.lowerThirdDelaySec + 1f,
                typeface = tf
            )
            fBmp.recycle()
            logoBmp?.recycle()
            _ui.update { it.copy(previewBitmap = bmp) }
        }
    }

    fun toggleAnimationPreview() {
        if (_ui.value.isPreviewPlaying) {
            stopPreview()
            return
        }
        val state = _ui.value
        if (state.frames.isEmpty() || state.isRenderingSlideshow) return
        previewJob = viewModelScope.launch(Dispatchers.Default) {
            _ui.update { it.copy(isPreviewPlaying = true) }
            val slideMs = ((state.slideDurationSec.toFloatOrNull() ?: 3f) * 1000f).toLong().coerceAtLeast(500L)
            val branding = preferences.value.branding
            val w = state.aspectPreset.width / 2
            val h = state.aspectPreset.height / 2
            val bitmaps = state.frames.mapNotNull { BitmapFactory.decodeFile(it.imagePath) }
            val logoBmp = branding.logoPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
            val tf = runCatching { ResourcesCompat.getFont(appContext, R.font.hind_siliguri) }.getOrNull()
            try {
                if (bitmaps.isEmpty()) return@launch
                var elapsedTotalMs = 0L
                for (i in bitmaps.indices) {
                    val stepMs = 42L
                    var loc = 0L
                    while (loc < slideMs) {
                        val p = loc.toFloat() / slideMs
                        val tw = if (state.slideTransition == SlideTransition.NONE) 0f else min(700f, slideMs * 0.4f)
                        val tp = if (i < bitmaps.lastIndex && tw > 0f && loc > slideMs - tw) {
                            ((loc - (slideMs - tw)) / tw).coerceIn(0f, 1f)
                        } else 0f
                        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        VideoProcessor.drawComposedScene(
                            canvas = Canvas(outBmp),
                            w = w,
                            h = h,
                            frameA = bitmaps[i],
                            frameB = bitmaps.getOrNull(i + 1),
                            slideProgress = p,
                            transProgress = tp,
                            slideIndex = i,
                            animMode = state.imageAnimation,
                            transMode = state.slideTransition,
                            filter = state.videoFilter,
                            branding = branding,
                            logoBitmap = logoBmp,
                            elapsedSec = (elapsedTotalMs + loc) / 1000f,
                            typeface = tf
                        )
                        _ui.update { it.copy(previewBitmap = outBmp) }
                        delay(stepMs)
                        loc += stepMs
                    }
                    elapsedTotalMs += slideMs
                }
            } finally {
                bitmaps.forEach { runCatching { it.recycle() } }
                logoBmp?.recycle()
                _ui.update { it.copy(isPreviewPlaying = false) }
            }
        }
    }

    private fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        _ui.update { it.copy(isPreviewPlaying = false) }
    }

    fun exportCurrentThumbnail() {
        val bmp = _ui.value.previewBitmap
        val lang = preferences.value.lang
        if (bmp == null) {
            showToast(if (lang == AppLang.EN) "Extract frames first" else "আগে ফ্রেম বের করুন")
            return
        }
        viewModelScope.launch {
            val ok = VideoProcessor.saveBitmapAsJpegToDownloads(
                appContext,
                bmp,
                "thumbnail_${System.currentTimeMillis()}.jpg"
            )
            showToast(
                if (ok) {
                    if (lang == AppLang.EN) "Thumbnail saved to Pictures/VideoStudioPro" else "থাম্বনেইল Pictures/VideoStudioPro-তে সেভ হয়েছে"
                } else {
                    if (lang == AppLang.EN) "Failed to save thumbnail" else "থাম্বনেইল সেভ করা যায়নি"
                }
            )
        }
    }

    fun exportSrtSubtitles() {
        val segs = _ui.value.autoSegments
        val lang = preferences.value.lang
        if (segs.isEmpty() || segs.all { it.isBlank() }) {
            showToast(if (lang == AppLang.EN) "Run “Analyse audio” first" else "আগে “অডিও বিশ্লেষণ” চালান")
            return
        }
        val slideSec = _ui.value.slideDurationSec.toFloatOrNull()?.coerceAtLeast(0.5f) ?: 3f
        viewModelScope.launch {
            val content = VideoProcessor.buildSrtContent(segs, slideSec)
            val file = VideoProcessor.saveSrtToDownloads(appContext, content, "subtitles_${System.currentTimeMillis()}.srt")
            showToast(
                if (lang == AppLang.EN) "Subtitles (.srt) saved to Downloads" else "সাবটাইটেল (.srt) Downloads-এ সেভ হয়েছে"
            )
            VideoProcessor.shareFile(appContext, file, "application/x-subrip", "subtitles.srt")
        }
    }

    fun createSlideshowVideo() {
        val state = _ui.value
        val lang = preferences.value.lang
        if (state.frames.isEmpty()) return
        if (state.isPreviewPlaying) {
            _ui.update {
                it.copy(
                    studioMessage = if (lang == AppLang.EN) "Preview is running, stop it first." else "প্রিভিউ চলছে, শেষ হলে আবার চাপুন",
                    studioError = true
                )
            }
            return
        }

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isRenderingSlideshow = true,
                    renderProgress = 0,
                    renderStatus = if (lang == AppLang.EN) "Preparing render…" else "রেন্ডার শুরু হচ্ছে…",
                    studioMessage = "",
                    studioError = false
                )
            }
            try {
                val baseSlideMs = ((state.slideDurationSec.toFloatOrNull() ?: 3f) * 1000f).toLong().coerceAtLeast(500L)
                var voiceUri: Uri? = null
                var voiceFile: File? = null
                var slideDurations = List(state.frames.size) { baseSlideMs }

                when (state.voiceMode) {
                    VoiceMode.NONE -> Unit
                    VoiceMode.FILE -> {
                        if (state.generatedVoiceFile != null && state.generatedVoiceFile.exists()) {
                            voiceFile = state.generatedVoiceFile
                            val durMs = VideoProcessor.readFileAudioDurationMs(voiceFile)
                            if (durMs > 0L) {
                                val perSlide = (durMs / state.frames.size).coerceAtLeast(500L)
                                slideDurations = List(state.frames.size) { perSlide }
                            }
                        } else if (state.voiceAudioUri != null) {
                            voiceUri = state.voiceAudioUri
                            val durMs = VideoProcessor.readAudioDurationMs(appContext, voiceUri)
                            if (durMs > 0L) {
                                val perSlide = (durMs / state.frames.size).coerceAtLeast(500L)
                                slideDurations = List(state.frames.size) { perSlide }
                            }
                        } else {
                            throw IllegalStateException(
                                if (lang == AppLang.EN) "Choose an audio file" else "অডিও ফাইল বেছে নিন"
                            )
                        }
                    }
                    VoiceMode.AUTO -> {
                        if (state.autoSegments.size != state.frames.size) {
                            throw IllegalStateException(
                                if (lang == AppLang.EN) "Run “Analyse audio & translate” first" else "আগে “অডিও বিশ্লেষণ ও অনুবাদ করুন” চালান"
                            )
                        }
                        _ui.update {
                            it.copy(
                                renderStatus = if (lang == AppLang.EN) "Synthesizing voice-over…" else "ভয়েস ওভার তৈরি হচ্ছে…"
                            )
                        }
                        val (ttsWav, durs) = ttsHelper.synthesizeSegmentsTrack(
                            segments = state.autoSegments,
                            minSlideDurationMs = baseSlideMs,
                            voiceName = state.selectedDeviceVoice,
                            langCode = state.autoTargetLang.code
                        )
                        voiceFile = ttsWav
                        slideDurations = durs
                    }
                    VoiceMode.MIC -> {
                        val micFile = state.micRecordedFile
                            ?: throw IllegalStateException(
                                if (lang == AppLang.EN) "Record with microphone first" else "আগে মাইক্রোফোনে রেকর্ড করুন"
                            )
                        voiceFile = micFile
                    }
                }

                val tf = runCatching { ResourcesCompat.getFont(appContext, R.font.hind_siliguri) }.getOrNull()
                val outMp4 = VideoProcessor.renderSlideshowMp4(
                    context = appContext,
                    frames = state.frames,
                    slideDurationsMs = slideDurations,
                    width = state.aspectPreset.width,
                    height = state.aspectPreset.height,
                    animMode = state.imageAnimation,
                    transMode = state.slideTransition,
                    filter = state.videoFilter,
                    branding = preferences.value.branding,
                    voiceAudioUri = voiceUri,
                    voiceAudioFile = voiceFile,
                    bgmUri = state.bgmUri,
                    bgmVolume = state.bgmVolume,
                    typeface = tf
                ) { pct, info ->
                    val label = if (lang == AppLang.EN) {
                        "Rendering video ($pct%) • $info"
                    } else {
                        "ভিডিও তৈরি হচ্ছে ($pct%) • $info"
                    }
                    _ui.update { it.copy(renderProgress = pct, renderStatus = label) }
                }

                saveOutputToHistoryAndGallery(outMp4, slideDurations.sum(), state.aspectPreset.width, state.aspectPreset.height)
                _ui.update {
                    it.copy(
                        isRenderingSlideshow = false,
                        renderProgress = 100,
                        renderStatus = if (lang == AppLang.EN) "✅ Video created" else "✅ ভিডিও তৈরি হয়েছে",
                        latestRenderedFile = outMp4,
                        studioMessage = if (lang == AppLang.EN) "Saved to History! Preview or share below." else "হিস্টরিতে সেভ হয়েছে! নিচে প্রিভিউ বা শেয়ার করুন।",
                        studioError = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Slideshow render failed", e)
                _ui.update {
                    it.copy(
                        isRenderingSlideshow = false,
                        studioMessage = "${e.localizedMessage ?: e}",
                        studioError = true
                    )
                }
            }
        }
    }

    // ---------- Gemini AI Voice-Over ----------

    fun setAiVoice(voice: GeminiVoiceOption) {
        viewModelScope.launch { prefsRepo.setAiVoice(voice) }
    }

    fun setAiStyle(style: String) {
        viewModelScope.launch { prefsRepo.setAiStyle(style) }
    }

    fun setAiScript(script: String) {
        _ui.update { it.copy(aiScript = script) }
    }

    fun importAutoSegmentsToAiScript() {
        val joined = _ui.value.autoSegments.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        val lang = preferences.value.lang
        if (joined.isNotEmpty()) {
            _ui.update {
                it.copy(
                    aiScript = joined,
                    aiState = AiTaskState.Success(
                        if (lang == AppLang.EN) "Auto-mode text loaded" else "অটো মোডের টেক্সট নেওয়া হয়েছে"
                    )
                )
            }
        } else {
            _ui.update {
                it.copy(
                    aiState = AiTaskState.Error(
                        if (lang == AppLang.EN) "Analyse video audio first" else "আগে অডিও বিশ্লেষণ করুন"
                    )
                )
            }
        }
    }

    fun generateGeminiVoice() {
        val script = _ui.value.aiScript.trim()
        val lang = preferences.value.lang
        if (script.isEmpty()) {
            _ui.update {
                it.copy(
                    aiState = AiTaskState.Error(
                        if (lang == AppLang.EN) "Enter a script first" else "স্ক্রিপ্ট লিখুন"
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    aiState = AiTaskState.Loading(
                        if (lang == AppLang.EN) "Generating Gemini voice-over…" else "Gemini ভয়েস তৈরি হচ্ছে…"
                    )
                )
            }
            try {
                val wavFile = geminiRepo.generateVoiceOver(
                    script = script,
                    voiceName = preferences.value.aiVoice.voiceName,
                    stylePrompt = preferences.value.aiStyle
                ) { cur, tot ->
                    _ui.update {
                        it.copy(
                            aiState = AiTaskState.Loading(
                                if (lang == AppLang.EN) "Generating part $cur/$tot…" else "ভয়েস তৈরি হচ্ছে $cur/$tot…"
                            )
                        )
                    }
                }
                _ui.update {
                    it.copy(
                        aiState = AiTaskState.Success(
                            message = if (lang == AppLang.EN) {
                                "✅ Voice generated & set in Audio File mode!"
                            } else {
                                "✅ ভয়েস তৈরি হয়েছে এবং “অডিও ফাইল” মোডে সেট হয়েছে।"
                            },
                            audioFile = wavFile
                        ),
                        aiPreviewFile = wavFile,
                        generatedVoiceFile = wavFile,
                        voiceMode = VoiceMode.FILE,
                        voiceAudioName = wavFile.name,
                        voiceAudioUri = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed", e)
                _ui.update {
                    it.copy(
                        aiState = AiTaskState.Error(e.localizedMessage ?: "Gemini TTS failed")
                    )
                }
            }
        }
    }

    // ---------- Auto Clip Cut ----------

    fun onClipVideoPicked(uri: Uri) {
        viewModelScope.launch {
            try {
                val meta = withContext(Dispatchers.IO) { VideoProcessor.readVideoMetadata(appContext, uri) }
                _ui.update { it.copy(clipVideoUri = uri, clipVideoMeta = meta) }
                rebuildClips()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Clip video metadata failed", e)
                showToast(Strings.errReadVideo(preferences.value.lang))
            }
        }
    }

    fun updateClipLength(lenStr: String) {
        _ui.update { it.copy(clipLengthSec = lenStr) }
        rebuildClips()
    }

    fun setClipShuffle(shuffle: Boolean) {
        _ui.update { it.copy(clipShuffle = shuffle) }
    }

    fun toggleClipSelection(index: Int) {
        val list = _ui.value.clips.map {
            if (it.index == index) it.copy(selected = !it.selected) else it
        }
        _ui.update { it.copy(clips = list) }
    }

    private fun rebuildClips() {
        val meta = _ui.value.clipVideoMeta ?: return
        val lenMs = ((_ui.value.clipLengthSec.toFloatOrNull() ?: 3f).coerceAtLeast(1f) * 1000f).toLong()
        val dur = meta.durationMs
        val items = mutableListOf<VideoClipItem>()
        var s = 0L
        var idx = 1
        while (s < dur - 200L) {
            val e = min(s + lenMs, dur)
            items.add(VideoClipItem(index = idx++, startMs = s, endMs = e, selected = true))
            s += lenMs
        }
        _ui.update { it.copy(clips = items) }
    }

    fun renderClipCutVideo() {
        val state = _ui.value
        val uri = state.clipVideoUri ?: return
        val selected = state.clips.filter { it.selected }
        val lang = preferences.value.lang
        if (selected.isEmpty()) {
            _ui.update {
                it.copy(
                    clipRenderStatus = if (lang == AppLang.EN) "❌ Select at least one clip" else "❌ অন্তত একটি ক্লিপ নির্বাচন করুন"
                )
            }
            return
        }
        val finalClips = if (state.clipShuffle) selected.shuffled() else selected

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isRenderingClips = true,
                    clipRenderProgress = 0,
                    clipRenderStatus = if (lang == AppLang.EN) "Rendering clips…" else "ক্লিপ রেন্ডার হচ্ছে…"
                )
            }
            try {
                val tf = runCatching { ResourcesCompat.getFont(appContext, R.font.hind_siliguri) }.getOrNull()
                val outMp4 = VideoProcessor.renderClipCutMp4(
                    context = appContext,
                    videoUri = uri,
                    selectedClips = finalClips,
                    width = state.aspectPreset.width,
                    height = state.aspectPreset.height,
                    transMode = state.slideTransition,
                    filter = state.videoFilter,
                    branding = preferences.value.branding,
                    videoAudioVolume = state.videoAudioVolume,
                    voiceAudioUri = if (state.voiceMode == VoiceMode.FILE) state.voiceAudioUri else null,
                    bgmUri = state.bgmUri,
                    bgmVolume = state.bgmVolume,
                    typeface = tf
                ) { pct, info ->
                    val label = if (lang == AppLang.EN) "Clip $info ($pct%)" else "ক্লিপ $info রেন্ডার হচ্ছে ($pct%)"
                    _ui.update { it.copy(clipRenderProgress = pct, clipRenderStatus = label) }
                }
                val totalDur = finalClips.sumOf { it.endMs - it.startMs }
                saveOutputToHistoryAndGallery(outMp4, totalDur, state.aspectPreset.width, state.aspectPreset.height)
                _ui.update {
                    it.copy(
                        isRenderingClips = false,
                        clipRenderProgress = 100,
                        clipRenderStatus = if (lang == AppLang.EN) "✅ Clip-cut video saved to History!" else "✅ ক্লিপ কাট ভিডিও তৈরি হয়েছে (হিস্টরিতে আছে)",
                        latestRenderedFile = outMp4,
                        currentTab = StudioTab.HISTORY
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Clip cut render failed", e)
                _ui.update {
                    it.copy(
                        isRenderingClips = false,
                        clipRenderStatus = "❌ ${e.localizedMessage ?: e}"
                    )
                }
            }
        }
    }

    // ---------- Branding ----------

    fun updateBranding(transform: (BrandingSettings) -> BrandingSettings) {
        val updated = transform(preferences.value.branding)
        viewModelScope.launch { prefsRepo.updateBranding(updated) }
    }

    fun onBrandLogoPicked(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(appContext.filesDir, "branding").apply { mkdirs() }
                val dest = File(dir, "channel_logo_${System.currentTimeMillis()}.png")
                appContext.contentResolver.openInputStream(uri)?.use { inp ->
                    val bmp = BitmapFactory.decodeStream(inp)
                    if (bmp != null) {
                        FileOutputStream(dest).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
                        bmp.recycle()
                        prefsRepo.updateBranding(preferences.value.branding.copy(logoPath = dest.absolutePath))
                    }
                }
            }
        }
    }

    // ---------- SEO & Growth ----------

    fun onSeoTitleChanged(title: String, keyword: String) {
        val res = SeoAndGrowthEngine.analyzeTitle(title, keyword, preferences.value.lang)
        _ui.update { it.copy(seoTitle = title, seoTitleKeyword = keyword, seoTitleAnalysis = res) }
    }

    fun onTagsKeywordChanged(kw: String) {
        _ui.update { it.copy(tagsKeyword = kw) }
    }

    fun generateTags() {
        val out = SeoAndGrowthEngine.generateTags(_ui.value.tagsKeyword, preferences.value.lang)
        _ui.update { it.copy(tagsOutput = out) }
    }

    fun onDescFieldsChanged(title: String, kw: String, link: String) {
        _ui.update { it.copy(descTitle = title, descKeyword = kw, descLink = link) }
    }

    fun generateDescription() {
        val s = _ui.value
        val out = SeoAndGrowthEngine.generateDescription(s.descTitle, s.descKeyword, s.descLink, preferences.value.lang)
        _ui.update { it.copy(descOutput = out) }
    }

    fun onSubsFieldsChanged(cur: String, target: String, pct: String) {
        _ui.update { it.copy(subsCurrent = cur, subsTarget = target, subsGrowthPct = pct) }
    }

    fun calculateSubsGoal() {
        val s = _ui.value
        val out = SeoAndGrowthEngine.estimateSubscriberGoal(
            s.subsCurrent.toDoubleOrNull(),
            s.subsTarget.toDoubleOrNull(),
            s.subsGrowthPct.toDoubleOrNull(),
            preferences.value.lang
        )
        _ui.update { it.copy(subsOutput = out) }
    }

    fun onEarnFieldsChanged(views: String, lo: String, hi: String) {
        _ui.update { it.copy(earnViews = views, earnRpmLow = lo, earnRpmHigh = hi) }
    }

    fun calculateEarnings() {
        val s = _ui.value
        val out = SeoAndGrowthEngine.estimateEarnings(
            s.earnViews.toDoubleOrNull(),
            s.earnRpmLow.toDoubleOrNull(),
            s.earnRpmHigh.toDoubleOrNull(),
            preferences.value.lang
        )
        _ui.update { it.copy(earnOutput = out) }
    }

    fun onIdeaNicheChanged(niche: String) {
        _ui.update { it.copy(ideaNiche = niche) }
    }

    fun generateVideoIdeas() {
        val out = SeoAndGrowthEngine.generateVideoIdeas(_ui.value.ideaNiche, preferences.value.lang)
        _ui.update { it.copy(ideaOutput = out) }
    }

    fun toggleChecklistItem(index: Int) {
        viewModelScope.launch { prefsRepo.toggleChecklist(index) }
    }

    // ---------- History ----------

    fun setHistoryQuery(q: String) {
        _ui.update { it.copy(historyQuery = q) }
    }

    fun deleteHistoryItem(item: HistoryVideoEntity) {
        viewModelScope.launch { historyRepo.delete(item) }
    }

    fun clearHistory() {
        val all = historyVideos.value
        viewModelScope.launch { historyRepo.clearAll(all) }
    }

    fun exportHistoryVideoToGallery(item: HistoryVideoEntity) {
        val lang = preferences.value.lang
        viewModelScope.launch {
            val ok = VideoProcessor.saveVideoToDownloads(appContext, File(item.filePath), item.fileName)
            showToast(
                if (ok) {
                    if (lang == AppLang.EN) "Saved to Movies/VideoStudioPro" else "ভিডিও Movies/VideoStudioPro-তে সেভ হয়েছে"
                } else {
                    if (lang == AppLang.EN) "Could not save video" else "ভিডিও সেভ করা যায়নি"
                }
            )
        }
    }

    private suspend fun saveOutputToHistoryAndGallery(file: File, durationMs: Long, w: Int, h: Int) {
        historyRepo.insert(
            HistoryVideoEntity(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                durationMs = durationMs,
                width = w,
                height = h
            )
        )
        if (preferences.value.branding.autoSaveToGallery) {
            VideoProcessor.saveVideoToDownloads(appContext, file, file.name)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPreview()
        ttsHelper.shutdown()
    }
}
