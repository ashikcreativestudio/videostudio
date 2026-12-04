package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID

data class DeviceVoiceInfo(
    val name: String,
    val displayLabel: String,
    val localeTag: String
)

class TtsAndMicHelper(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var initDeferred: CompletableDeferred<Boolean>? = null
    private var recorder: MediaRecorder? = null
    private var activeMicFile: File? = null

    suspend fun ensureTtsReady(): Boolean {
        if (tts != null && initDeferred?.isCompleted == true && initDeferred?.getCompleted() == true) {
            return true
        }
        val deferred = CompletableDeferred<Boolean>()
        initDeferred = deferred
        withContext(Dispatchers.Main) {
            tts?.shutdown()
            tts = TextToSpeech(context.applicationContext) { status ->
                deferred.complete(status == TextToSpeech.SUCCESS)
            }
        }
        return deferred.await()
    }

    suspend fun getVoicesForLanguage(langCode: String): List<DeviceVoiceInfo> {
        val ready = ensureTtsReady()
        if (!ready) return emptyList()
        val engine = tts ?: return emptyList()
        val prefix = if (langCode == "orig") "" else langCode.split("-").firstOrNull()?.lowercase().orEmpty()
        val allVoices = runCatching { engine.voices?.toList() ?: emptyList() }.getOrDefault(emptyList())
        val filtered = if (prefix.isEmpty()) {
            allVoices
        } else {
            allVoices.filter { it.locale.language.equals(prefix, ignoreCase = true) }
        }
        val chosen = filtered.ifEmpty { allVoices }
        return chosen
            .sortedBy { it.name }
            .map { v ->
                DeviceVoiceInfo(
                    name = v.name,
                    displayLabel = "${v.locale.displayLanguage} (${v.locale.toLanguageTag()}) - ${v.name.takeLast(14)}",
                    localeTag = v.locale.toLanguageTag()
                )
            }
    }

    suspend fun synthesizeSegmentsTrack(
        segments: List<String>,
        minSlideDurationMs: Long,
        voiceName: String?,
        langCode: String
    ): Pair<File, List<Long>> = withContext(Dispatchers.IO) {
        val ready = ensureTtsReady()
        require(ready) { "Device Text-to-Speech engine is unavailable." }
        val engine = tts ?: throw IllegalStateException("TextToSpeech not initialized")

        if (!voiceName.isNullOrBlank()) {
            val match: Voice? = engine.voices?.firstOrNull { it.name == voiceName }
            if (match != null) {
                engine.voice = match
            }
        } else if (langCode != "orig") {
            engine.language = Locale.forLanguageTag(langCode)
        }

        val tempDir = File(context.cacheDir, "tts_segments").apply { mkdirs() }
        val pcmBuffer = ByteArrayOutputStream()
        val slideDurations = mutableListOf<Long>()
        var targetSampleRate = 22050
        var targetChannels = 1

        for ((index, text) in segments.withIndex()) {
            val clean = text.trim()
            if (clean.isEmpty()) {
                val silenceBytes = (targetSampleRate * targetChannels * 2 * (minSlideDurationMs / 1000.0)).toInt()
                pcmBuffer.write(ByteArray(silenceBytes))
                slideDurations.add(minSlideDurationMs)
                continue
            }

            val wavOut = File(tempDir, "seg_${index}_${UUID.randomUUID()}.wav")
            val done = CompletableDeferred<Boolean>()
            val utteranceId = "utt_$index"

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    if (id == utteranceId) done.complete(true)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) done.complete(false)
                }

                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId) done.complete(false)
                }
            })

            withContext(Dispatchers.Main) {
                engine.synthesizeToFile(clean, Bundle(), wavOut, utteranceId)
            }
            val ok = done.await()
            if (ok && wavOut.exists() && wavOut.length() > 44) {
                val raw = wavOut.readBytes()
                val parsedRate = ByteBuffer.wrap(raw, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val parsedCh = ByteBuffer.wrap(raw, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
                if (parsedRate > 0) targetSampleRate = parsedRate
                if (parsedCh in 1..2) targetChannels = parsedCh

                val audioDataLen = raw.size - 44
                val spokenMs = (audioDataLen.toLong() * 1000L) / (targetSampleRate * targetChannels * 2L)
                pcmBuffer.write(raw, 44, audioDataLen)

                val padMs = (minSlideDurationMs - spokenMs).coerceAtLeast(300L)
                val padBytes = (targetSampleRate * targetChannels * 2L * padMs / 1000L).toInt()
                pcmBuffer.write(ByteArray(padBytes))
                slideDurations.add(spokenMs + padMs)
            } else {
                val silenceBytes = (targetSampleRate * targetChannels * 2 * (minSlideDurationMs / 1000.0)).toInt()
                pcmBuffer.write(ByteArray(silenceBytes))
                slideDurations.add(minSlideDurationMs)
            }
            runCatching { wavOut.delete() }
        }

        val combinedFile = File(context.filesDir, "voices/auto_tts_${System.currentTimeMillis()}.wav").apply {
            parentFile?.mkdirs()
        }
        val pcmBytes = pcmBuffer.toByteArray()
        writeWav(combinedFile, pcmBytes, targetSampleRate, targetChannels)
        combinedFile to slideDurations
    }

    fun startMicRecording(): File {
        stopMicRecording()
        val dir = File(context.filesDir, "voices").apply { mkdirs() }
        val file = File(dir, "mic_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(44100)
        mr.setAudioEncodingBitRate(128000)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        activeMicFile = file
        return file
    }

    fun stopMicRecording(): File? {
        val mr = recorder
        recorder = null
        if (mr != null) {
            runCatching {
                mr.stop()
            }
            runCatching {
                mr.release()
            }
        }
        val f = activeMicFile
        activeMicFile = null
        return f?.takeIf { it.exists() && it.length() > 0 }
    }

    fun shutdown() {
        stopMicRecording()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun writeWav(outFile: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        FileOutputStream(outFile).use {
            it.write(header)
            it.write(pcmData)
        }
    }
}
