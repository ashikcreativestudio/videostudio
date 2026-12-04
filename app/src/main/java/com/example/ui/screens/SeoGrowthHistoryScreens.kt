package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppLang
import com.example.data.HistoryVideoEntity
import com.example.data.SeoAndGrowthEngine
import com.example.data.StudioPreferences
import com.example.media.VideoProcessor
import com.example.ui.MainViewModel
import com.example.ui.Strings
import com.example.ui.StudioUiState
import com.example.ui.components.StepHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.VideoPlayerDialog
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SeoToolsScreen(
    uiState: StudioUiState,
    lang: AppLang,
    vm: MainViewModel
) {
    val scroll = rememberScrollState()
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title Analyzer
        StudioCard {
            StepHeader(icon = Icons.Filled.Search, title = Strings.t(lang, "টাইটেল অ্যানালাইজার", "Title analyzer"))
            OutlinedTextField(
                value = uiState.seoTitle,
                onValueChange = { vm.onSeoTitleChanged(it, uiState.seoTitleKeyword) },
                label = { Text(Strings.t(lang, "ভিডিওর টাইটেল", "Video title")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seo_title_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = uiState.seoTitleKeyword,
                onValueChange = { vm.onSeoTitleChanged(uiState.seoTitle, it) },
                label = { Text(Strings.t(lang, "মূল কিওয়ার্ড", "Main keyword")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seo_keyword_input")
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { uiState.seoTitleAnalysis.score / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
            if (uiState.seoTitleAnalysis.checks.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        uiState.seoTitleAnalysis.checks.forEach { (ok, line) ->
                            Text(
                                text = (if (ok) "✅ " else "⚠️ ") + line,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Tags & Hashtags
        StudioCard {
            StepHeader(icon = Icons.Filled.Tag, title = Strings.t(lang, "ট্যাগ ও হ্যাশট্যাগ", "Tags & hashtags"))
            OutlinedTextField(
                value = uiState.tagsKeyword,
                onValueChange = vm::onTagsKeywordChanged,
                label = { Text(Strings.t(lang, "কিওয়ার্ড", "Keyword")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tags_keyword_input")
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::generateTags,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_tags_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "ট্যাগ তৈরি করুন", "Generate tags"))
            }
            if (uiState.tagsOutput.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutputBox(
                    text = uiState.tagsOutput,
                    copyLabel = Strings.t(lang, "কপি", "Copy"),
                    onCopy = { clipboard.setText(AnnotatedString(uiState.tagsOutput)) }
                )
            }
        }

        // Description Template
        StudioCard {
            StepHeader(icon = Icons.Filled.Description, title = Strings.t(lang, "ডেসক্রিপশন টেমপ্লেট", "Description template"))
            OutlinedTextField(
                value = uiState.descTitle,
                onValueChange = { vm.onDescFieldsChanged(it, uiState.descKeyword, uiState.descLink) },
                label = { Text(Strings.t(lang, "ভিডিওর টাইটেল", "Video title")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.descKeyword,
                    onValueChange = { vm.onDescFieldsChanged(uiState.descTitle, it, uiState.descLink) },
                    label = { Text(Strings.t(lang, "কিওয়ার্ড", "Keyword")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = uiState.descLink,
                    onValueChange = { vm.onDescFieldsChanged(uiState.descTitle, uiState.descKeyword, it) },
                    label = { Text(Strings.t(lang, "চ্যানেল লিংক", "Channel link")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::generateDescription,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_desc_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "টেমপ্লেট তৈরি করুন", "Create template"))
            }
            if (uiState.descOutput.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutputBox(
                    text = uiState.descOutput,
                    copyLabel = Strings.t(lang, "কপি", "Copy"),
                    onCopy = { clipboard.setText(AnnotatedString(uiState.descOutput)) }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun GrowthToolsScreen(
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
        // Subscriber Goal
        StudioCard {
            StepHeader(icon = Icons.Filled.TrackChanges, title = Strings.t(lang, "সাবস্ক্রাইবার গোল", "Subscriber goal"))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.subsCurrent,
                    onValueChange = { vm.onSubsFieldsChanged(it, uiState.subsTarget, uiState.subsGrowthPct) },
                    label = { Text(Strings.t(lang, "বর্তমান সাবস্ক্রাইবার", "Current subscribers")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = uiState.subsTarget,
                    onValueChange = { vm.onSubsFieldsChanged(uiState.subsCurrent, it, uiState.subsGrowthPct) },
                    label = { Text(Strings.t(lang, "লক্ষ্য", "Target")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = uiState.subsGrowthPct,
                onValueChange = { vm.onSubsFieldsChanged(uiState.subsCurrent, uiState.subsTarget, it) },
                label = { Text(Strings.t(lang, "প্রতি মাসে প্রত্যাশিত বৃদ্ধি (%)", "Expected monthly growth (%)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::calculateSubsGoal,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_subs_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "হিসাব করুন", "Calculate"))
            }
            if (uiState.subsOutput.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutputBox(text = uiState.subsOutput)
            }
        }

        // Earnings Estimator
        StudioCard {
            StepHeader(icon = Icons.Filled.AttachMoney, title = Strings.t(lang, "আয়ের আনুমানিক হিসাব", "Earnings estimator"))
            OutlinedTextField(
                value = uiState.earnViews,
                onValueChange = { vm.onEarnFieldsChanged(it, uiState.earnRpmLow, uiState.earnRpmHigh) },
                label = { Text(Strings.t(lang, "মাসিক ভিউ", "Monthly views")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.earnRpmLow,
                    onValueChange = { vm.onEarnFieldsChanged(uiState.earnViews, it, uiState.earnRpmHigh) },
                    label = { Text(Strings.t(lang, "RPM সর্বনিম্ন ($)", "RPM low ($)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = uiState.earnRpmHigh,
                    onValueChange = { vm.onEarnFieldsChanged(uiState.earnViews, uiState.earnRpmLow, it) },
                    label = { Text(Strings.t(lang, "RPM সর্বোচ্চ ($)", "RPM high ($)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::calculateEarnings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_earnings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "হিসাব করুন", "Calculate"))
            }
            if (uiState.earnOutput.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutputBox(text = uiState.earnOutput)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = Strings.t(
                    lang,
                    "আপনার নিজের YouTube Studio-র RPM দিন। এটি শুধু আনুমানিক হিসাব।",
                    "Use the RPM shown in your own YouTube Studio. This is only an estimate."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Video Idea Generator
        StudioCard {
            StepHeader(icon = Icons.Filled.Lightbulb, title = Strings.t(lang, "ভিডিও আইডিয়া জেনারেটর", "Video idea generator"))
            OutlinedTextField(
                value = uiState.ideaNiche,
                onValueChange = vm::onIdeaNicheChanged,
                label = { Text(Strings.t(lang, "আপনার নিশ বা বিষয়", "Your niche or topic")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = vm::generateVideoIdeas,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_ideas_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(Strings.t(lang, "আইডিয়া দিন", "Get ideas"))
            }
            if (uiState.ideaOutput.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutputBox(text = uiState.ideaOutput)
            }
        }

        // Channel Checklist
        StudioCard {
            StepHeader(icon = Icons.Filled.CheckCircle, title = Strings.t(lang, "চ্যানেল চেকলিস্ট", "Channel checklist"))
            val items = SeoAndGrowthEngine.channelChecklist(lang)
            items.forEachIndexed { idx, label ->
                val checked = idx in prefs.checklistIndices
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.toggleChecklistItem(idx) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { vm.toggleChecklistItem(idx) }
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun HistoryScreen(
    uiState: StudioUiState,
    videos: List<HistoryVideoEntity>,
    lang: AppLang,
    vm: MainViewModel
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()
    var playTarget by remember { mutableStateOf<HistoryVideoEntity?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val q = uiState.historyQuery.trim().lowercase(Locale.ROOT)
    val filtered = if (q.isEmpty()) videos else videos.filter { it.fileName.lowercase(Locale.ROOT).contains(q) }
    val totalMb = String.format(Locale.US, "%.1f", videos.sumOf { it.sizeBytes } / 1048576.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioCard {
            StepHeader(
                icon = Icons.Filled.History,
                title = Strings.t(lang, "হিস্টরি (এই ডিভাইসে সেভ থাকে)", "History (saved on this device)")
            )

            OutlinedTextField(
                value = uiState.historyQuery,
                onValueChange = vm::setHistoryQuery,
                label = { Text(Strings.t(lang, "🔎 হিস্টরিতে খুঁজুন (নাম দিয়ে)…", "🔎 Search history (by name)…")) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            if (videos.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = Strings.t(
                        lang,
                        "মোট ${videos.size}টি ভিডিও • $totalMb MB",
                        "Total ${videos.size} videos • $totalMb MB"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))
            if (filtered.isEmpty()) {
                Text(
                    text = Strings.t(
                        lang,
                        "এখনো কোনো ভিডিও নেই। তৈরি করা ভিডিও এখানে নিজে থেকে সেভ হবে।",
                        "No videos yet. Videos you make are saved here automatically."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEach { item ->
                        val f = File(item.filePath)
                        val mb = String.format(Locale.US, "%.1f MB", item.sizeBytes / 1048576.0)
                        val dateStr = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(item.createdAt))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$dateStr • ${formatMs(item.durationMs)} • ${item.width}×${item.height} • $mb",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { if (f.exists()) playTarget = item },
                                        enabled = f.exists(),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(Strings.t(lang, "প্লে", "Play"), maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { vm.exportHistoryVideoToGallery(item) },
                                        enabled = f.exists(),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(Strings.t(lang, "সেভ", "Save"), maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (f.exists()) VideoProcessor.shareFile(context, f, "video/mp4", item.fileName)
                                        },
                                        enabled = f.exists(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "Share", modifier = Modifier.size(18.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { vm.deleteHistoryItem(item) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (videos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { confirmClear = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Text(Strings.t(lang, "সব মুছে ফেলুন", "Clear all"))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    playTarget?.let { target ->
        VideoPlayerDialog(
            videoFile = File(target.filePath),
            title = target.fileName,
            onDismiss = { playTarget = null }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(Strings.t(lang, "হিস্টরি মুছুন", "Clear history")) },
            text = { Text(Strings.t(lang, "হিস্টরির সব ভিডিও মুছে ফেলবেন?", "Delete all saved videos from history?")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearHistory()
                    confirmClear = false
                }) {
                    Text(Strings.t(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(Strings.t(lang, "বাতিল", "Cancel"))
                }
            }
        )
    }
}

@Composable
private fun OutputBox(
    text: String,
    copyLabel: String? = null,
    onCopy: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
        if (copyLabel != null && onCopy != null) {
            OutlinedButton(
                onClick = onCopy,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(copyLabel)
            }
        }
    }
}
