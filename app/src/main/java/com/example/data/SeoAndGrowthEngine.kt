package com.example.data

import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

data class TitleAnalysisResult(
    val score: Int,
    val checks: List<Pair<Boolean, String>>
)

object SeoAndGrowthEngine {
    private val powerWords = listOf(
        "best", "top", "how", "why", "secret", "ultimate", "free", "easy", "new", "guide",
        "সেরা", "সহজ", "কীভাবে", "কেন", "রহস্য", "ফ্রি", "নতুন", "গাইড"
    )

    private val numberRegex = Regex("[\\d\\u09E6-\\u09EF]")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}]")

    fun analyzeTitle(titleRaw: String, keywordRaw: String, lang: AppLang): TitleAnalysisResult {
        val s = titleRaw.trim()
        if (s.isEmpty()) return TitleAnalysisResult(0, emptyList())
        val k = keywordRaw.trim().lowercase(Locale.ROOT)
        val l = s.lowercase(Locale.ROOT)
        val len = s.codePointCount(0, s.length)
        var score = 0
        val checks = mutableListOf<Pair<Boolean, String>>()

        fun check(ok: Boolean, bnYes: String, enYes: String, bnNo: String, enNo: String) {
            if (ok) score += 20
            val msg = if (lang == AppLang.EN) (if (ok) enYes else enNo) else (if (ok) bnYes else bnNo)
            checks.add(ok to msg)
        }

        check(
            len in 30..60,
            "দৈর্ঘ্য $len অক্ষর, ঠিক আছে",
            "Length $len characters, good",
            "দৈর্ঘ্য $len অক্ষর; ৩০–৬০ রাখা ভালো",
            "Length $len characters; aim for 30–60"
        )
        check(
            k.isNotEmpty() && l.contains(k),
            "কিওয়ার্ড টাইটেলে আছে",
            "Keyword is in the title",
            "কিওয়ার্ড টাইটেলে নেই",
            "Keyword is missing from the title"
        )
        val idx = if (k.isNotEmpty()) l.indexOf(k) else -1
        check(
            k.isNotEmpty() && idx in 0..25,
            "কিওয়ার্ড শুরুর দিকে আছে",
            "Keyword is near the start",
            "কিওয়ার্ড শুরুর দিকে আনুন",
            "Move the keyword closer to the start"
        )
        check(
            numberRegex.containsMatchIn(s),
            "টাইটেলে সংখ্যা আছে",
            "Contains a number",
            "একটি সংখ্যা যোগ করুন (যেমন: ৫টি উপায়)",
            "Add a number (e.g. 5 ways)"
        )
        check(
            powerWords.any { l.contains(it) },
            "আকর্ষণীয় শব্দ আছে",
            "Contains an attention word",
            "আকর্ষণীয় শব্দ যোগ করুন (সেরা, সহজ, কীভাবে…)",
            "Add an attention word (best, easy, how…)"
        )
        return TitleAnalysisResult(score, checks)
    }

    fun generateTags(keywordRaw: String, lang: AppLang): String {
        val k = keywordRaw.trim()
        if (k.isEmpty()) return ""
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val base = listOf(
            k,
            "$k $year",
            "best $k",
            "$k tutorial",
            "$k for beginners",
            "how to $k",
            "$k bangla",
            "$k বাংলা",
            "$k explained",
            "$k tips",
            "top $k",
            "$k ideas"
        )
        val tags = mutableListOf<String>()
        var len = 0
        for (item in base) {
            if (len + item.length + 2 > 500) break
            tags.add(item)
            len += item.length + 2
        }
        val hashtags = k.split(Regex("\\s+"))
            .take(3)
            .map { "#" + it.replace(nonWordRegex, "") }
            .filter { it.length > 1 }
        val countLabel = if (lang == AppLang.EN) "Characters: $len/500" else "অক্ষর: $len/500"
        return buildString {
            append(tags.joinToString(", "))
            if (hashtags.isNotEmpty()) {
                append("\n\n")
                append(hashtags.joinToString(" "))
            }
            append("\n\n")
            append(countLabel)
        }
    }

    fun generateDescription(titleRaw: String, keywordRaw: String, linkRaw: String, lang: AppLang): String {
        val ti = titleRaw.trim()
        if (ti.isEmpty()) return ""
        val k = keywordRaw.trim()
        val ln = linkRaw.trim()
        val intro = if (lang == AppLang.EN) "In this video: " else "এই ভিডিওতে জানবেন: "
        val tsTitle = if (lang == AppLang.EN) "⏱ Timestamps" else "⏱ টাইমস্ট্যাম্প"
        val tsIntro = if (lang == AppLang.EN) "Intro" else "ভূমিকা"
        val sub = if (lang == AppLang.EN) "🔔 Subscribe: " else "🔔 সাবস্ক্রাইব করুন: "
        val links = if (lang == AppLang.EN) "🔗 Useful links: …" else "🔗 দরকারি লিংক: …"
        val firstTag = if (k.isNotEmpty()) {
            val cleaned = k.split(Regex("\\s+")).firstOrNull()?.replace(nonWordRegex, "").orEmpty()
            if (cleaned.isNotEmpty()) "#$cleaned" else ""
        } else ""

        return listOf(
            ti + (if (k.isNotEmpty()) " | $k" else ""),
            "",
            intro + (k.ifEmpty { ti }) + "…",
            "",
            tsTitle,
            "00:00 $tsIntro",
            "00:30 …",
            "01:30 …",
            "",
            if (ln.isNotEmpty()) "$sub$ln" else "",
            links,
            "",
            firstTag
        ).joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun estimateSubscriberGoal(current: Double?, target: Double?, monthlyPct: Double?, lang: AppLang): String {
        val a = current ?: 0.0
        val b = target ?: 0.0
        val g = monthlyPct ?: 0.0
        if (!(a > 0 && b > a && g > 0)) {
            return if (lang == AppLang.EN) {
                "Enter current < target and growth > 0"
            } else {
                "বর্তমান < লক্ষ্য এবং বৃদ্ধি > ০ দিন"
            }
        }
        val months = ceil(ln(b / a) / ln(1.0 + g / 100.0)).toInt()
        val years = String.format(Locale.US, "%.1f", months / 12.0)
        return if (lang == AppLang.EN) {
            "At $g% growth per month it takes about $months months (~$years years)."
        } else {
            "প্রতি মাসে $g% বাড়লে প্রায় $months মাস লাগবে (প্রায় $years বছর)।"
        }
    }

    fun estimateEarnings(views: Double?, rpmLow: Double?, rpmHigh: Double?, lang: AppLang): String {
        val v = views ?: 0.0
        val a = rpmLow ?: -1.0
        val b = rpmHigh ?: a
        if (!(v > 0 && a >= 0)) {
            return if (lang == AppLang.EN) "Enter views and RPM" else "ভিউ ও RPM দিন"
        }
        val lo = v / 1000.0 * min(a, b)
        val hi = v / 1000.0 * max(a, b)
        val f: (Double) -> String = { String.format(Locale.US, "$%.2f", it) }
        return if (lang == AppLang.EN) {
            "About ${f(lo)} to ${f(hi)} per month\nAbout ${f(lo * 12)} to ${f(hi * 12)} per year"
        } else {
            "মাসে আনুমানিক ${f(lo)} থেকে ${f(hi)}\nবছরে আনুমানিক ${f(lo * 12)} থেকে ${f(hi * 12)}"
        }
    }

    fun generateVideoIdeas(nicheRaw: String, lang: AppLang): String {
        val n = nicheRaw.trim()
        if (n.isEmpty()) return ""
        val bn = listOf(
            "$n শুরুর আগে যে ৫টি ভুল এড়াবেন",
            "$n: নতুনদের জন্য সম্পূর্ণ গাইড",
            "৩০ দিন $n করে আমি যা শিখলাম",
            "$n নিয়ে ৭টি মিথ যা সবাই বিশ্বাস করে",
            "মাত্র ১০ মিনিটে $n শেখার সহজ উপায়",
            "$n নিয়ে সবচেয়ে বেশি জিজ্ঞাসিত ১০টি প্রশ্ন",
            "$n বনাম বিকল্প: কোনটি সেরা?",
            "পর্দার আড়ালে: আমার $n প্রক্রিয়া"
        )
        val en = listOf(
            "5 mistakes to avoid before starting $n",
            "$n: a complete beginner’s guide",
            "What I learned doing $n for 30 days",
            "7 myths about $n everyone believes",
            "Learn $n in just 10 minutes",
            "The 10 most asked questions about $n",
            "$n vs the alternatives: which is best?",
            "Behind the scenes: my $n process"
        )
        val list = if (lang == AppLang.EN) en else bn
        return list.mapIndexed { index, s -> "${index + 1}. $s" }.joinToString("\n")
    }

    fun channelChecklist(lang: AppLang): List<String> {
        return if (lang == AppLang.EN) {
            listOf(
                "Channel name, logo and banner share one look",
                "About section describes the channel with keywords",
                "A custom thumbnail for every video",
                "Keyword near the start of every title",
                "Key message in the first 2 lines of the description",
                "Timestamps and chapters added",
                "A regular upload schedule",
                "End screen links to the next video",
                "Replying to viewer comments",
                "Videos organised into playlists"
            )
        } else {
            listOf(
                "চ্যানেলের নাম, লোগো ও ব্যানার একই ধাঁচের",
                "\"About\" সেকশনে কিওয়ার্ডসহ বিবরণ",
                "প্রতিটি ভিডিওর জন্য আলাদা থাম্বনেইল",
                "টাইটেলে কিওয়ার্ড শুরুর দিকে",
                "ডেসক্রিপশনের প্রথম ২ লাইনে মূল কথা",
                "টাইমস্ট্যাম্প ও চ্যাপ্টার যোগ করা",
                "নিয়মিত আপলোডের সময়সূচি",
                "ভিডিওর শেষে পরের ভিডিওর লিংক",
                "কমেন্টে দর্শকদের উত্তর দেওয়া",
                "প্লেলিস্ট দিয়ে ভিডিও সাজানো"
            )
        }
    }
}
