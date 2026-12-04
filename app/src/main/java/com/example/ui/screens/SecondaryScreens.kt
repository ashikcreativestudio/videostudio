package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AppLang
import com.example.data.GeminiVoiceOption
import com.example.data.StudioPreferences
import com.example.data.VideoFilter
import com.example.ui.AiTaskState
import com.example.ui.MainViewModel
import com.example.ui.Strings
import com.example.ui.StudioUiState
import com.example.ui.components.AudioPreviewBar
import com.example.ui.components.StepHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioDropdown
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoClipCutScreen(
    uiState: StudioUiState,
    lang: AppLang,
    vm: MainViewModel
) {
    val scroll = rememberScrollState()
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.onClipVideoPicked(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioCard {
            StepHeader(icon = Icons.Filled.ContentCut, title = Strings.t(lang, "অটো ক্লিপ কাট", "Auto clip cut"))

            OutlinedButton(
                onClick = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pick_clip_video_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.VideoFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    uiState.clipVideoMeta?.fileName ?: Strings.t(lang, "ভিডিও বেছে নিন", "Choose a video")
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.clipLengthSec,
                onValueChange = vm::updateClipLength,
                label = { Text(Strings.t(lang, "প্রতি কত সেকেন্ড পরপর কাটবে", "Cut every (seconds)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clip_length_input")
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.updateClipLength("3") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(Strings.t(lang, "৩ সেকেন্ড", "3 seconds"))
                }
                OutlinedButton(
                    onClick = { vm.updateClipLength("5") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(Strings.t(lang, "৫ সেকেন্ড", "5 seconds"))
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.setClipShuffle(!uiState.clipShuffle) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = uiState.clipShuffle,
                    onCheckedChange = vm::setClipShuffle
                )
                Spacer(Modifier.width(10.dp))
                Text(Strings.t(lang, "ক্লিপের ক্রম এলোমেলো করুন", "Shuffle clip order"))
            }

            val selectedCount = uiState.clips.count { it.selected }
            Text(
                text = if (uiState.clips.isEmpty()) {
                    Strings.t(lang, "ভিডিও বেছে নিন", "Choose a video")
                } else {
                    Strings.t(
                        lang,
                        "$selectedCount / ${uiState.clips.size} ক্লিপ নির্বাচিত",
                        "$selectedCount / ${uiState.clips.size} clips selected"
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.clips.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.clips.forEach { clip ->
                        Surface(
                            onClick = { vm.toggleClipSelection(clip.index) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (clip.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (clip.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 10.dp, start = 2.dp)
                            ) {
                                Checkbox(
                                    checked = clip.selected,
                                    onCheckedChange = { vm.toggleClipSelection(clip.index) }
                                )
                                Text(
                                    text = "#${clip.index} ${formatMs(clip.startMs)}–${formatMs(clip.endMs)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = Strings.t(
                    lang,
                    "অপ্রয়োজনীয় ক্লিপের টিক তুলে দিলে তা বাদ যাবে। ট্রানজিশন, ফিল্টার, মিউজিক ও লোয়ার থার্ড ব্র্যান্ড সেটিং অনুযায়ী যুক্ত হবে।",
                    "Uncheck clips to exclude them. Transitions, filters, music and lower thirds apply from your settings."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = vm::renderClipCutVideo,
                enabled = uiState.clips.any { it.selected } && !uiState.isRenderingClips,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("render_clips_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "ক্লিপ কাট ভিডিও রেন্ডার করুন", "Render clip-cut video"))
            }

            if (uiState.isRenderingClips || uiState.clipRenderStatus.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                if (uiState.isRenderingClips) {
                    LinearProgressIndicator(
                        progress = { uiState.clipRenderProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = uiState.clipRenderStatus,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun AiVoiceScreen(
    uiState: StudioUiState,
    prefs: StudioPreferences,
    lang: AppLang,
    vm: MainViewModel
) {
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioCard {
            StepHeader(
                icon = Icons.Filled.AutoAwesome,
                title = Strings.t(lang, "Gemini AI ভয়েস ওভার (স্ক্রিপ্ট থেকে)", "Gemini AI voice-over (from script)")
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = Strings.t(
                        lang,
                        "✨ Firebase AI Logic দ্বারা সুরক্ষিত — কোনো API Key ছাড়াই Gemini 3.1 Flash TTS ব্যবহার করুন।",
                        "✨ Powered securely by Firebase AI Logic — no API key needed for Gemini 3.1 Flash TTS."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioDropdown(
                    label = Strings.t(lang, "ভয়েস", "Voice"),
                    items = GeminiVoiceOption.entries,
                    selectedItem = prefs.aiVoice,
                    itemLabel = { it.voiceName },
                    onItemSelected = vm::setAiVoice,
                    modifier = Modifier.weight(1f),
                    testTag = "gemini_voice_dropdown"
                )
                OutlinedTextField(
                    value = prefs.aiStyle,
                    onValueChange = vm::setAiStyle,
                    label = { Text(Strings.t(lang, "স্টাইল (ঐচ্ছিক)", "Style (optional)")) },
                    placeholder = { Text(Strings.t(lang, "যেমন: Say calmly", "e.g. Say calmly")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.aiScript,
                onValueChange = vm::setAiScript,
                label = { Text(Strings.t(lang, "স্ক্রিপ্ট (বাংলা, English বা যেকোনো ভাষা)", "Script (any language)")) },
                placeholder = { Text(Strings.t(lang, "এখানে স্ক্রিপ্ট লিখুন…", "Write your script here…")) },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_script_input")
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = vm::generateGeminiVoice,
                    enabled = uiState.aiState !is AiTaskState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("generate_ai_voice_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(Strings.t(lang, "ভয়েস তৈরি করুন", "Generate voice"))
                }
                OutlinedButton(
                    onClick = vm::importAutoSegmentsToAiScript,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(Strings.t(lang, "অটো মোডের টেক্সট নিন", "Use auto-mode text"), maxLines = 1)
                }
            }

            Spacer(Modifier.height(10.dp))
            when (val st = uiState.aiState) {
                AiTaskState.Idle -> Unit
                is AiTaskState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(st.status, style = MaterialTheme.typography.bodyMedium)
                }
                is AiTaskState.Success -> {
                    Text(
                        text = st.message,
                        color = Color(0xFF16A34A),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                is AiTaskState.Error -> {
                    Text(
                        text = st.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            val previewFile = uiState.aiPreviewFile
            if (previewFile != null && previewFile.exists()) {
                Spacer(Modifier.height(10.dp))
                AudioPreviewBar(
                    audioFile = previewFile,
                    label = "🔊 ${previewFile.name}"
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private val brandColorPresets = listOf(
    0xFF6366F1.toInt(),
    0xFFE11D48.toInt(),
    0xFF0EA5E9.toInt(),
    0xFF10B981.toInt(),
    0xFFF59E0B.toInt(),
    0xFF8B5CF6.toInt()
)

@Composable
fun BrandingEffectsScreen(
    uiState: StudioUiState,
    prefs: StudioPreferences,
    lang: AppLang,
    vm: MainViewModel
) {
    val scroll = rememberScrollState()
    val branding = prefs.branding

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) vm.onBrandLogoPicked(uri)
    }

    val bgmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) vm.onBgmPicked(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Channel Branding & Lower Third
        StudioCard {
            StepHeader(
                icon = Icons.Filled.Style,
                title = Strings.t(lang, "চ্যানেল ব্র্যান্ডিং ও লোয়ার থার্ড", "Channel branding & lower third")
            )

            OutlinedTextField(
                value = branding.channelName,
                onValueChange = { v -> vm.updateBranding { it.copy(channelName = v) } },
                label = { Text(Strings.t(lang, "চ্যানেলের নাম", "Channel name")) },
                placeholder = { Text(Strings.t(lang, "যেমন: Dark America", "e.g. Dark America")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_name_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = branding.tagline,
                onValueChange = { v -> vm.updateBranding { it.copy(tagline = v) } },
                label = { Text(Strings.t(lang, "ট্যাগলাইন / উপাধি", "Tagline")) },
                placeholder = { Text(Strings.t(lang, "যেমন: Subscribe for more", "e.g. Subscribe for more")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(Strings.t(lang, "লোগো (PNG/JPG)", "Logo (PNG/JPG)"))
                }
                if (branding.logoPath != null && File(branding.logoPath).exists()) {
                    AsyncImage(
                        model = File(branding.logoPath),
                        contentDescription = "Channel logo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = Strings.t(lang, "থিম রং", "Theme colour"),
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                brandColorPresets.forEach { argb ->
                    val selected = branding.accentColorInt == argb
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { vm.updateBranding { it.copy(accentColorInt = argb) } }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = branding.lowerThirdDelaySec.toString(),
                    onValueChange = { s ->
                        s.toFloatOrNull()?.let { f -> vm.updateBranding { it.copy(lowerThirdDelaySec = f) } }
                    },
                    label = { Text(Strings.t(lang, "কত সেকেন্ড পরে আসবে", "Appears after (s)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = branding.lowerThirdDurationSec.toString(),
                    onValueChange = { s ->
                        s.toFloatOrNull()?.let { f -> vm.updateBranding { it.copy(lowerThirdDurationSec = f) } }
                    },
                    label = { Text(Strings.t(lang, "কতক্ষণ দেখাবে (০=সবসময়)", "Show for (0=always)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.updateBranding { it.copy(watermarkEnabled = !it.watermarkEnabled) } },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = branding.watermarkEnabled,
                    onCheckedChange = { checked -> vm.updateBranding { it.copy(watermarkEnabled = checked) } }
                )
                Text(Strings.t(lang, "কোণায় লোগো ওয়াটারমার্ক স্থায়ীভাবে রাখুন", "Keep a logo watermark in the corner"))
            }
        }

        // Filters, Music & Save
        StudioCard {
            StepHeader(
                icon = Icons.Filled.Palette,
                title = Strings.t(lang, "ফিল্টার, মিউজিক ও সেভ", "Filters, music & saving")
            )

            StudioDropdown(
                label = Strings.t(lang, "ভিডিও ফিল্টার", "Video filter"),
                items = VideoFilter.entries,
                selectedItem = uiState.videoFilter,
                itemLabel = { Strings.filterLabel(it, lang) },
                onItemSelected = vm::setVideoFilter,
                testTag = "video_filter_dropdown"
            )

            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { bgmPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.AudioFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    uiState.bgmName.ifEmpty {
                        Strings.t(lang, "ব্যাকগ্রাউন্ড মিউজিক বেছে নিন", "Choose background music")
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = Strings.t(lang, "মিউজিক ভলিউম:", "Music volume:") + " ${(uiState.bgmVolume * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = uiState.bgmVolume,
                onValueChange = vm::setBgmVolume,
                valueRange = 0f..1f
            )

            Text(
                text = Strings.t(lang, "ভিডিওর মূল অডিও ভলিউম (ক্লিপ মোড):", "Original video audio volume (clip mode):") +
                    " ${(uiState.videoAudioVolume * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = uiState.videoAudioVolume,
                onValueChange = vm::setVideoAudioVolume,
                valueRange = 0f..1f
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.updateBranding { it.copy(autoSaveToGallery = !it.autoSaveToGallery) } },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = branding.autoSaveToGallery,
                    onCheckedChange = { checked -> vm.updateBranding { it.copy(autoSaveToGallery = checked) } }
                )
                Text(Strings.t(lang, "রেন্ডার শেষে অটো গ্যালারিতে সেভ করুন", "Auto-save to Movies when rendering finishes"))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
