package com.example.data

enum class AppLang { BN, EN }

enum class StudioTab(val route: String) {
    HOME("home"),
    STUDIO("studio"),
    CLIPS("clips"),
    AI("ai"),
    BRAND("brand"),
    SEO("seo"),
    GROWTH("growth"),
    HISTORY("history")
}

enum class VoiceMode(val id: String) {
    NONE("none"),
    FILE("file"),
    AUTO("auto"),
    MIC("mic")
}

enum class AspectPreset(val label: String, val width: Int, val height: Int) {
    RATIO_16_9("16:9", 1280, 720),
    RATIO_9_16("9:16", 720, 1280),
    RATIO_1_1("1:1", 1080, 1080),
    RATIO_4_5("4:5", 1080, 1350)
}

enum class SlideTransition(val id: String) {
    RAND("rand"),
    FADE("fade"),
    SLIDE_LEFT("sl"),
    SLIDE_RIGHT("sr"),
    SLIDE_UP("su"),
    ZOOM("zoom"),
    WIPE("wipe"),
    NONE("none")
}

enum class ImageAnimation(val id: String) {
    RAND("rand"),
    ZOOM_IN("zin"),
    ZOOM_OUT("zout"),
    PAN_LEFT("panl"),
    PAN_RIGHT("panr"),
    PAN_UP("panu"),
    PAN_DOWN("pand"),
    NONE("none")
}

enum class VideoFilter(val id: String) {
    NONE("none"),
    GRAY("gray"),
    BW("bw"),
    SEPIA("sepia"),
    VINTAGE("vintage"),
    COOL("cool"),
    WARM("warm"),
    VIVID("vivid"),
    CINE("cine"),
    DREAM("dream")
}

enum class GeminiVoiceOption(val voiceName: String) {
    KORE("Kore"),
    PUCK("Puck"),
    CHARON("Charon"),
    FENRIR("Fenrir"),
    AOEDE("Aoede"),
    ZEPHYR("Zephyr"),
    LEDA("Leda"),
    ORUS("Orus")
}

enum class AutoLanguageOption(val code: String, val displayLabel: String) {
    ORIG("orig", "মূল ভাষাতেই / Original"),
    BN_BD("bn-BD", "বাংলা"),
    EN_US("en-US", "English"),
    HI_IN("hi-IN", "हिन्दी"),
    UR_PK("ur-PK", "اردو"),
    AR_SA("ar-SA", "العربية"),
    ES_ES("es-ES", "Español"),
    FR_FR("fr-FR", "Français"),
    DE_DE("de-DE", "Deutsch"),
    PT_BR("pt-BR", "Português"),
    IT_IT("it-IT", "Italiano"),
    RU_RU("ru-RU", "Русский"),
    TR_TR("tr-TR", "Türkçe"),
    ID_ID("id-ID", "Indonesia"),
    JA_JP("ja-JP", "日本語"),
    KO_KR("ko-KR", "한국어"),
    ZH_CN("zh-CN", "中文")
}

data class VideoMetadataInfo(
    val fileName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int
)

data class ExtractedFrame(
    val id: Long,
    val timestampMs: Long,
    val imagePath: String
)

data class VideoClipItem(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val selected: Boolean = true
)

data class BrandingSettings(
    val channelName: String = "",
    val tagline: String = "",
    val logoPath: String? = null,
    val accentColorInt: Int = 0xFF6366F1.toInt(),
    val lowerThirdDelaySec: Float = 1f,
    val lowerThirdDurationSec: Float = 6f,
    val watermarkEnabled: Boolean = false,
    val autoSaveToGallery: Boolean = true
)
