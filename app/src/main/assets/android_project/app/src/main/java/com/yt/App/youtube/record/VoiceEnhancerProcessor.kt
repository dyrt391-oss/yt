package com.yt.App.youtube.record

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class VoiceEnhancementSettings(
    val noiseReductionEnabled: Boolean = true,
    val noiseReductionStrength: Float = 0.65f, // 0..1
    val noiseGateEnabled: Boolean = true,
    val noiseGateThresholdDb: Float = -44f, // -60..-20
    val equalizerEnabled: Boolean = true,
    val lowCutHz: Float = 90f,
    val midPresenceDb: Float = 3.0f, // -6..+9
    val highAirDb: Float = 2.0f, // -6..+9
    val compressorEnabled: Boolean = true,
    val compressorThresholdDb: Float = -18f, // -30..-6
    val compressorRatio: Float = 3.2f, // 1.5..6.0
    val normalizationEnabled: Boolean = true,
    val clarityEnabled: Boolean = true,
    val clarityAmount: Float = 0.55f // 0..1
) {
    fun toJson(): String = JSONObject().apply {
        put("noiseReductionEnabled", noiseReductionEnabled)
        put("noiseReductionStrength", noiseReductionStrength.toDouble())
        put("noiseGateEnabled", noiseGateEnabled)
        put("noiseGateThresholdDb", noiseGateThresholdDb.toDouble())
        put("equalizerEnabled", equalizerEnabled)
        put("lowCutHz", lowCutHz.toDouble())
        put("midPresenceDb", midPresenceDb.toDouble())
        put("highAirDb", highAirDb.toDouble())
        put("compressorEnabled", compressorEnabled)
        put("compressorThresholdDb", compressorThresholdDb.toDouble())
        put("compressorRatio", compressorRatio.toDouble())
        put("normalizationEnabled", normalizationEnabled)
        put("clarityEnabled", clarityEnabled)
        put("clarityAmount", clarityAmount.toDouble())
    }.toString()

    companion object {
        fun fromJson(json: String): VoiceEnhancementSettings {
            if (json.isBlank() || json == "{}") return VoiceEnhancementSettings()
            return try {
                val o = JSONObject(json)
                VoiceEnhancementSettings(
                    noiseReductionEnabled = o.optBoolean("noiseReductionEnabled", true),
                    noiseReductionStrength = o.optDouble("noiseReductionStrength", 0.65).toFloat(),
                    noiseGateEnabled = o.optBoolean("noiseGateEnabled", true),
                    noiseGateThresholdDb = o.optDouble("noiseGateThresholdDb", -44.0).toFloat(),
                    equalizerEnabled = o.optBoolean("equalizerEnabled", true),
                    lowCutHz = o.optDouble("lowCutHz", 90.0).toFloat(),
                    midPresenceDb = o.optDouble("midPresenceDb", 3.0).toFloat(),
                    highAirDb = o.optDouble("highAirDb", 2.0).toFloat(),
                    compressorEnabled = o.optBoolean("compressorEnabled", true),
                    compressorThresholdDb = o.optDouble("compressorThresholdDb", -18.0).toFloat(),
                    compressorRatio = o.optDouble("compressorRatio", 3.2).toFloat(),
                    normalizationEnabled = o.optBoolean("normalizationEnabled", true),
                    clarityEnabled = o.optBoolean("clarityEnabled", true),
                    clarityAmount = o.optDouble("clarityAmount", 0.55).toFloat()
                )
            } catch (_: Exception) {
                VoiceEnhancementSettings()
            }
        }
    }
}

/**
 * Low-RAM streaming on-device studio voice enhancement DSP pipeline:
 * High-pass rumble filter -> Adaptive noise floor reduction -> Smooth noise gate ->
 * 3-band Biquad EQ + Voice clarity harmonic presence -> Soft-knee compressor -> Peak/RMS normalization.
 */
object VoiceEnhancerProcessor {

    const val SAMPLE_RATE = 44100
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16
    const val WAV_HEADER_SIZE = 44

    fun processWavFile(
        rawWavFile: File,
        outEnhancedWavFile: File,
        settings: VoiceEnhancementSettings,
        onProgress: (Float) -> Unit = {}
    ): Boolean {
        if (!rawWavFile.exists() || rawWavFile.length() <= WAV_HEADER_SIZE) return false
        val totalDataBytes = rawWavFile.length() - WAV_HEADER_SIZE
        val totalSamples = (totalDataBytes / 2L).coerceAtLeast(1L)

        // Pass 1: Measure noise floor (15th percentile block RMS) and peak level using tiny 4096-sample buffer
        val blockRmsList = ArrayList<Float>((totalSamples / 2048L).toInt().coerceIn(1, 20000))
        val byteBuf = ByteArray(8192)
        BufferedInputStream(FileInputStream(rawWavFile), 16384).use { input ->
            input.skip(WAV_HEADER_SIZE.toLong())
            while (true) {
                val read = input.read(byteBuf)
                if (read <= 1) break
                val sampleCount = read / 2
                var sumSq = 0.0
                for (i in 0 until sampleCount) {
                    val lo = byteBuf[i * 2].toInt() and 0xFF
                    val hi = byteBuf[i * 2 + 1].toInt()
                    val s = ((hi shl 8) or lo).toShort() / 32768f
                    sumSq += (s * s)
                }
                val rms = sqrt((sumSq / sampleCount.coerceAtLeast(1))).toFloat()
                if (blockRmsList.size < 20000) blockRmsList.add(rms)
            }
        }
        onProgress(0.25f)

        val sortedRms = blockRmsList.sorted()
        val noiseFloorRms = if (sortedRms.isNotEmpty()) {
            sortedRms[(sortedRms.size * 0.15f).toInt().coerceIn(0, sortedRms.lastIndex)]
        } else 0.002f

        // Temp float->PCM pass with DSP chain; pass 2 writes normalized output or pre-norm then scales
        val tempPcmFile = File(outEnhancedWavFile.parentFile, "${outEnhancedWavFile.nameWithoutExtension}_tmp.pcm")
        var processedPeak = 0.0001f

        val hpf = BiquadFilter.highPass(SAMPLE_RATE.toFloat(), settings.lowCutHz.coerceIn(50f, 200f), 0.707f)
        val midBoost = BiquadFilter.peakingEq(SAMPLE_RATE.toFloat(), 2800f, 1.1f, if (settings.equalizerEnabled) settings.midPresenceDb else 0f)
        val clarityBoost = BiquadFilter.peakingEq(SAMPLE_RATE.toFloat(), 4600f, 1.3f, if (settings.clarityEnabled) settings.clarityAmount * 4.5f else 0f)
        val highShelf = BiquadFilter.highShelf(SAMPLE_RATE.toFloat(), 7500f, 0.707f, if (settings.equalizerEnabled) settings.highAirDb else 0f)

        val gateThresholdLin = 10.0.pow((settings.noiseGateThresholdDb / 20f).toDouble()).toFloat()
        val compThresholdLin = 10.0.pow((settings.compressorThresholdDb / 20f).toDouble()).toFloat()
        val compRatio = settings.compressorRatio.coerceIn(1.2f, 8.0f)

        var gateGain = 1f
        var envFollower = 0f
        var compEnv = 0f
        var samplesDone = 0L

        val gateAttack = 0.015f
        val gateRelease = 0.0012f
        val compAttack = 0.01f
        val compRelease = 0.0025f

        BufferedInputStream(FileInputStream(rawWavFile), 16384).use { input ->
            BufferedOutputStream(FileOutputStream(tempPcmFile), 16384).use { out ->
                input.skip(WAV_HEADER_SIZE.toLong())
                while (true) {
                    val read = input.read(byteBuf)
                    if (read <= 1) break
                    val sampleCount = read / 2
                    for (i in 0 until sampleCount) {
                        val lo = byteBuf[i * 2].toInt() and 0xFF
                        val hi = byteBuf[i * 2 + 1].toInt()
                        var x = ((hi shl 8) or lo).toShort() / 32768f

                        // 1. High-pass filter (removes breath thumps / mic handling rumble)
                        x = hpf.process(x)

                        // Envelope tracking
                        val absX = abs(x)
                        envFollower = if (absX > envFollower) {
                            envFollower + 0.04f * (absX - envFollower)
                        } else {
                            envFollower + 0.002f * (absX - envFollower)
                        }

                        // 2. Adaptive Noise Reduction (smooth downward expansion near measured noise floor)
                        if (settings.noiseReductionEnabled) {
                            val floorMargin = (noiseFloorRms * 2.2f).coerceIn(0.001f, 0.08f)
                            if (envFollower < floorMargin) {
                                val ratio = (envFollower / floorMargin).coerceIn(0f, 1f)
                                val atten = 1f - settings.noiseReductionStrength * (1f - ratio * ratio)
                                x *= atten.coerceIn(0.12f, 1f)
                            }
                        }

                        // 3. Noise Gate
                        if (settings.noiseGateEnabled) {
                            val targetGate = if (envFollower >= gateThresholdLin) 1f else 0.08f
                            val coeff = if (targetGate > gateGain) gateAttack else gateRelease
                            gateGain += coeff * (targetGate - gateGain)
                            x *= gateGain
                        }

                        // 4. Equalizer & Voice Clarity
                        if (settings.equalizerEnabled || settings.clarityEnabled) {
                            x = midBoost.process(x)
                            x = clarityBoost.process(x)
                            x = highShelf.process(x)
                        }

                        // 5. Compressor
                        if (settings.compressorEnabled) {
                            val a = abs(x)
                            val cCoeff = if (a > compEnv) compAttack else compRelease
                            compEnv += cCoeff * (a - compEnv)
                            if (compEnv > compThresholdLin) {
                                val overDb = 20f * log10((compEnv / compThresholdLin).coerceAtLeast(1f))
                                val reducedDb = overDb / compRatio
                                val gainDb = reducedDb - overDb + 2.5f // subtle makeup
                                val gain = 10.0.pow((gainDb / 20f).toDouble()).toFloat()
                                x *= gain
                            } else {
                                x *= 1.18f
                            }
                        }

                        processedPeak = max(processedPeak, abs(x))
                        val clamped = x.coerceIn(-1f, 1f)
                        val pcm = (clamped * 32767f).toInt().toShort()
                        byteBuf[i * 2] = (pcm.toInt() and 0xFF).toByte()
                        byteBuf[i * 2 + 1] = ((pcm.toInt() shr 8) and 0xFF).toByte()
                    }
                    out.write(byteBuf, 0, sampleCount * 2)
                    samplesDone += sampleCount
                    if (samplesDone % 44100L == 0L) {
                        onProgress(0.25f + 0.5f * (samplesDone.toFloat() / totalSamples))
                    }
                }
            }
        }

        // 6. Final Normalization Pass + WAV Header
        val targetPeak = 0.89f // ~ -1.0 dBFS
        val normGain = if (settings.normalizationEnabled && processedPeak > 0.01f) {
            (targetPeak / processedPeak).coerceIn(0.75f, 4.5f)
        } else {
            1.0f
        }

        var writtenDataBytes = 0L
        BufferedInputStream(FileInputStream(tempPcmFile), 16384).use { input ->
            BufferedOutputStream(FileOutputStream(outEnhancedWavFile), 16384).use { out ->
                out.write(ByteArray(WAV_HEADER_SIZE)) // placeholder
                while (true) {
                    val read = input.read(byteBuf)
                    if (read <= 1) break
                    val sampleCount = read / 2
                    for (i in 0 until sampleCount) {
                        val lo = byteBuf[i * 2].toInt() and 0xFF
                        val hi = byteBuf[i * 2 + 1].toInt()
                        var x = (((hi shl 8) or lo).toShort() / 32768f) * normGain
                        // Soft brickwall limiter via tanh above 0.92
                        if (abs(x) > 0.92f) {
                            val sign = if (x >= 0f) 1f else -1f
                            x = sign * (0.92f + 0.075f * tanh(((abs(x) - 0.92f) / 0.15f).toDouble()).toFloat())
                        }
                        val pcm = (x.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                        byteBuf[i * 2] = (pcm.toInt() and 0xFF).toByte()
                        byteBuf[i * 2 + 1] = ((pcm.toInt() shr 8) and 0xFF).toByte()
                    }
                    val bytesChunk = sampleCount * 2
                    out.write(byteBuf, 0, bytesChunk)
                    writtenDataBytes += bytesChunk
                }
            }
        }
        tempPcmFile.delete()
        writeWavHeader(outEnhancedWavFile, writtenDataBytes, SAMPLE_RATE, CHANNELS, BITS_PER_SAMPLE)
        onProgress(1.0f)
        return true
    }

    fun writeWavHeader(
        wavFile: File,
        totalAudioLen: Long,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = CHANNELS,
        bitsPerSample: Int = BITS_PER_SAMPLE
    ) {
        val totalDataLen = totalAudioLen + 36L
        val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8L
        val blockAlign = (channels * bitsPerSample / 8)
        val header = ByteArray(WAV_HEADER_SIZE)

        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        putIntLe(header, 4, totalDataLen.toInt())
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        putIntLe(header, 16, 16) // PCM subchunk size
        putShortLe(header, 20, 1) // AudioFormat = 1 (PCM)
        putShortLe(header, 22, channels)
        putIntLe(header, 24, sampleRate)
        putIntLe(header, 28, byteRate.toInt())
        putShortLe(header, 32, blockAlign)
        putShortLe(header, 34, bitsPerSample)
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        putIntLe(header, 40, totalAudioLen.toInt())

        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(0L)
            raf.write(header)
        }
    }

    private fun putIntLe(buf: ByteArray, offset: Int, v: Int) {
        buf[offset] = (v and 0xFF).toByte()
        buf[offset + 1] = ((v shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((v shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((v shr 24) and 0xFF).toByte()
    }

    private fun putShortLe(buf: ByteArray, offset: Int, v: Int) {
        buf[offset] = (v and 0xFF).toByte()
        buf[offset + 1] = ((v shr 8) and 0xFF).toByte()
    }

    fun extractWaveformPeaks(wavFile: File, targetBars: Int = 64): List<Float> {
        if (!wavFile.exists() || wavFile.length() <= WAV_HEADER_SIZE || targetBars <= 0) {
            return emptyList()
        }
        val dataBytes = wavFile.length() - WAV_HEADER_SIZE
        val totalSamples = (dataBytes / 2L).coerceAtLeast(1L)
        val samplesPerBar = (totalSamples / targetBars).coerceAtLeast(1L)
        val peaks = MutableList(targetBars) { 0f }

        val buf = ByteArray(8192)
        var sampleIndex = 0L
        BufferedInputStream(FileInputStream(wavFile), 16384).use { input ->
            input.skip(WAV_HEADER_SIZE.toLong())
            while (true) {
                val read = input.read(buf)
                if (read <= 1) break
                val count = read / 2
                for (i in 0 until count) {
                    val barIdx = ((sampleIndex * targetBars) / totalSamples).toInt().coerceIn(0, targetBars - 1)
                    val lo = buf[i * 2].toInt() and 0xFF
                    val hi = buf[i * 2 + 1].toInt()
                    val amp = abs(((hi shl 8) or lo).toShort() / 32768f)
                    if (amp > peaks[barIdx]) peaks[barIdx] = amp
                    sampleIndex++
                }
            }
        }
        return peaks
    }

    private class BiquadFilter(
        private val b0: Float,
        private val b1: Float,
        private val b2: Float,
        private val a1: Float,
        private val a2: Float
    ) {
        private var z1 = 0f
        private var z2 = 0f

        fun process(input: Float): Float {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        companion object {
            fun highPass(fs: Float, fc: Float, q: Float): BiquadFilter {
                val w0 = 2.0 * PI * fc / fs
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    b1 = (-(1.0 + cosW0) / a0).toFloat(),
                    b2 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    a1 = (-2.0 * cosW0 / a0).toFloat(),
                    a2 = ((1.0 - alpha) / a0).toFloat()
                )
            }

            fun peakingEq(fs: Float, fc: Float, q: Float, gainDb: Float): BiquadFilter {
                if (abs(gainDb) < 0.05f) return BiquadFilter(1f, 0f, 0f, 0f, 0f)
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * fc / fs
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha / a
                return BiquadFilter(
                    b0 = ((1.0 + alpha * a) / a0).toFloat(),
                    b1 = (-2.0 * cosW0 / a0).toFloat(),
                    b2 = ((1.0 - alpha * a) / a0).toFloat(),
                    a1 = (-2.0 * cosW0 / a0).toFloat(),
                    a2 = ((1.0 - alpha / a) / a0).toFloat()
                )
            }

            fun highShelf(fs: Float, fc: Float, q: Float, gainDb: Float): BiquadFilter {
                if (abs(gainDb) < 0.05f) return BiquadFilter(1f, 0f, 0f, 0f, 0f)
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * fc / fs
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                return BiquadFilter(
                    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha) / a0).toFloat(),
                    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0) / a0).toFloat(),
                    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat(),
                    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0) / a0).toFloat(),
                    a2 = (((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat()
                )
            }
        }
    }
}
