package com.example.ui

import com.example.data.AppLang
import com.example.data.ImageAnimation
import com.example.data.SlideTransition
import com.example.data.StudioTab
import com.example.data.VideoFilter
import com.example.data.VoiceMode

object Strings {
    fun t(lang: AppLang, bn: String, en: String): String = if (lang == AppLang.EN) en else bn

    fun errReadVideo(lang: AppLang) = t(
        lang,
        "ভিডিওটি পড়া যায়নি, অন্য ফরম্যাট (MP4/WebM) চেষ্টা করুন",
        "Could not read the video, try another format (MP4)"
    )

    fun tabTitle(tab: StudioTab, lang: AppLang): String = when (tab) {
        StudioTab.HOME -> t(lang, "হোম", "Home")
        StudioTab.STUDIO -> t(lang, "স্লাইডশো স্টুডিও", "Slideshow studio")
        StudioTab.CLIPS -> t(lang, "অটো ক্লিপ কাট", "Auto clip cut")
        StudioTab.AI -> t(lang, "AI ভয়েস ওভার", "AI voice-over")
        StudioTab.BRAND -> t(lang, "ব্র্যান্ড ও ইফেক্ট", "Brand & effects")
        StudioTab.SEO -> t(lang, "SEO টুলস", "SEO tools")
        StudioTab.GROWTH -> t(lang, "গ্রোথ টুলস", "Growth tools")
        StudioTab.HISTORY -> t(lang, "হিস্টরি", "History")
    }

    fun voiceModeLabel(mode: VoiceMode, lang: AppLang): String = when (mode) {
        VoiceMode.NONE -> t(lang, "ভয়েস ছাড়া", "No voice")
        VoiceMode.FILE -> t(lang, "অডিও ফাইল আপলোড (স্লাইডের সময় অটো ঠিক হবে)", "Upload audio file (auto timing)")
        VoiceMode.AUTO -> t(lang, "🤖 অটো: ভিডিওর কথা বিশ্লেষণ ও অনুবাদ", "🤖 Auto: analyse & translate audio")
        VoiceMode.MIC -> t(lang, "মাইক্রোফোনে লাইভ রেকর্ড", "Record live with microphone")
    }

    fun transitionLabel(tr: SlideTransition, lang: AppLang): String = when (tr) {
        SlideTransition.RAND -> t(lang, "🎲 বিভিন্ন (অটো মিক্স)", "🎲 Mixed (auto)")
        SlideTransition.FADE -> t(lang, "ফেড / ডিজলভ", "Fade / dissolve")
        SlideTransition.SLIDE_LEFT -> t(lang, "স্লাইড বামে", "Slide left")
        SlideTransition.SLIDE_RIGHT -> t(lang, "স্লাইড ডানে", "Slide right")
        SlideTransition.SLIDE_UP -> t(lang, "স্লাইড উপরে", "Slide up")
        SlideTransition.ZOOM -> t(lang, "জুম ইন", "Zoom in")
        SlideTransition.WIPE -> t(lang, "ওয়াইপ", "Wipe")
        SlideTransition.NONE -> t(lang, "কোনো ট্রানজিশন নয়", "No transition")
    }

    fun animLabel(a: ImageAnimation, lang: AppLang): String = when (a) {
        ImageAnimation.RAND -> t(lang, "🎲 বিভিন্ন (অটো মিক্স)", "🎲 Mixed (auto)")
        ImageAnimation.ZOOM_IN -> t(lang, "ধীরে জুম ইন", "Slow zoom in")
        ImageAnimation.ZOOM_OUT -> t(lang, "ধীরে জুম আউট", "Slow zoom out")
        ImageAnimation.PAN_LEFT -> t(lang, "প্যান বামে", "Pan left")
        ImageAnimation.PAN_RIGHT -> t(lang, "প্যান ডানে", "Pan right")
        ImageAnimation.PAN_UP -> t(lang, "প্যান উপরে", "Pan up")
        ImageAnimation.PAN_DOWN -> t(lang, "প্যান নিচে", "Pan down")
        ImageAnimation.NONE -> t(lang, "স্থির ছবি", "Still image")
    }

    fun filterLabel(f: VideoFilter, lang: AppLang): String = when (f) {
        VideoFilter.NONE -> t(lang, "কোনো ফিল্টার নয়", "No filter")
        VideoFilter.GRAY -> t(lang, "ব্ল্যাক অ্যান্ড হোয়াইট", "Black & white")
        VideoFilter.BW -> t(lang, "হাই-কন্ট্রাস্ট B&W", "High-contrast B&W")
        VideoFilter.SEPIA -> t(lang, "সেপিয়া", "Sepia")
        VideoFilter.VINTAGE -> t(lang, "ভিন্টেজ", "Vintage")
        VideoFilter.COOL -> t(lang, "কুল ব্লু", "Cool blue")
        VideoFilter.WARM -> t(lang, "ওয়ার্ম", "Warm")
        VideoFilter.VIVID -> t(lang, "ভিভিড", "Vivid")
        VideoFilter.CINE -> t(lang, "সিনেমাটিক", "Cinematic")
        VideoFilter.DREAM -> t(lang, "ড্রিমি", "Dreamy")
    }
}
