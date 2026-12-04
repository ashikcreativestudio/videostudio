package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLang
import com.example.data.NoticeAssetLoader
import com.example.data.StudioTab
import com.example.ui.Strings
import com.example.ui.StudioUiState
import com.example.ui.components.InfoChip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HeroSlideContent(
    val kickerBn: String,
    val kickerEn: String,
    val headingBn: String,
    val headingEn: String,
    val bodyBn: String,
    val bodyEn: String
)

private val heroSlides = listOf(
    HeroSlideContent(
        "স্বাগতম", "WELCOME",
        "আপনার চ্যানেলের জন্য সম্পূর্ণ ভিডিও স্টুডিও",
        "A complete video studio for your channel",
        "স্লাইডশো, ক্লিপ কাট, AI ভয়েস ও ব্র্যান্ডিং, সবই আপনার ডিভাইসে।",
        "Slideshows, clip cuts, AI voice and branding, right on your device."
    ),
    HeroSlideContent(
        "AI অটোমেশন", "AI AUTOMATION",
        "কথা শনাক্ত, অনুবাদ ও ভয়েস ওভার, সবকিছু অটো",
        "Speech detection, translation and voice-over, fully automatic",
        "১৬টি ভাষায় অনুবাদ করুন, নিজের ডিভাইসের ভয়েসে শুনুন।",
        "Translate into 16 languages and hear it in your own device voice."
    ),
    HeroSlideContent(
        "চ্যানেল গ্রোথ", "CHANNEL GROWTH",
        "SEO ও গ্রোথ টুলসে চ্যানেল বড় করুন",
        "Grow your channel with SEO and growth tools",
        "টাইটেল, ট্যাগ, ডেসক্রিপশন ও গোল প্ল্যানার এক জায়গায়।",
        "Title, tags, description and goal planner in one place."
    )
)

private val rotatingTags = listOf(
    "স্লাইডশো" to "Slideshows",
    "ক্লিপ কাট" to "Clip cuts",
    "AI ভয়েস" to "AI voice",
    "ব্র্যান্ডিং" to "Branding",
    "SEO টুলস" to "SEO tools",
    "চ্যানেল গ্রোথ" to "Channel growth"
)

private data class HomeTileItem(
    val tab: StudioTab,
    val icon: ImageVector,
    val titleBn: String,
    val titleEn: String,
    val subBn: String,
    val subEn: String
)

private val homeTiles = listOf(
    HomeTileItem(StudioTab.STUDIO, Icons.Filled.Movie, "স্লাইডশো স্টুডিও", "Slideshow studio", "ফ্রেম, ট্রানজিশন, ভয়েস ওভার", "Frames, transitions, voice-over"),
    HomeTileItem(StudioTab.CLIPS, Icons.Filled.ContentCut, "অটো ক্লিপ কাট", "Auto clip cut", "বড় ভিডিও থেকে ক্লিপ তৈরি", "Cut long videos into clips"),
    HomeTileItem(StudioTab.AI, Icons.Filled.AutoAwesome, "AI ভয়েস ওভার", "AI voice-over", "স্ক্রিপ্ট থেকে Gemini ভয়েস", "Gemini voice from a script"),
    HomeTileItem(StudioTab.BRAND, Icons.Filled.Style, "ব্র্যান্ড ও ইফেক্ট", "Brand & effects", "লোয়ার থার্ড, লোগো, ফিল্টার, মিউজিক", "Lower third, logo, filters, music"),
    HomeTileItem(StudioTab.SEO, Icons.Filled.Search, "SEO টুলস", "SEO tools", "টাইটেল, ট্যাগ ও ডেসক্রিপশন", "Title, tags and description"),
    HomeTileItem(StudioTab.GROWTH, Icons.Filled.TrendingUp, "গ্রোথ টুলস", "Growth tools", "গোল, আয়ের হিসাব, আইডিয়া, চেকলিস্ট", "Goals, earnings, ideas, checklist")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: StudioUiState,
    historyCount: Int,
    lang: AppLang,
    onNavigate: (StudioTab) -> Unit
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Breaking-news Notice Bar
        if (uiState.notices.isNotEmpty()) {
            NoticeTickerBar(notices = uiState.notices, lang = lang)
        }

        // 2. Motion Hero Card
        MotionHeroBanner(lang = lang, onNavigate = onNavigate)

        // 3. Picture Slider (Slider_01..03.png)
        if (uiState.sliderAssets.isNotEmpty()) {
            val bitmaps = remember(uiState.sliderAssets) {
                uiState.sliderAssets.mapNotNull { name ->
                    NoticeAssetLoader.loadAssetBitmap(context, name)
                }
            }
            if (bitmaps.isNotEmpty()) {
                SliderCarousel(bitmaps = bitmaps)
            }
        }

        // 4. Stats Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InfoChip(
                text = "🎞 " + Strings.t(lang, "হিস্টরিতে ${historyCount}টি ভিডিও", "$historyCount videos in history")
            )
            InfoChip(
                text = "📢 " + Strings.t(lang, "${uiState.notices.size}টি বিজ্ঞপ্তি", "${uiState.notices.size} notices")
            )
            InfoChip(
                text = "🖼 " + Strings.t(lang, "${uiState.sliderAssets.size}টি স্লাইডার ছবি", "${uiState.sliderAssets.size} slider images")
            )
        }

        // 5. Feature Tiles Grid (2 columns on phone, responsive)
        val rows = homeTiles.chunked(2)
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    FeatureTileCard(
                        tile = tile,
                        lang = lang,
                        onClick = { onNavigate(tile.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NoticeTickerBar(notices: List<String>, lang: AppLang) {
    var timeText by remember { mutableStateOf("") }
    LaunchedEffect(lang) {
        val fmt = SimpleDateFormat("HH:mm", if (lang == AppLang.EN) Locale.UK else Locale("bn", "BD"))
        while (true) {
            timeText = fmt.format(Date())
            delay(1000L)
        }
    }

    val combinedNotice = remember(notices) {
        notices.joinToString("   ◆   ")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0A0F1E),
        border = BorderStroke(1.dp, Color(0xFF1D2742))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .background(
                        Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFBE123C)))
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                    Text(
                        text = Strings.t(lang, "বিজ্ঞপ্তি", "NOTICE"),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = combinedNotice,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .basicMarquee(iterations = Int.MAX_VALUE)
            )

            Row(
                modifier = Modifier
                    .height(44.dp)
                    .background(Color(0xFF111A33))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFE11D48)
                ) {
                    Text(
                        text = "LIVE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = timeText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun MotionHeroBanner(lang: AppLang, onNavigate: (StudioTab) -> Unit) {
    var slideIndex by remember { mutableIntStateOf(0) }
    var tagIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(9000L)
            slideIndex = (slideIndex + 1) % heroSlides.size
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2300L)
            tagIndex = (tagIndex + 1) % rotatingTags.size
        }
    }

    val slide = heroSlides[slideIndex]
    val p = MaterialTheme.colorScheme.primary
    val s = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0B0D14)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0A0D18),
                            p.copy(alpha = 0.85f),
                            s.copy(alpha = 0.85f),
                            Color(0xFF0EA5E9).copy(alpha = 0.65f)
                        )
                    )
                )
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = Strings.t(lang, slide.kickerBn, slide.kickerEn),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                AnimatedContent(
                    targetState = slide,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "heroSlide"
                ) { cur ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = Strings.t(lang, cur.headingBn, cur.headingEn),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = Strings.t(lang, cur.bodyBn, cur.bodyEn),
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = Strings.t(lang, "একই জায়গায়:", "All in one place:"),
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White
                    ) {
                        val tag = rotatingTags[tagIndex]
                        Text(
                            text = Strings.t(lang, tag.first, tag.second),
                            color = Color(0xFF111111),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Button(
                        onClick = { onNavigate(StudioTab.STUDIO) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF14161F)
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("hero_open_studio")
                    ) {
                        Text(
                            text = Strings.t(lang, "স্টুডিও খুলুন", "Open studio"),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { onNavigate(StudioTab.SEO) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("hero_open_seo")
                    ) {
                        Text(text = Strings.t(lang, "SEO টুলস", "SEO tools"))
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderCarousel(bitmaps: List<Bitmap>) {
    val pagerState = rememberPagerState(pageCount = { bitmaps.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(bitmaps.size) {
        if (bitmaps.size > 1) {
            while (true) {
                delay(5500L)
                val next = (pagerState.currentPage + 1) % bitmaps.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF05060A))
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Image(
                    bitmap = bitmaps[page].asImageBitmap(),
                    contentDescription = "Promo slide ${page + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (bitmaps.size > 1) {
                IconButton(
                    onClick = {
                        scope.launch {
                            val prev = (pagerState.currentPage - 1 + bitmaps.size) % bitmaps.size
                            pagerState.animateScrollToPage(prev)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous slide",
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = {
                        scope.launch {
                            val next = (pagerState.currentPage + 1) % bitmaps.size
                            pagerState.animateScrollToPage(next)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(8.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next slide",
                        tint = Color.White
                    )
                }
            }
        }

        if (bitmaps.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(bitmaps.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(if (active) 28.dp else 14.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (pagerState.currentPage + 1f) / bitmaps.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
        }
    }
}

@Composable
private fun FeatureTileCard(
    tile: HomeTileItem,
    lang: AppLang,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("tile_${tile.tab.route}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 1.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(104.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = Strings.t(lang, tile.titleBn, tile.titleEn),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Strings.t(lang, tile.subBn, tile.subEn),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
