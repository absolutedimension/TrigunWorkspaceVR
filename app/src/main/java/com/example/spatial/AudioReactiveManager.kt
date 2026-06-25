package com.example.spatial

import android.media.audiofx.Visualizer
import android.util.Log
import kotlin.math.sqrt

class AudioReactiveManager {
    private var visualizer: Visualizer? = null
    private var isEnabled = false

    // Normalized smoothed frequency bands (0.0 to 1.0)
    var audioBass: Float = 0f
        private set
    var audioMidLow: Float = 0f
        private set
    var audioMid: Float = 0f
        private set
    var audioMidHigh: Float = 0f
        private set
    var audioTreble: Float = 0f
        private set

    // Smoothing factor (0.0 to 1.0, lower is smoother/slower)
    private val smoothing = 0.25f

    fun attachToAudioSession(audioSessionId: Int) {
        try {
            release()
            
            visualizer = Visualizer(audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1] // Max resolution (usually 1024)
                
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, rate: Int) {
                        // Not used for FFT
                    }

                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, rate: Int) {
                        fft?.let { processFFT(it) }
                    }
                }, Visualizer.getMaxCaptureRate(), false, true)
                
                enabled = true
                isEnabled = true
            }
            Log.i("AudioReactive", "Attached to audio session $audioSessionId")
        } catch (e: Exception) {
            Log.e("AudioReactive", "Failed to attach Visualizer: ${e.message}")
            isEnabled = false
        }
    }

    private fun processFFT(fft: ByteArray) {
        val n = fft.size / 2
        val magnitudes = FloatArray(n)

        // Convert byte pairs to magnitudes
        for (i in 0 until n) {
            val real = fft[2 * i].toFloat()
            val imag = fft[2 * i + 1].toFloat()
            magnitudes[i] = sqrt((real * real) + (imag * imag))
        }

        // Group into bands
        // Bin size depends on captureSize and sample rate, roughly:
        // Bass: ~20-150Hz (bins 1-3)
        // MidLow: ~150-500Hz (bins 4-8)
        // Mid: ~500-2000Hz (bins 9-20)
        // MidHigh: ~2-6kHz (bins 21-50)
        // Treble: ~6-20kHz (bins 51+)
        
        var rawBass = 0f
        for (i in 1..3) if (i < n) rawBass += magnitudes[i]
        rawBass /= 3f

        var rawMidLow = 0f
        for (i in 4..8) if (i < n) rawMidLow += magnitudes[i]
        rawMidLow /= 5f

        var rawMid = 0f
        for (i in 9..20) if (i < n) rawMid += magnitudes[i]
        rawMid /= 12f

        var rawMidHigh = 0f
        for (i in 21..50) if (i < n) rawMidHigh += magnitudes[i]
        rawMidHigh /= 30f

        var rawTreble = 0f
        var trebleCount = 0
        for (i in 51 until n) {
            rawTreble += magnitudes[i]
            trebleCount++
        }
        if (trebleCount > 0) rawTreble /= trebleCount.toFloat()

        // Normalize based on a reasonable max magnitude (e.g., 50-100 for loud music)
        // This threshold will need tuning based on actual audio
        val normalizeFactor = 100f
        val normBass = (rawBass / normalizeFactor).coerceIn(0f, 1f)
        val normMidLow = (rawMidLow / normalizeFactor).coerceIn(0f, 1f)
        val normMid = (rawMid / normalizeFactor).coerceIn(0f, 1f)
        val normMidHigh = (rawMidHigh / normalizeFactor).coerceIn(0f, 1f)
        val normTreble = (rawTreble / normalizeFactor).coerceIn(0f, 1f)

        // Apply exponential smoothing
        audioBass = lerp(audioBass, normBass, smoothing)
        audioMidLow = lerp(audioMidLow, normMidLow, smoothing)
        audioMid = lerp(audioMid, normMid, smoothing)
        audioMidHigh = lerp(audioMidHigh, normMidHigh, smoothing)
        audioTreble = lerp(audioTreble, normTreble, smoothing)
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction
    }

    fun release() {
        visualizer?.enabled = false
        visualizer?.release()
        visualizer = null
        isEnabled = false
    }
}
