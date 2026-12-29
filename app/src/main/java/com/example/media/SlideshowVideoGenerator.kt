package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Free on-device slideshow video generator using native Android MediaCodec (H.264) + MediaMuxer.
 * Applies smooth Ken Burns zoom/pan (1.05x <-> 1.25x alternating per scene) and 600ms crossfades.
 */
object SlideshowVideoGenerator {
    private const val TAG = "SlideshowVideoGen"
    private const val WIDTH = 960 // 16:9 macroblock-aligned (divisible by 16)
    private const val HEIGHT = 544 // closest 16:9 divisible by 16
    private const val FPS = 24
    private const val SCENE_DURATION_MS = 2500
    private const val CROSSFADE_MS = 600
    private const val BITRATE = 3_000_000

    suspend fun renderMp4(
        context: Context,
        scenes: List<Bitmap>,
        onProgress: (Float) -> Unit = {}
    ): File? = withContext(Dispatchers.Default) {
        if (scenes.isEmpty()) return@withContext null

        val outputFile = File(
            MediaUtils.generatedVideosDir(context),
            "pr_video_${System.currentTimeMillis()}.mp4"
        )

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val mime = MediaFormat.MIMETYPE_VIDEO_AVC
            val codecInfo = selectAvcCodec() ?: run {
                Log.w(TAG, "No AVC encoder found")
                return@withContext null
            }
            val colorFormat = selectColorFormat(codecInfo, mime) ?: run {
                Log.w(TAG, "No supported YUV420 color format found")
                return@withContext null
            }

            val format = MediaFormat.createVideoFormat(mime, WIDTH, HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                setInteger(MediaFormat.KEY_BIT_RATE, BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createByCodecName(codecInfo.name)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var trackIndex = -1

            val sceneFrames = (SCENE_DURATION_MS * FPS) / 1000
            val crossfadeFrames = (CROSSFADE_MS * FPS) / 1000
            val totalFrames = scenes.size * sceneFrames - (scenes.size - 1).coerceAtLeast(0) * crossfadeFrames
            val stepMs = 1000.0 / FPS
            val frameBitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frameBitmap)
            val argbPixels = IntArray(WIDTH * HEIGHT)
            val yuvBuffer = ByteArray(WIDTH * HEIGHT * 3 / 2)
            val isSemiPlanar = colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            for (frameIdx in 0 until totalFrames) {
                coroutineContext.ensureActive()

                val timeMs = frameIdx * stepMs
                canvas.drawColor(Color.BLACK)

                drawCompositedFrame(
                    canvas = canvas,
                    scenes = scenes,
                    timeMs = timeMs,
                    paint = paint
                )

                frameBitmap.getPixels(argbPixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
                encodeArgbToYuv420(argbPixels, yuvBuffer, WIDTH, HEIGHT, isSemiPlanar)

                val inputIdx = encoder.dequeueInputBuffer(10_000L)
                if (inputIdx >= 0) {
                    val inputBuf = encoder.getInputBuffer(inputIdx)
                    inputBuf?.clear()
                    inputBuf?.put(yuvBuffer, 0, yuvBuffer.size)
                    val ptsUs = (frameIdx * 1_000_000L) / FPS
                    encoder.queueInputBuffer(inputIdx, 0, yuvBuffer.size, ptsUs, 0)
                }

                muxerStarted = drainEncoder(encoder, muxer, bufferInfo, endOfStream = false, trackIndexRef = {
                    if (trackIndex == -1) trackIndex = it
                    trackIndex
                }, alreadyStarted = muxerStarted)

                if (frameIdx % 6 == 0) {
                    onProgress((frameIdx + 1).toFloat() / totalFrames.toFloat())
                }
            }

            // Signal EOS
            val eosInputIdx = encoder.dequeueInputBuffer(10_000L)
            if (eosInputIdx >= 0) {
                encoder.queueInputBuffer(
                    eosInputIdx,
                    0,
                    0,
                    (totalFrames * 1_000_000L) / FPS,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }
            drainEncoder(encoder, muxer, bufferInfo, endOfStream = true, trackIndexRef = {
                if (trackIndex == -1) trackIndex = it
                trackIndex
            }, alreadyStarted = muxerStarted)

            frameBitmap.recycle()
            onProgress(1f)
            if (outputFile.exists() && outputFile.length() > 1024L) outputFile else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render MP4 slideshow video", e)
            runCatching { outputFile.delete() }
            null
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun drawCompositedFrame(
        canvas: Canvas,
        scenes: List<Bitmap>,
        timeMs: Double,
        paint: Paint
    ) {
        val strideMs = (SCENE_DURATION_MS - CROSSFADE_MS).toDouble()
        for (i in scenes.indices) {
            val startMs = i * strideMs
            val endMs = startMs + SCENE_DURATION_MS
            if (timeMs < startMs || timeMs > endMs) continue

            val progress = ((timeMs - startMs) / SCENE_DURATION_MS).coerceIn(0.0, 1.0).toFloat()
            val alpha = when {
                i > 0 && timeMs - startMs < CROSSFADE_MS -> ((timeMs - startMs) / CROSSFADE_MS).toFloat()
                i < scenes.lastIndex && endMs - timeMs < CROSSFADE_MS -> ((endMs - timeMs) / CROSSFADE_MS).toFloat()
                else -> 1f
            }.coerceIn(0f, 1f)

            drawKenBurnsScene(canvas, scenes[i], i, progress, alpha, paint)
        }
    }

    private fun drawKenBurnsScene(
        canvas: Canvas,
        bitmap: Bitmap,
        sceneIndex: Int,
        progress: Float,
        alpha: Float,
        paint: Paint
    ) {
        // Alternating zoom-in / zoom-out (1.05x <-> 1.25x) with directional panning
        val zoomIn = sceneIndex % 2 == 0
        val scale = if (zoomIn) 1.05f + 0.20f * progress else 1.25f - 0.20f * progress
        val coverScale = max(
            WIDTH.toFloat() / bitmap.width.toFloat(),
            HEIGHT.toFloat() / bitmap.height.toFloat()
        ) * scale

        val drawW = bitmap.width * coverScale
        val drawH = bitmap.height * coverScale
        val extraX = (drawW - WIDTH) * 0.5f
        val extraY = (drawH - HEIGHT) * 0.5f
        val panDir = if (sceneIndex % 2 == 0) 1f else -1f
        val offsetX = (progress - 0.5f) * 2f * extraX * 0.6f * panDir
        val offsetY = (progress - 0.5f) * 2f * extraY * 0.35f

        val left = (WIDTH - drawW) / 2f + offsetX
        val top = (HEIGHT - drawH) / 2f + offsetY
        paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawBitmap(
            bitmap,
            Rect(0, 0, bitmap.width, bitmap.height),
            RectF(left, top, left + drawW, top + drawH),
            paint
        )
    }

    private fun selectAvcCodec(): MediaCodecInfo? {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        return list.codecInfos.firstOrNull { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
        }
    }

    private fun selectColorFormat(info: MediaCodecInfo, mime: String): Int? {
        val caps = info.getCapabilitiesForType(mime)
        val supported = caps.colorFormats
        return when {
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar in supported ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar in supported ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            else -> null
        }
    }

    private fun encodeArgbToYuv420(
        argb: IntArray,
        yuv: ByteArray,
        width: Int,
        height: Int,
        semiPlanar: Boolean
    ) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        val halfFrame = frameSize / 4

        var index = 0
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[index++]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()

                if (j % 2 == 0 && i % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (semiPlanar) {
                        yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                        yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                    } else {
                        yuv[uvIndex] = u.coerceIn(0, 255).toByte()
                        yuv[uvIndex + halfFrame] = v.coerceIn(0, 255).toByte()
                        uvIndex++
                    }
                }
            }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        trackIndexRef: (Int) -> Int,
        alreadyStarted: Boolean
    ): Boolean {
        var started = alreadyStarted
        var tries = 0
        while (tries < 60) {
            val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    tries++
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!started) {
                        val trackIdx = muxer.addTrack(encoder.outputFormat)
                        trackIndexRef(trackIdx)
                        muxer.start()
                        started = true
                    }
                }
                outIdx >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIdx)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        bufferInfo.size = 0
                    }
                    if (bufferInfo.size != 0 && started && encodedData != null) {
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndexRef(-1), encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                }
            }
        }
        return started
    }
}
