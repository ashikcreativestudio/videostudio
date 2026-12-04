package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.AppLang
import com.example.data.AspectPreset
import com.example.data.AutoLanguageOption
import com.example.data.ImageAnimation
import com.example.data.SlideTransition
import com.example.data.VoiceMode
import com.example.media.VideoProcessor
import com.example.ui.MainViewModel
import com.example.ui.Strings
import com.example.ui.StudioUiState
import com.example.ui.components.AudioPreviewBar
import com.example.ui.components.InfoChip
import com.example.ui.components.StepHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioDropdown
import com.example.ui.components.VideoPlayerDialog
import java.io.File
import kotlin.math.ceil
import kotlin.math.min

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioScreen(
    uiState: StudioUiState,
    lang: AppLang,
    vm: MainViewModel
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    var showVideoPlayer by remember { mutableStateOf<File?>(null) }
    var micPermissionDenied by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.onVideoPicked(uri)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.onVoiceAudioPicked(uri)
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            vm.startMicRecordingWithCountdown()
        } else {
            micPermissionDenied = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // STEP 1: Video & Frame Settings
        StudioCard {
            StepHeader(badgeText = "1", title = Strings.t(lang, "ভিডিও ও ফ্রেম সেটিংস", "Video & frame settings"))

            Surface(
                onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_studio_video_button"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideoFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = uiState.videoMeta?.let { "✅ ${it.fileName}" }
                            ?: Strings.t(lang, "📁 ভিডিও বেছে নিন", "📁 Choose a video"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (uiState.videoMeta != null) {
                val durSec = uiState.videoMeta.durationMs / 1000.0
                val interval = uiState.frameIntervalSec.toFloatOrNull()?.coerceAtLeast(0.5f) ?: 3f
                val estFrames = min(ceil(durSec / interval).toInt(), 300)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoChip("⏱ ${formatMs(uiState.videoMeta.durationMs)}")
                    InfoChip("📐 ${uiState.videoMeta.width}×${uiState.videoMeta.height}")
                    InfoChip(
                        "🖼 " + Strings.t(lang, "আনুমানিক ফ্রেম: $estFrames", "Est. frames: $estFrames")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.frameIntervalSec,
                    onValueChange = vm::updateFrameInterval,
                    label = { Text(Strings.t(lang, "প্রতি কত সেকেন্ডে ফ্রেম", "Seconds per frame")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("frame_interval_input")
                )
                OutlinedTextField(
                    value = uiState.slideDurationSec,
                    onValueChange = vm::updateSlideDuration,
                    label = { Text(Strings.t(lang, "প্রতি স্লাইডের সময়", "Seconds per slide")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("slide_duration_input")
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = vm::extractFrames,
                enabled = uiState.pickedVideoUri != null && !uiState.isExtracting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extract_frames_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "ফ্রেম বের করুন", "Extract frames"))
            }

            if (uiState.isExtracting || uiState.extractTotal > 0) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(uiState.extractStatus, style = MaterialTheme.typography.bodyMedium)
                    Text("${uiState.extractProgress}%", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.extractProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${uiState.extractCurrent} / ${uiState.extractTotal} " +
                        Strings.t(lang, "ফ্রেম সংগ্রহ হয়েছে", "frames collected"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (uiState.frames.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = Strings.t(
                        lang,
                        "🗑 কোনো ফ্রেম বাদ দিতে থাম্বনেইলের ✕ চাপুন। মুছলে নম্বর নিজে থেকে ঠিক হয়ে যাবে।",
                        "🗑 Tap ✕ on a thumbnail to remove a frame. Numbers update automatically."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(uiState.frames, key = { _, f -> f.id }) { idx, frame ->
                        Box(
                            modifier = Modifier
                                .width(136.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                                .clickable { vm.renderStillPreview(idx) }
                        ) {
                            AsyncImage(
                                model = File(frame.imagePath),
                                contentDescription = "Frame ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = formatMs(frame.timestampMs),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            IconButton(
                                onClick = { vm.deleteFrame(idx) },
                                enabled = !uiState.isRenderingSlideshow && !uiState.isAnalyzingAudio && !uiState.isPreviewPlaying,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xE6DC2626))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Delete frame",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // STEP 2: Voice-Over
        StudioCard {
            StepHeader(badgeText = "2", title = Strings.t(lang, "ভয়েস ওভার", "Voice-over"))

            StudioDropdown(
                label = Strings.t(lang, "ভয়েস মোড", "Voice mode"),
                items = VoiceMode.entries,
                selectedItem = uiState.voiceMode,
                itemLabel = { Strings.voiceModeLabel(it, lang) },
                onItemSelected = vm::setVoiceMode,
                testTag = "voice_mode_dropdown"
            )

            when (uiState.voiceMode) {
                VoiceMode.NONE -> Unit
                VoiceMode.FILE -> {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_voice_audio_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            uiState.voiceAudioName.ifEmpty {
                                Strings.t(lang, "অডিও ফাইল বেছে নিন", "Choose audio file")
                            }
                        )
                    }
                    if (uiState.generatedVoiceFile != null && uiState.generatedVoiceFile.exists()) {
                        Spacer(Modifier.height(8.dp))
                        AudioPreviewBar(
                            audioFile = uiState.generatedVoiceFile,
                            label = "✨ ${uiState.generatedVoiceFile.name}"
                        )
                    }
                }
                VoiceMode.AUTO -> {
                    Spacer(Modifier.height(10.dp))
                    StudioDropdown(
                        label = Strings.t(lang, "ভয়েস ওভারের ভাষা", "Voice-over language"),
                        items = AutoLanguageOption.entries,
                        selectedItem = uiState.autoTargetLang,
                        itemLabel = { it.displayLabel },
                        onItemSelected = vm::setAutoLanguage,
                        testTag = "auto_lang_dropdown"
                    )
                    if (uiState.deviceVoices.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val currentVoice = uiState.deviceVoices.find { it.name == uiState.selectedDeviceVoice }
                            ?: uiState.deviceVoices.first()
                        StudioDropdown(
                            label = Strings.t(lang, "ভয়েস (আপনার ডিভাইসের)", "Voice (from your device)"),
                            items = uiState.deviceVoices,
                            selectedItem = currentVoice,
                            itemLabel = { it.displayLabel },
                            onItemSelected = { vm.setDeviceVoice(it.name) },
                            testTag = "device_voice_dropdown"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = vm::analyzeVideoAudioForAutoVoice,
                        enabled = uiState.frames.isNotEmpty() && !uiState.isAnalyzingAudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyze_audio_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(Strings.t(lang, "🎧 অডিও বিশ্লেষণ ও অনুবাদ করুন", "🎧 Analyse audio & translate"))
                    }
                    if (uiState.isAnalyzingAudio || uiState.analyzeStatus.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        if (uiState.isAnalyzingAudio) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = uiState.analyzeStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (uiState.autoSegments.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.autoSegments.forEachIndexed { idx, segText ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = segText,
                                        onValueChange = { vm.updateAutoSegment(idx, it) },
                                        placeholder = {
                                            Text(Strings.t(lang, "(এই স্লাইডে কোনো কথা নেই)", "(No speech in this slide)"))
                                        },
                                        modifier = Modifier.weight(1f),
                                        maxLines = 4
                                    )
                                }
                            }
                        }
                    }
                }
                VoiceMode.MIC -> {
                    Spacer(Modifier.height(10.dp))
                    if (uiState.micCountdown > 0) {
                        Text(
                            text = Strings.t(
                                lang,
                                "মাইকে বলার জন্য প্রস্তুত হন… ${uiState.micCountdown}",
                                "Get ready to speak… ${uiState.micCountdown}"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(
                        onClick = {
                            if (uiState.isRecordingMic) {
                                vm.stopMicRecording()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    vm.startMicRecordingWithCountdown()
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isRecordingMic) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mic_record_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isRecordingMic) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (uiState.isRecordingMic) {
                                Strings.t(lang, "রেকর্ডিং থামান", "Stop recording")
                            } else {
                                Strings.t(lang, "মাইকে রেকর্ড শুরু করুন", "Start mic recording")
                            }
                        )
                    }
                    if (micPermissionDenied) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = Strings.t(
                                lang,
                                "মাইক্রোফোনের অনুমতি প্রয়োজন। অনুগ্রহ করে অ্যাপ সেটিংস থেকে অনুমতি দিন।",
                                "Microphone permission is required to record live voice-over."
                            ),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (uiState.micRecordedFile != null && uiState.micRecordedFile.exists() && !uiState.isRecordingMic) {
                        Spacer(Modifier.height(8.dp))
                        AudioPreviewBar(
                            audioFile = uiState.micRecordedFile,
                            label = "🎙 ${uiState.micRecordedFile.name}"
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = Strings.t(
                    lang,
                    "ফাইল বা মাইক মোডে ভয়েস নিজে দিতে হয়। অটো মোডে Gemini AI ভিডিওর কথা শনাক্ত ও অনুবাদ করে ডিভাইসের ভয়েসে তৈরি করে।",
                    "In file or mic mode you provide the voice yourself. In auto mode, Gemini AI transcribes and translates speech into your device voice."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // STEP 3: Create Video & Preview
        StudioCard {
            StepHeader(badgeText = "3", title = Strings.t(lang, "ভিডিও তৈরি ও প্রিভিউ", "Create video & preview"))

            StudioDropdown(
                label = Strings.t(lang, "ভিডিওর আকার (Aspect ratio)", "Aspect ratio"),
                items = AspectPreset.entries,
                selectedItem = uiState.aspectPreset,
                itemLabel = { "${it.label} (${it.width}×${it.height})" },
                onItemSelected = vm::setAspectPreset,
                testTag = "aspect_dropdown"
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioDropdown(
                    label = Strings.t(lang, "স্লাইড ট্রানজিশন", "Slide transition"),
                    items = SlideTransition.entries,
                    selectedItem = uiState.slideTransition,
                    itemLabel = { Strings.transitionLabel(it, lang) },
                    onItemSelected = vm::setSlideTransition,
                    modifier = Modifier.weight(1f),
                    testTag = "transition_dropdown"
                )
                StudioDropdown(
                    label = Strings.t(lang, "ছবির অ্যানিমেশন", "Image animation"),
                    items = ImageAnimation.entries,
                    selectedItem = uiState.imageAnimation,
                    itemLabel = { Strings.animLabel(it, lang) },
                    onItemSelected = vm::setImageAnimation,
                    modifier = Modifier.weight(1f),
                    testTag = "animation_dropdown"
                )
            }

            Spacer(Modifier.height(12.dp))
            val ratio = uiState.aspectPreset.width.toFloat() / uiState.aspectPreset.height.toFloat()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.previewBitmap != null) {
                    Image(
                        bitmap = uiState.previewBitmap.asImageBitmap(),
                        contentDescription = "Slideshow canvas preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(54.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = vm::toggleAnimationPreview,
                enabled = uiState.frames.isNotEmpty() && !uiState.isRenderingSlideshow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preview_animation_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (uiState.isPreviewPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (uiState.isPreviewPlaying) {
                        Strings.t(lang, "প্রিভিউ থামান", "Stop preview")
                    } else {
                        Strings.t(lang, "▶ অ্যানিমেশন প্রিভিউ (রেকর্ড ছাড়া)", "▶ Animation preview (no recording)")
                    }
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = vm::exportCurrentThumbnail,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "থাম্বনেইল", "Thumbnail"), maxLines = 1)
                }
                OutlinedButton(
                    onClick = vm::exportSrtSubtitles,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(Strings.t(lang, "সাবটাইটেল (.srt)", "Subtitles (.srt)"), maxLines = 1)
                }
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::createSlideshowVideo,
                enabled = uiState.frames.isNotEmpty() && !uiState.isRenderingSlideshow && !uiState.isPreviewPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_slideshow_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "স্লাইডশো ভিডিও তৈরি করুন", "Create slideshow video"))
            }

            if (uiState.isRenderingSlideshow) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(uiState.renderStatus, style = MaterialTheme.typography.bodyMedium)
                    Text("${uiState.renderProgress}%", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.renderProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }

            if (uiState.studioMessage.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = uiState.studioMessage,
                    color = if (uiState.studioError) MaterialTheme.colorScheme.error else Color(0xFF16A34A),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (uiState.latestRenderedFile != null && uiState.latestRenderedFile.exists()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showVideoPlayer = uiState.latestRenderedFile },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(Strings.t(lang, "প্রিভিউ দেখুন", "Preview video"))
                    }
                    OutlinedButton(
                        onClick = {
                            VideoProcessor.shareFile(
                                context,
                                uiState.latestRenderedFile,
                                "video/mp4",
                                uiState.latestRenderedFile.name
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(Strings.t(lang, "শেয়ার", "Share"))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    showVideoPlayer?.let { file ->
        VideoPlayerDialog(
            videoFile = file,
            title = file.name,
            onDismiss = { showVideoPlayer = null }
        )
    }
}

fun formatMs(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
