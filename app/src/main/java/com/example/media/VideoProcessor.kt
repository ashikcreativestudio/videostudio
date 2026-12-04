package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.BrandingSettings
import com.example.data.ExtractedFrame
import com.example.data.ImageAnimation
import com.example.data.SlideTransition
import com.example.data.VideoClipItem
import com.example.data.VideoFilter
import com.example.data.VideoMetadataInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object VideoProcessor {

    private val animCycle = listOf(
        ImageAnimation.ZOOM_IN,
        ImageAnimation.PAN_LEFT,
        ImageAnimation.ZOOM_OUT,
        ImageAnimation.PAN_UP,
        ImageAnimation.PAN_RIGHT,
        ImageAnimation.PAN_DOWN
    )

    private val transCycle = listOf(
        SlideTransition.FADE,
        SlideTransition.SLIDE_LEFT,
        SlideTransition.ZOOM,
        SlideTransition.WIPE,
        SlideTransition.SLIDE_UP,
        SlideTransition.SLIDE_RIGHT
    )

    fun readVideoMetadata(context: Context, uri: Uri): VideoMetadataInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val name = resolveFileName(context, uri) ?: "video.mp4"
            VideoMetadataInfo(name, dur, w, h)
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun readAudioDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun readFileAudioDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun extractFrames(
        context: Context,
        uri: Uri,
        intervalSec: Float,
        maxW: Int,
        maxH: Int,
        onProgress: (Int, Int, ExtractedFrame) -> Unit
    ): List<ExtractedFrame> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frameDir = File(context.cacheDir, "extracted_frames").apply {
            deleteRecursively()
            mkdirs()
        }
        val frames = mutableListOf<ExtractedFrame>()
        try {
            retriever.setDataSource(context, uri)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durMs <= 0L) throw IllegalStateException("Could not read video duration.")
            val stepMs = (intervalSec.coerceAtLeast(0.5f) * 1000f).toLong()
            val total = min(ceil(durMs.toDouble() / stepMs).toInt().coerceAtLeast(1), 300)

            for (i in 0 until total) {
                coroutineContext.ensureActive()
                val tMs = min(i * stepMs, max(0L, durMs - 50L))
                val bmp = retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: continue
                val scaled = scaleBitmapToFit(bmp, maxW, maxH)
                if (scaled !== bmp) bmp.recycle()
                val outFile = File(frameDir, "frame_${i}_${System.nanoTime()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                scaled.recycle()
                val item = ExtractedFrame(
                    id = System.nanoTime() + i,
                    timestampMs = tMs,
                    imagePath = outFile.absolutePath
                )
                frames.add(item)
                onProgress(i + 1, total, item)
            }
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun extractAudioSnippetForAi(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        val outFile = File(context.cacheDir, "ai_audio_${System.currentTimeMillis()}.m4a")
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext null

            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            // If AAC/MP4-compatible, mux directly; otherwise transcode to AAC
            if (mime == MediaFormat.MIMETYPE_AUDIO_AAC) {
                extractor.selectTrack(audioTrackIndex)
                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val outTrack = muxer.addTrack(audioFormat)
                muxer.start()
                val buffer = ByteBuffer.allocate(256 * 1024)
                val info = MediaCodec.BufferInfo()
                var totalBytes = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    totalBytes += sampleSize
                    if (totalBytes > 17 * 1024 * 1024) break // keep safely under 20MB inline limit
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = extractor.sampleTime
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(outTrack, buffer, info)
                    extractor.advance()
                }
                muxer.stop()
                outFile.takeIf { it.exists() && it.length() > 0 }
            } else {
                val pcm = decodeUriAudioToMonoPcm(context, uri, maxDurationMs = 240_000L)
                if (pcm.isEmpty()) return@withContext null
                encodePcmToAacMuxed(pcm, 44100, outFile)
                outFile.takeIf { it.exists() && it.length() > 0 }
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun scaleBitmapToFit(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val scale = min(1f, min(maxW.toFloat() / src.width, maxH.toFloat() / src.height))
        if (scale >= 0.99f) return src
        val w = max(1, (src.width * scale).toInt())
        val h = max(1, (src.height * scale).toInt())
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    fun buildColorFilter(filter: VideoFilter): ColorMatrixColorFilter? {
        val cm = ColorMatrix()
        when (filter) {
            VideoFilter.NONE -> return null
            VideoFilter.GRAY -> cm.setSaturation(0f)
            VideoFilter.BW -> {
                cm.setSaturation(0f)
                val contrast = 1.45f
                val shift = (-0.5f * contrast + 0.5f) * 255f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, shift,
                            0f, contrast, 0f, 0f, shift,
                            0f, 0f, contrast, 0f, shift,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.SEPIA -> {
                cm.setSaturation(0.15f)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.1f, 0.25f, 0.05f, 0f, 12f,
                            0.1f, 0.95f, 0.05f, 0f, 6f,
                            0.05f, 0.05f, 0.72f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.VINTAGE -> {
                cm.setSaturation(1.25f)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0.1f, 0f, 0f, 10f,
                            0f, 1.02f, 0.05f, 0f, 5f,
                            0f, 0f, 0.85f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.COOL -> {
                cm.setSaturation(1.15f)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            0.94f, 0f, 0f, 0f, 4f,
                            0f, 1.02f, 0f, 0f, 8f,
                            0f, 0f, 1.18f, 0f, 16f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.WARM -> {
                cm.setSaturation(1.35f)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.16f, 0.08f, 0f, 0f, 12f,
                            0f, 1.04f, 0f, 0f, 6f,
                            0f, 0f, 0.86f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.VIVID -> {
                cm.setSaturation(1.65f)
                val c = 1.12f
                val s = (-0.5f * c + 0.5f) * 255f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, s,
                            0f, c, 0f, 0f, s,
                            0f, 0f, c, 0f, s,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.CINE -> {
                cm.setSaturation(0.88f)
                val c = 1.24f
                val s = (-0.5f * c + 0.5f) * 255f - 8f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, s,
                            0f, c, 0f, 0f, s,
                            0f, 0f, c * 1.04f, 0f, s,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            VideoFilter.DREAM -> {
                cm.setSaturation(1.25f)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0f, 0f, 0f, 18f,
                            0f, 1.08f, 0f, 0f, 16f,
                            0f, 0f, 1.12f, 0f, 22f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }
        return ColorMatrixColorFilter(cm)
    }

    private fun pickAnim(mode: ImageAnimation, index: Int): ImageAnimation {
        return if (mode == ImageAnimation.RAND) animCycle[(index * 5 + 2) % animCycle.size] else mode
    }

    private fun pickTrans(mode: SlideTransition, index: Int): SlideTransition {
        return if (mode == SlideTransition.RAND) transCycle[(index * 5 + 2) % transCycle.size] else mode
    }

    private fun easeInOutQuad(t: Float): Float {
        return if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2) / 2f
    }

    private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

    private fun drawAnimatedBitmap(
        canvas: Canvas,
        bmp: Bitmap,
        w: Int,
        h: Int,
        p: Float,
        kind: ImageAnimation,
        paint: Paint
    ) {
        val s = min(w.toFloat() / bmp.width, h.toFloat() / bmp.height)
        val bw = bmp.width * s
        val bh = bmp.height * s
        var z = 1f
        var dx = 0f
        var dy = 0f
        when (kind) {
            ImageAnimation.ZOOM_IN -> z = 1f + 0.14f * p
            ImageAnimation.ZOOM_OUT -> z = 1.14f - 0.14f * p
            ImageAnimation.PAN_LEFT -> { z = 1.12f; dx = w * 0.05f * (1f - 2f * p) }
            ImageAnimation.PAN_RIGHT -> { z = 1.12f; dx = w * 0.05f * (2f * p - 1f) }
            ImageAnimation.PAN_UP -> { z = 1.12f; dy = h * 0.05f * (1f - 2f * p) }
            ImageAnimation.PAN_DOWN -> { z = 1.12f; dy = h * 0.05f * (2f * p - 1f) }
            else -> {}
        }
        canvas.save()
        canvas.translate(w / 2f + dx, h / 2f + dy)
        canvas.scale(z, z)
        val dst = RectF(-bw / 2f, -bh / 2f, bw / 2f, bh / 2f)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }

    fun drawComposedScene(
        canvas: Canvas,
        w: Int,
        h: Int,
        frameA: Bitmap,
        frameB: Bitmap?,
        slideProgress: Float,
        transProgress: Float,
        slideIndex: Int,
        animMode: ImageAnimation,
        transMode: SlideTransition,
        filter: VideoFilter,
        branding: BrandingSettings,
        logoBitmap: Bitmap?,
        elapsedSec: Float,
        typeface: Typeface?
    ) {
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = buildColorFilter(filter)

        val ka = pickAnim(animMode, slideIndex)
        if (transProgress <= 0f || frameB == null || transMode == SlideTransition.NONE) {
            drawAnimatedBitmap(canvas, frameA, w, h, slideProgress, ka, paint)
        } else {
            val kt = pickTrans(transMode, slideIndex)
            val kb = pickAnim(animMode, slideIndex + 1)
            val e = easeInOutQuad(transProgress.coerceIn(0f, 1f))
            when (kt) {
                SlideTransition.FADE -> {
                    drawAnimatedBitmap(canvas, frameA, w, h, 1f, ka, paint)
                    paint.alpha = (e * 255).toInt()
                    drawAnimatedBitmap(canvas, frameB, w, h, 0f, kb, paint)
                    paint.alpha = 255
                }
                SlideTransition.SLIDE_LEFT, SlideTransition.SLIDE_RIGHT -> {
                    val dir = if (kt == SlideTransition.SLIDE_LEFT) -1f else 1f
                    canvas.save()
                    canvas.translate(dir * w * e, 0f)
                    drawAnimatedBitmap(canvas, frameA, w, h, 1f, ka, paint)
                    canvas.restore()
                    canvas.save()
                    canvas.translate(-dir * w * (1f - e), 0f)
                    drawAnimatedBitmap(canvas, frameB, w, h, 0f, kb, paint)
                    canvas.restore()
                }
                SlideTransition.SLIDE_UP -> {
                    canvas.save()
                    canvas.translate(0f, -h * e)
                    drawAnimatedBitmap(canvas, frameA, w, h, 1f, ka, paint)
                    canvas.restore()
                    canvas.save()
                    canvas.translate(0f, h * (1f - e))
                    drawAnimatedBitmap(canvas, frameB, w, h, 0f, kb, paint)
                    canvas.restore()
                }
                SlideTransition.ZOOM -> {
                    drawAnimatedBitmap(canvas, frameA, w, h, 1f, ka, paint)
                    paint.alpha = (e * 255).toInt()
                    canvas.save()
                    canvas.translate(w / 2f, h / 2f)
                    val z = 1.4f - 0.4f * e
                    canvas.scale(z, z)
                    canvas.translate(-w / 2f, -h / 2f)
                    drawAnimatedBitmap(canvas, frameB, w, h, 0f, kb, paint)
                    canvas.restore()
                    paint.alpha = 255
                }
                else -> {
                    drawAnimatedBitmap(canvas, frameA, w, h, 1f, ka, paint)
                    canvas.save()
                    canvas.clipRect(0f, 0f, w * e, h.toFloat())
                    drawAnimatedBitmap(canvas, frameB, w, h, 0f, kb, paint)
                    canvas.restore()
                }
            }
        }

        drawBrandingOverlay(canvas, w, h, branding, logoBitmap, elapsedSec, typeface)
    }

    fun drawBrandingOverlay(
        canvas: Canvas,
        w: Int,
        h: Int,
        branding: BrandingSettings,
        logoBitmap: Bitmap?,
        elapsedSec: Float,
        typeface: Typeface?
    ) {
        val scale = min(w, h) / 720f
        if (branding.watermarkEnabled && logoBitmap != null) {
            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 230 }
            val wmW = 96f * scale
            val wmH = wmW * logoBitmap.height / logoBitmap.width.coerceAtLeast(1)
            val dst = RectF(w - wmW - 40f * scale, 40f * scale, w - 40f * scale, 40f * scale + wmH)
            canvas.drawBitmap(logoBitmap, null, dst, wmPaint)
        }

        val name = branding.channelName.trim()
        val tag = branding.tagline.trim()
        if (name.isEmpty() && tag.isEmpty() && logoBitmap == null) return

        val delay = branding.lowerThirdDelaySec.coerceAtLeast(0f)
        val dur = branding.lowerThirdDurationSec.coerceAtLeast(0f)
        val t = elapsedSec - delay
        var p = if (t < 0f) 0f else min(1f, t / 0.6f)
        if (dur > 0f && t > dur) {
            p = max(0f, 1f - (t - dur) / 0.6f)
        }
        if (p <= 0f) return

        val e = easeOutCubic(p)
        val hh = 108f * scale
        val ls = if (logoBitmap != null) hh - 28f * scale else 0f

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f * scale
            this.typeface = Typeface.create(typeface ?: Typeface.DEFAULT, Typeface.BOLD)
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = branding.accentColorInt
            textSize = 25f * scale
            this.typeface = Typeface.create(typeface ?: Typeface.DEFAULT, Typeface.NORMAL)
        }

        val nw = if (name.isNotEmpty()) namePaint.measureText(name) else 0f
        val tw = if (tag.isNotEmpty()) tagPaint.measureText(tag) else 0f
        val cardW = max(nw, tw) + 56f * scale + (if (logoBitmap != null) ls + 18f * scale else 0f)
        val x = 56f * scale - (1f - e) * (cardW + 100f * scale)
        val y = h - hh - 64f * scale
        val alphaInt = (min(1f, e * 1.4f) * 255).toInt()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alphaInt * 0.9f).toInt(), 14, 16, 26)
        }
        canvas.drawRoundRect(RectF(x, y, x + cardW, y + hh), 16f * scale, 16f * scale, bgPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = branding.accentColorInt
            alpha = alphaInt
        }
        canvas.drawRoundRect(RectF(x, y, x + 10f * scale, y + hh), 5f * scale, 5f * scale, accentPaint)

        var tx = x + 28f * scale
        if (logoBitmap != null) {
            val cx = x + 28f * scale + ls / 2f
            val cy = y + hh / 2f
            canvas.save()
            val clipPath = Path().apply { addCircle(cx, cy, ls / 2f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            val m = max(ls / logoBitmap.width, ls / logoBitmap.height)
            val dw = logoBitmap.width * m
            val dh = logoBitmap.height * m
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }
            canvas.drawBitmap(logoBitmap, null, RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f), imgPaint)
            canvas.restore()
            tx += ls + 18f * scale
        }

        namePaint.alpha = alphaInt
        tagPaint.alpha = alphaInt
        if (name.isNotEmpty()) {
            val nameY = if (tag.isNotEmpty()) y + 48f * scale else y + hh / 2f + 13f * scale
            canvas.drawText(name, tx, nameY, namePaint)
        }
        if (tag.isNotEmpty()) {
            canvas.drawText(tag, tx, y + 84f * scale, tagPaint)
        }
    }

    suspend fun renderSlideshowMp4(
        context: Context,
        frames: List<ExtractedFrame>,
        slideDurationsMs: List<Long>,
        width: Int,
        height: Int,
        animMode: ImageAnimation,
        transMode: SlideTransition,
        filter: VideoFilter,
        branding: BrandingSettings,
        voiceAudioUri: Uri?,
        voiceAudioFile: File?,
        bgmUri: Uri?,
        bgmVolume: Float,
        typeface: Typeface?,
        onProgress: (Int, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        require(frames.isNotEmpty()) { "No frames extracted." }
        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).format(Date())
        val finalMp4 = File(outDir, "slideshow-$stamp.mp4")

        val logoBitmap = branding.logoPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        val frameBitmaps = frames.map { f ->
            BitmapFactory.decodeFile(f.imagePath)
                ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }

        try {
            val fps = 24
            val totalDurationMs = slideDurationsMs.sum().coerceAtLeast(1000L)
            val totalVideoFrames = ((totalDurationMs / 1000.0) * fps).toInt().coerceAtLeast(1)

            // Mix audio if any voice or BGM is provided
            onProgress(2, "audio")
            val voicePcm = when {
                voiceAudioFile != null && voiceAudioFile.exists() ->
                    decodeUriAudioToMonoPcm(context, Uri.fromFile(voiceAudioFile), totalDurationMs + 5000L)
                voiceAudioUri != null ->
                    decodeUriAudioToMonoPcm(context, voiceAudioUri, totalDurationMs + 5000L)
                else -> ShortArray(0)
            }
            val bgmPcm = if (bgmUri != null) {
                decodeUriAudioToMonoPcm(context, bgmUri, totalDurationMs + 5000L)
            } else ShortArray(0)

            val hasAudio = voicePcm.isNotEmpty() || bgmPcm.isNotEmpty()
            val mixedPcm = if (hasAudio) {
                val sampleCount = ((totalDurationMs / 1000.0) * 44100).toInt()
                mixAudioTracks(
                    primary = voicePcm to 1.0f,
                    secondary = bgmPcm to bgmVolume.coerceIn(0f, 1f),
                    totalSamples = sampleCount
                )
            } else ShortArray(0)

            val videoOnlyFile = if (hasAudio) File(context.cacheDir, "v_tmp_${System.nanoTime()}.mp4") else finalMp4

            encodeSlideshowFrames(
                outFile = videoOnlyFile,
                width = width,
                height = height,
                fps = fps,
                totalFrames = totalVideoFrames,
                frameBitmaps = frameBitmaps,
                slideDurationsMs = slideDurationsMs,
                animMode = animMode,
                transMode = transMode,
                filter = filter,
                branding = branding,
                logoBitmap = logoBitmap,
                typeface = typeface,
                onProgress = { pct, slideIdx ->
                    val scaledPct = if (hasAudio) (5 + pct * 0.8f).toInt() else pct
                    onProgress(scaledPct, "${slideIdx + 1}/${frames.size}")
                }
            )

            if (hasAudio) {
                onProgress(88, "mux")
                val audioOnlyFile = File(context.cacheDir, "a_tmp_${System.nanoTime()}.m4a")
                encodePcmToAacMuxed(mixedPcm, 44100, audioOnlyFile)
                muxVideoAndAudio(videoOnlyFile, audioOnlyFile, finalMp4)
                runCatching { videoOnlyFile.delete() }
                runCatching { audioOnlyFile.delete() }
            }
            onProgress(100, "done")
            finalMp4
        } finally {
            frameBitmaps.forEach { runCatching { it.recycle() } }
            runCatching { logoBitmap?.recycle() }
        }
    }

    private suspend fun encodeSlideshowFrames(
        outFile: File,
        width: Int,
        height: Int,
        fps: Int,
        totalFrames: Int,
        frameBitmaps: List<Bitmap>,
        slideDurationsMs: List<Long>,
        animMode: ImageAnimation,
        transMode: SlideTransition,
        filter: VideoFilter,
        branding: BrandingSettings,
        logoBitmap: Bitmap?,
        typeface: Typeface?,
        onProgress: (Int, Int) -> Unit
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var outFrameCounter = 0L

        val slideStarts = LongArray(slideDurationsMs.size)
        var acc = 0L
        for (i in slideDurationsMs.indices) {
            slideStarts[i] = acc
            acc += slideDurationsMs[i]
        }

        fun drain(endOfStream: Boolean) {
            if (endOfStream) encoder.signalEndOfInputStream()
            val info = MediaCodec.BufferInfo()
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        check(!muxerStarted)
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val buf = encoder.getOutputBuffer(outIdx) ?: continue
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            info.size = 0
                        }
                        if (info.size > 0 && muxerStarted) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            info.presentationTimeUs = (outFrameCounter * 1_000_000L) / fps
                            outFrameCounter++
                            muxer.writeSampleData(trackIndex, buf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            for (f in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val elapsedMs = (f * 1000L) / fps
                var slideIdx = 0
                for (k in slideStarts.indices) {
                    if (slideStarts[k] <= elapsedMs) slideIdx = k else break
                }
                val sStart = slideStarts[slideIdx]
                val sDur = slideDurationsMs[slideIdx].coerceAtLeast(100L)
                val locMs = (elapsedMs - sStart).coerceAtLeast(0L)
                val slideP = (locMs.toFloat() / sDur).coerceIn(0f, 1f)

                val transMs = if (transMode == SlideTransition.NONE) 0f else min(700f, sDur * 0.4f)
                val transP = if (slideIdx < frameBitmaps.lastIndex && transMs > 0f && locMs > (sDur - transMs)) {
                    ((locMs - (sDur - transMs)) / transMs).coerceIn(0f, 1f)
                } else 0f

                val canvas = inputSurface.lockCanvas(null)
                try {
                    drawComposedScene(
                        canvas = canvas,
                        w = width,
                        h = height,
                        frameA = frameBitmaps[slideIdx],
                        frameB = frameBitmaps.getOrNull(slideIdx + 1),
                        slideProgress = slideP,
                        transProgress = transP,
                        slideIndex = slideIdx,
                        animMode = animMode,
                        transMode = transMode,
                        filter = filter,
                        branding = branding,
                        logoBitmap = logoBitmap,
                        elapsedSec = elapsedMs / 1000f,
                        typeface = typeface
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drain(false)
                if (f % 4 == 0 || f == totalFrames - 1) {
                    onProgress(((f + 1) * 100) / totalFrames, slideIdx)
                }
            }
            drain(true)
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    suspend fun renderClipCutMp4(
        context: Context,
        videoUri: Uri,
        selectedClips: List<VideoClipItem>,
        width: Int,
        height: Int,
        transMode: SlideTransition,
        filter: VideoFilter,
        branding: BrandingSettings,
        videoAudioVolume: Float,
        voiceAudioUri: Uri?,
        bgmUri: Uri?,
        bgmVolume: Float,
        typeface: Typeface?,
        onProgress: (Int, String) -> Unit
    ): File = withContext(Dispatchers.IO) {
        require(selectedClips.isNotEmpty()) { "Select at least one clip." }
        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.US).format(Date())
        val finalMp4 = File(outDir, "clips-$stamp.mp4")

        val logoBitmap = branding.logoPath?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        val retriever = MediaMetadataRetriever()
        val videoOnlyFile = File(context.cacheDir, "cv_tmp_${System.nanoTime()}.mp4")

        val fps = 15
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val inputSurface = encoder.createInputSurface()
        encoder.start()
        val muxer = MediaMuxer(videoOnlyFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false
        var outFrameCounter = 0L

        fun drain(endOfStream: Boolean) {
            if (endOfStream) encoder.signalEndOfInputStream()
            val info = MediaCodec.BufferInfo()
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val buf = encoder.getOutputBuffer(outIdx) ?: continue
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                        if (info.size > 0 && muxerStarted) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            info.presentationTimeUs = (outFrameCounter * 1_000_000L) / fps
                            outFrameCounter++
                            muxer.writeSampleData(trackIndex, buf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        var prevSnapshot: Bitmap? = null
        try {
            retriever.setDataSource(context, videoUri)
            val totalDurMs = selectedClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(200L) }
            var globalElapsedMs = 0L

            for ((k, clip) in selectedClips.withIndex()) {
                val clipDurMs = (clip.endMs - clip.startMs).coerceAtLeast(200L)
                val clipFrames = ((clipDurMs / 1000.0) * fps).toInt().coerceAtLeast(1)
                val tw = if (k > 0 && transMode != SlideTransition.NONE) min(700f, clipDurMs * 0.4f) else 0f
                val kt = pickTrans(transMode, k)
                var lastBmp: Bitmap? = null

                for (f in 0 until clipFrames) {
                    coroutineContext.ensureActive()
                    val locMs = (f * 1000L) / fps
                    val srcTimeUs = (clip.startMs + locMs) * 1000L
                    val rawBmp = retriever.getFrameAtTime(srcTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: retriever.getFrameAtTime(srcTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (rawBmp != null) {
                        val scaled = scaleBitmapToFit(rawBmp, width, height)
                        if (scaled !== rawBmp) rawBmp.recycle()
                        lastBmp?.recycle()
                        lastBmp = scaled
                    }
                    val curBmp = lastBmp ?: continue

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        canvas.drawColor(Color.BLACK)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                            colorFilter = buildColorFilter(filter)
                        }
                        if (tw > 0f && locMs < tw && prevSnapshot != null) {
                            val e = easeOutCubic((locMs / tw).coerceIn(0f, 1f))
                            when (kt) {
                                SlideTransition.FADE -> {
                                    drawFit(canvas, prevSnapshot!!, width, height, paint)
                                    paint.alpha = (e * 255).toInt()
                                    drawFit(canvas, curBmp, width, height, paint)
                                    paint.alpha = 255
                                }
                                SlideTransition.SLIDE_LEFT, SlideTransition.SLIDE_RIGHT -> {
                                    val d = if (kt == SlideTransition.SLIDE_LEFT) -1f else 1f
                                    canvas.save(); canvas.translate(d * width * e, 0f)
                                    drawFit(canvas, prevSnapshot!!, width, height, paint); canvas.restore()
                                    canvas.save(); canvas.translate(-d * width * (1f - e), 0f)
                                    drawFit(canvas, curBmp, width, height, paint); canvas.restore()
                                }
                                SlideTransition.SLIDE_UP -> {
                                    canvas.save(); canvas.translate(0f, -height * e)
                                    drawFit(canvas, prevSnapshot!!, width, height, paint); canvas.restore()
                                    canvas.save(); canvas.translate(0f, height * (1f - e))
                                    drawFit(canvas, curBmp, width, height, paint); canvas.restore()
                                }
                                SlideTransition.ZOOM -> {
                                    drawFit(canvas, prevSnapshot!!, width, height, paint)
                                    paint.alpha = (e * 255).toInt()
                                    canvas.save()
                                    canvas.translate(width / 2f, height / 2f)
                                    val z = 1.4f - 0.4f * e
                                    canvas.scale(z, z)
                                    canvas.translate(-width / 2f, -height / 2f)
                                    drawFit(canvas, curBmp, width, height, paint)
                                    canvas.restore()
                                    paint.alpha = 255
                                }
                                else -> {
                                    drawFit(canvas, prevSnapshot!!, width, height, paint)
                                    canvas.save(); canvas.clipRect(0f, 0f, width * e, height.toFloat())
                                    drawFit(canvas, curBmp, width, height, paint); canvas.restore()
                                }
                            }
                        } else {
                            drawFit(canvas, curBmp, width, height, paint)
                        }
                        drawBrandingOverlay(
                            canvas = canvas,
                            w = width,
                            h = height,
                            branding = branding,
                            logoBitmap = logoBitmap,
                            elapsedSec = (globalElapsedMs + locMs) / 1000f,
                            typeface = typeface
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drain(false)
                    if (f % 3 == 0 || f == clipFrames - 1) {
                        val pct = (((globalElapsedMs + locMs).toFloat() / totalDurMs) * 80f).toInt().coerceIn(0, 80)
                        onProgress(pct, "${k + 1}/${selectedClips.size}")
                    }
                }
                prevSnapshot?.recycle()
                prevSnapshot = lastBmp?.copy(Bitmap.Config.ARGB_8888, false)
                lastBmp?.recycle()
                globalElapsedMs += clipDurMs
            }
            drain(true)
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }

            // Audio mixing: original clip segments + optional voiceover + optional BGM
            onProgress(85, "audio")
            val totalSamples = ((totalDurMs / 1000.0) * 44100).toInt().coerceAtLeast(1)
            val origClipPcm = if (videoAudioVolume > 0.01f) {
                extractClipsAudioPcm(context, videoUri, selectedClips, totalSamples)
            } else ShortArray(0)
            val voicePcm = if (voiceAudioUri != null) {
                decodeUriAudioToMonoPcm(context, voiceAudioUri, totalDurMs + 5000L)
            } else ShortArray(0)
            val bgmPcm = if (bgmUri != null) {
                decodeUriAudioToMonoPcm(context, bgmUri, totalDurMs + 5000L)
            } else ShortArray(0)

            val hasAudio = origClipPcm.isNotEmpty() || voicePcm.isNotEmpty() || bgmPcm.isNotEmpty()
            if (hasAudio) {
                val mixed = mixMultiTracks(
                    totalSamples = totalSamples,
                    tracks = listOf(
                        Triple(origClipPcm, videoAudioVolume.coerceIn(0f, 1f), false),
                        Triple(voicePcm, 1.0f, false),
                        Triple(bgmPcm, bgmVolume.coerceIn(0f, 1f), true)
                    )
                )
                val audioOnly = File(context.cacheDir, "ca_tmp_${System.nanoTime()}.m4a")
                encodePcmToAacMuxed(mixed, 44100, audioOnly)
                muxVideoAndAudio(videoOnlyFile, audioOnly, finalMp4)
                runCatching { videoOnlyFile.delete() }
                runCatching { audioOnly.delete() }
            } else {
                videoOnlyFile.renameTo(finalMp4)
            }
            onProgress(100, "done")
            finalMp4
        } finally {
            runCatching { retriever.release() }
            runCatching { prevSnapshot?.recycle() }
            runCatching { logoBitmap?.recycle() }
            runCatching { encoder.release() }
            runCatching { muxer.release() }
        }
    }

    private fun drawFit(canvas: Canvas, bmp: Bitmap, w: Int, h: Int, paint: Paint) {
        val s = min(w.toFloat() / bmp.width, h.toFloat() / bmp.height)
        val bw = bmp.width * s
        val bh = bmp.height * s
        val left = (w - bw) / 2f
        val top = (h - bh) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + bw, top + bh), paint)
    }

    private fun extractClipsAudioPcm(
        context: Context,
        uri: Uri,
        clips: List<VideoClipItem>,
        totalSamples: Int
    ): ShortArray {
        val fullVideoPcm = decodeUriAudioToMonoPcm(context, uri, maxDurationMs = 600_000L)
        if (fullVideoPcm.isEmpty()) return ShortArray(0)
        val out = ShortArray(totalSamples)
        var outCursor = 0
        for (c in clips) {
            val startIdx = ((c.startMs / 1000.0) * 44100).toInt().coerceIn(0, fullVideoPcm.size)
            val endIdx = ((c.endMs / 1000.0) * 44100).toInt().coerceIn(startIdx, fullVideoPcm.size)
            val len = min(endIdx - startIdx, out.size - outCursor)
            if (len > 0) {
                System.arraycopy(fullVideoPcm, startIdx, out, outCursor, len)
                outCursor += len
            }
            if (outCursor >= out.size) break
        }
        return out
    }

    private fun decodeUriAudioToMonoPcm(
        context: Context,
        uri: Uri,
        maxDurationMs: Long
    ): ShortArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) return ShortArray(0)
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val outBytes = ByteArrayOutputStream()
            var inputDone = false
            var outputDone = false
            val maxRawBytes = ((maxDurationMs / 1000.0) * 48000 * 2 * 2).toLong()

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                            if (pts > maxDurationMs * 1000L) {
                                inputDone = true
                                val eosIdx = codec.dequeueInputBuffer(5000L)
                                if (eosIdx >= 0) {
                                    codec.queueInputBuffer(eosIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                }
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val of = codec.outputFormat
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (outIdx >= 0) {
                    val buf = codec.getOutputBuffer(outIdx)!!
                    if (info.size > 0 && outBytes.size() < maxRawBytes) {
                        val chunk = ByteArray(info.size)
                        buf.position(info.offset)
                        buf.get(chunk)
                        outBytes.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val raw = outBytes.toByteArray()
            if (raw.isEmpty()) return ShortArray(0)
            val totalShorts = raw.size / 2
            val rawShorts = ShortArray(totalShorts)
            ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)

            val mono = if (channels <= 1) {
                rawShorts
            } else {
                val frameCount = totalShorts / channels
                ShortArray(frameCount) { idx ->
                    var sum = 0
                    for (ch in 0 until channels) sum += rawShorts[idx * channels + ch]
                    (sum / channels).toShort()
                }
            }

            if (sampleRate == 44100 || sampleRate <= 0) return mono
            val ratio = sampleRate.toDouble() / 44100.0
            val resampledLen = (mono.size / ratio).toInt().coerceAtLeast(1)
            return ShortArray(resampledLen) { i ->
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, mono.lastIndex)
                val idx1 = (idx0 + 1).coerceIn(0, mono.lastIndex)
                val frac = srcPos - idx0
                ((mono[idx0] * (1.0 - frac)) + (mono[idx1] * frac)).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } catch (_: Exception) {
            return ShortArray(0)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun mixAudioTracks(
        primary: Pair<ShortArray, Float>,
        secondary: Pair<ShortArray, Float>,
        totalSamples: Int
    ): ShortArray = mixMultiTracks(
        totalSamples = totalSamples,
        tracks = listOf(
            Triple(primary.first, primary.second, false),
            Triple(secondary.first, secondary.second, true)
        )
    )

    private fun mixMultiTracks(
        totalSamples: Int,
        tracks: List<Triple<ShortArray, Float, Boolean>>
    ): ShortArray {
        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            var sum = 0f
            for ((pcm, gain, loop) in tracks) {
                if (pcm.isEmpty() || gain <= 0f) continue
                val sample = if (loop) {
                    pcm[i % pcm.size]
                } else if (i < pcm.size) {
                    pcm[i]
                } else 0
                sum += sample * gain
            }
            out[i] = sum.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun encodePcmToAacMuxed(pcm: ShortArray, sampleRate: Int, outFile: File) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        val totalBytes = pcm.size * 2
        val pcmBytes = ByteArray(totalBytes)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)

        var offset = 0
        var inputDone = false
        var outputDone = false
        val info = MediaCodec.BufferInfo()
        var samplesFed = 0L

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000L)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        buf.clear()
                        if (offset >= totalBytes) {
                            codec.queueInputBuffer(inIdx, 0, 0, (samplesFed * 1_000_000L) / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val chunk = min(buf.remaining(), totalBytes - offset)
                            buf.put(pcmBytes, offset, chunk)
                            val pts = (samplesFed * 1_000_000L) / sampleRate
                            codec.queueInputBuffer(inIdx, 0, chunk, pts, 0)
                            offset += chunk
                            samplesFed += chunk / 2
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5000L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outIdx >= 0) {
                    val buf = codec.getOutputBuffer(outIdx)!!
                    if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
                    if (info.size > 0 && muxerStarted) {
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, buf, info)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outFile: File) {
        val vExt = MediaExtractor()
        val aExt = MediaExtractor()
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            vExt.setDataSource(videoFile.absolutePath)
            aExt.setDataSource(audioFile.absolutePath)
            vExt.selectTrack(0)
            aExt.selectTrack(0)
            val vTrack = muxer.addTrack(vExt.getTrackFormat(0))
            val aTrack = muxer.addTrack(aExt.getTrackFormat(0))
            muxer.start()

            val buffer = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val sz = vExt.readSampleData(buffer, 0)
                if (sz < 0) break
                info.offset = 0
                info.size = sz
                info.presentationTimeUs = vExt.sampleTime
                info.flags = if ((vExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(vTrack, buffer, info)
                vExt.advance()
            }

            while (true) {
                val sz = aExt.readSampleData(buffer, 0)
                if (sz < 0) break
                info.offset = 0
                info.size = sz
                info.presentationTimeUs = aExt.sampleTime
                info.flags = if ((aExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(aTrack, buffer, info)
                aExt.advance()
            }
            muxer.stop()
        } finally {
            runCatching { vExt.release() }
            runCatching { aExt.release() }
            runCatching { muxer.release() }
        }
    }

    suspend fun saveBitmapAsJpegToDownloads(context: Context, bmp: Bitmap, fileName: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/VideoStudioPro")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    } ?: return@runCatching false
                    true
                } else {
                    val file = File(context.filesDir, fileName)
                    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    true
                }
            }.getOrDefault(false)
        }

    suspend fun saveVideoToDownloads(context: Context, srcFile: File, fileName: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoStudioPro")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { inp -> inp.copyTo(out) }
                    } ?: return@runCatching false
                    true
                } else false
            }.getOrDefault(false)
        }

    suspend fun saveSrtToDownloads(context: Context, srtText: String, fileName: String): File =
        withContext(Dispatchers.IO) {
            val file = File(context.filesDir, "exports/$fileName").apply { parentFile?.mkdirs() }
            file.writeText(srtText, Charsets.UTF_8)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/x-subrip")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VideoStudioPro")
                    }
                    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(srtText.toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            }
            file
        }

    fun buildSrtContent(segments: List<String>, minSlideSec: Float): String {
        fun fmtSrt(sec: Double): String {
            val s = max(0.0, sec)
            val h = (s / 3600).toInt()
            val m = ((s % 3600) / 60).toInt()
            val secInt = (s % 60).toInt()
            val ms = ((s % 1.0) * 1000).toInt().coerceIn(0, 999)
            return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, secInt, ms)
        }
        val sb = StringBuilder()
        var t = 0.0
        var counter = 1
        for (raw in segments) {
            val txt = raw.trim()
            if (txt.isEmpty()) continue
            val dur = max(minSlideSec.toDouble(), txt.length * 0.065)
            sb.append(counter++).append('\n')
            sb.append(fmtSrt(t)).append(" --> ").append(fmtSrt(t + dur)).append('\n')
            sb.append(txt).append("\n\n")
            t += dur
        }
        return sb.toString()
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
