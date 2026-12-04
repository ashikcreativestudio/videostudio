package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AutoLanguageOption
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiRepository(private val context: Context) {

    private val segmentSchema = Schema.obj(
        properties = mapOf(
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer("Zero-based frame index"),
                        "text" to Schema.string("Spoken dialogue/narration aligned to this frame")
                    )
                ),
                description = "Aligned voice-over text segments matching each frame timestamp"
            )
        )
    )

    private fun buildAnalysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = segmentSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildAnalysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildAnalysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeAudioForSegments(
        audioFile: File,
        frameTimestampsSec: List<Double>,
        targetLang: AutoLanguageOption
    ): List<String> = withContext(Dispatchers.IO) {
        val bytes = audioFile.readBytes()
        require(bytes.isNotEmpty()) { "Audio file is empty" }
        require(bytes.size <= 19 * 1024 * 1024) { "Audio exceeds 19MB inline limit" }

        val timelineDesc = frameTimestampsSec.mapIndexed { idx, ts ->
            val nextTs = frameTimestampsSec.getOrNull(idx + 1)
            if (nextTs != null) {
                "Frame #$idx: ${"%.2f".format(ts)}s to ${"%.2f".format(nextTs)}s"
            } else {
                "Frame #$idx: from ${"%.2f".format(ts)}s to end"
            }
        }.joinToString("\n")

        val langInstruction = if (targetLang == AutoLanguageOption.ORIG) {
            "Keep the transcription in the original spoken language."
        } else {
            "Translate the transcribed speech naturally into ${targetLang.displayLabel} (${targetLang.code})."
        }

        val prompt = content {
            inlineData(bytes, "audio/mp4")
            text(
                """
                Listen carefully to the audio track and transcribe all spoken words.
                Assign the spoken phrases to the matching video frame intervals below.
                $langInstruction
                Return exactly ${frameTimestampsSec.size} items (indices 0 through ${frameTimestampsSec.size - 1}).
                If a frame interval has no speech, set text to an empty string "".
                Frame intervals:
                $timelineDesc
                """.trimIndent()
            )
        }

        val jsonStr = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonStr.isBlank()) {
            throw IllegalStateException("Gemini returned an empty transcription response.")
        }

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("segments")
        val result = MutableList(frameTimestampsSec.size) { "" }
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val idx = item.optInt("index", i)
            if (idx in result.indices) {
                result[idx] = item.optString("text", "").trim()
            }
        }
        result
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateVoiceOver(
        script: String,
        voiceName: String,
        stylePrompt: String,
        onChunkProgress: (Int, Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val parts = splitScriptChunks(script.trim(), 900)
        require(parts.isNotEmpty()) { "Script cannot be empty" }

        val ttsModel = Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voiceName))
            }
        )

        val pcmStream = ByteArrayOutputStream()
        for (i in parts.indices) {
            onChunkProgress(i + 1, parts.size)
            val textPrompt = if (stylePrompt.isNotBlank()) {
                "${stylePrompt.trim()}: ${parts[i]}"
            } else {
                parts[i]
            }

            val response = withTimeout(45_000L) {
                ttsModel.generateContent(textPrompt)
            }
            val inlinePart = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: throw IllegalStateException("Gemini TTS returned no audio data for chunk ${i + 1}.")

            val audioBytes = inlinePart.inlineData
            val mime = inlinePart.mimeType.lowercase()
            if (mime.contains("wav") && audioBytes.size > 44) {
                pcmStream.write(audioBytes, 44, audioBytes.size - 44)
            } else {
                pcmStream.write(audioBytes)
            }
        }

        val pcmData = pcmStream.toByteArray()
        if (pcmData.isEmpty()) {
            throw IllegalStateException("Generated audio was empty.")
        }

        val outDir = File(context.filesDir, "voices").apply { mkdirs() }
        val outFile = File(outDir, "gemini_voice_${System.currentTimeMillis()}.wav")
        writeWavFile(outFile, pcmData, sampleRate = 24000, channels = 1, bitsPerSample = 16)
        outFile
    }

    private fun splitScriptChunks(text: String, maxLen: Int): List<String> {
        val sentenceRegex = Regex("[^.!?\\u0964\\n]+[.!?\\u0964\\n]*")
        val sentences = sentenceRegex.findAll(text).map { it.value }.toList().ifEmpty { listOf(text) }
        val chunks = mutableListOf<String>()
        val cur = StringBuilder()
        for (s in sentences) {
            if (cur.length + s.length > maxLen && cur.isNotEmpty()) {
                chunks.add(cur.toString().trim())
                cur.clear()
            }
            cur.append(s)
        }
        if (cur.isNotBlank()) {
            chunks.add(cur.toString().trim())
        }
        return chunks
    }

    private fun writeWavFile(
        outFile: File,
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }
}
