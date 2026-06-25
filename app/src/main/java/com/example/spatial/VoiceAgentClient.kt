package com.example.spatial

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.*
import kotlin.coroutines.coroutineContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/** 
 * Hands-Free Conversational Voice Agent Client.
 * Uses manual AudioRecord with RMS VAD -> Meta Voice SDK (Wit.ai) STT -> OpenClaw API -> Azure TTS.
 */
class VoiceAgentClient(
    private val context: Context
) {
    var onEvent: ((VoiceEvent) -> Unit)? = null
    var onLipSync: ((amplitude: Float) -> Unit)? = null
    private var lipSyncJob: Job? = null

    sealed class VoiceEvent {
        data class StatusChanged(val status: String) : VoiceEvent()
        data class Transcript(val role: String, val text: String) : VoiceEvent()
        data class AudioChunk(val pcmData: ByteArray) : VoiceEvent()
        object AudioEnd : VoiceEvent()
        data class Error(val message: String) : VoiceEvent()
    }

    companion object {
        private const val TAG = "VoiceAgent"
        private const val WIT_AI_TOKEN = "FIDTAPFRAFZXYCMJ5LSJX3IJ2KTGCKQK" 
        private const val WIT_AI_URL = "https://api.wit.ai/dictation"
        private const val OPENCLAW_URL = "https://20.17.162.80:8000/api/chat/completions"
        private const val OPENCLAW_TOKEN = "9ae86fab3a8d5cfea4c1c4063d3c9678edffde065355d724"
        private const val AZURE_TTS_URL = "https://20.17.162.80:8000/api/tts"

        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        
        private const val NOISE_THRESHOLD_RMS = 100
        private const val SILENCE_TIMEOUT_FRAMES = 35 
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val client = OkHttpClient.Builder()
        .readTimeout(45, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .hostnameVerifier { _, _ -> true }
        .sslSocketFactory(
            javax.net.ssl.SSLContext.getInstance("SSL").apply {
                init(null, arrayOf<javax.net.ssl.TrustManager>(object : javax.net.ssl.X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
                    override fun checkServerTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
                    override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = arrayOf()
                }), java.security.SecureRandom())
            }.socketFactory,
            object : javax.net.ssl.X509TrustManager {
                override fun checkClientTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out java.security.cert.X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = arrayOf()
            }
        )
        .build()

    private var audioRecord: AudioRecord? = null
    private var mediaPlayer: android.media.MediaPlayer? = null
    
    private var isRecording = false
    private var isSpeaking = false 
    private var isSpeakingAI = false 
    private var pcmBufferOutputStream = ByteArrayOutputStream()
    private var currentSimulationContext = ""
    private var currentCategory: String? = null

    fun updateContext(category: String?, context: String) {
        currentCategory = category
        currentSimulationContext = context
        Log.d(TAG, "Context updated -> category=$category, context=$context")
    }

    fun connect(simulationContext: String = "") {
        currentSimulationContext = simulationContext
        onEvent?.invoke(VoiceEvent.StatusChanged("listening quietly..."))
        Log.d(TAG, "Hands-Free Voice Agent initialized.")
        scope.launch { startVadLoop() }
    }

    private fun recordAudioPermission(): Boolean {
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Missing RECORD_AUDIO permission!")
            onEvent?.invoke(VoiceEvent.StatusChanged("Need Mic Permission"))
            return false
        }
        return true
    }

    private suspend fun startVadLoop() {
        if (!recordAudioPermission()) return
        
        while (isSpeakingAI) {
            delay(500)
        }
        
        val minBufSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        val frameSize = 3200 
        
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            minBufSize.coerceAtLeast(frameSize * 4)
        )

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord initialization failed")
            return
        }

        this.audioRecord = record
        record.startRecording()

        isRecording = true
        isSpeaking = false 
        pcmBufferOutputStream.reset()
        
        val buf = ByteArray(frameSize)
        var silenceFrames = 0

        Log.d(TAG, "VAD: Listening for speech started...")
        onEventOnMain(VoiceEvent.StatusChanged("listening quietly..."))

        while (coroutineContext.isActive && isRecording) {
            val readBytes = record.read(buf, 0, buf.size)
            if (readBytes > 0) {
                val rms = calculateRms(buf, 0, readBytes)
                
                if (rms > NOISE_THRESHOLD_RMS) {
                    silenceFrames = 0
                    if (!isSpeaking) {
                        isSpeaking = true
                        Log.d(TAG, "VAD: Speech Detected (RMS: $rms)")
                        onEventOnMain(VoiceEvent.StatusChanged("recording..."))
                        pcmBufferOutputStream.reset()
                    }
                    pcmBufferOutputStream.write(buf, 0, readBytes)
                } else if (isSpeaking) {
                    silenceFrames++
                    pcmBufferOutputStream.write(buf, 0, readBytes)
                    
                    if (silenceFrames >= SILENCE_TIMEOUT_FRAMES) {
                        isSpeaking = false
                        isRecording = false
                        val finalAudio = pcmBufferOutputStream.toByteArray()
                        Log.d(TAG, "VAD: Silence timeout. Stop. Captured ${finalAudio.size} bytes.")
                        
                        if (finalAudio.size > 32000) {
                            onEventOnMain(VoiceEvent.StatusChanged("transcribing..."))
                            processPipeline(finalAudio)
                        } else {
                            Log.d(TAG, "VAD: Too short, discard.")
                            onEventOnMain(VoiceEvent.StatusChanged("listening quietly..."))
                        }
                    }
                }
            }
        }
        
        try {
            record.stop()
            record.release()
        } catch (_: Exception) {}
        this.audioRecord = null
    }

    private fun onEventOnMain(event: VoiceEvent) {
        scope.launch(Dispatchers.Main) {
            onEvent?.invoke(event)
        }
    }

    private suspend fun processPipeline(rawPcm: ByteArray) {
        isSpeaking = true 
        try {
            val contentType = "audio/raw;encoding=signed-integer;bits=16;rate=16000;endian=little"
            val audioRequestBody = rawPcm.toRequestBody(contentType.toMediaType())
            
            val sttRequest = Request.Builder()
                .url(WIT_AI_URL)
                .addHeader("Authorization", "Bearer $WIT_AI_TOKEN")
                .addHeader("Content-Type", contentType)
                .post(audioRequestBody)
                .build()

            val sttResponse = client.newCall(sttRequest).execute()
            val sttResponseStr = sttResponse.body?.string() ?: ""
            Log.d(TAG, "Wit.ai Raw Response: $sttResponseStr")
            
            if (!sttResponse.isSuccessful) {
                throw RuntimeException("Wit.ai STT failed")
            }

            var transcribedText = ""
            // Extract all { ... } blocks recursively or via non-greedy regex
            val jsonRegex = "\\{(?:[^{}]|\\{(?:[^{}]|\\{[^{}]*\\})*\\})*\\}".toRegex()
            val matches = jsonRegex.findAll(sttResponseStr)
            
            for (match in matches) {
                try {
                    val obj = JSONObject(match.value)
                    val text = obj.optString("text", "")
                    val type = obj.optString("type", "")
                    
                    if (type == "FINAL_TRANSCRIPTION") {
                        transcribedText = text
                        break
                    } else if (text.length > transcribedText.length) {
                        transcribedText = text
                    }
                } catch (_: Exception) {}
            }
            
            if (transcribedText.isBlank() || transcribedText.length < 2) {
                Log.d(TAG, "VAD: Discarding junk transcription (raw size: ${sttResponseStr.length})")
                return
            }

            Log.d(TAG, "VAD: Transcribed Text recognized: '$transcribedText'")
            onEventOnMain(VoiceEvent.Transcript("USER", transcribedText))
            onEventOnMain(VoiceEvent.StatusChanged("thinking..."))

            val baseContext = currentSimulationContext.ifEmpty { "" }
            val systemPrompt = """You are Professor Nova, a friendly XR tutor. 
- ALWAYS reply in 1-2 SHORT sentences maximum. 
- NEVER read lists, bullet points or paragraphs.
- Be warm, casual, and direct.
- Context: ${baseContext}""".trimIndent()

            val llmBody = JSONObject().apply {
                put("model", "llama3.2:3b")
                put("messages", JSONArray().apply {
                    put(JSONObject().apply { put("role", "system"); put("content", systemPrompt) })
                    put(JSONObject().apply { put("role", "user"); put("content", transcribedText) })
                })
                put("temperature", 0.7)
                put("max_tokens", 80)
            }

            val llmRequest = Request.Builder()
                .url(OPENCLAW_URL)
                .addHeader("Authorization", "Bearer $OPENCLAW_TOKEN")
                .post(llmBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val llmResponse = client.newCall(llmRequest).execute()
            val llmResponseJson = JSONObject(llmResponse.body?.string() ?: "")
            val aiTextResponse = llmResponseJson.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")

            if (aiTextResponse != null) {
                onEventOnMain(VoiceEvent.Transcript("AI", aiTextResponse))
                fetchAndPlayAzureTTS(aiTextResponse)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception in Pipeline: $e")
        } finally {
            isSpeaking = false
            scope.launch {
                delay(1000)
                if (isActive) startVadLoop()
            }
        }
    }

    private fun extractAmplitudeTimeline(wavBytes: ByteArray, sampleRate: Int, frameMs: Int): List<Float> {
        val headerSize = 44
        if (wavBytes.size <= headerSize) return emptyList()
        val pcm = wavBytes.copyOfRange(headerSize, wavBytes.size)
        val samplesPerFrame = sampleRate * frameMs / 1000
        val bytesPerFrame = samplesPerFrame * 2 
        val frames = mutableListOf<Float>()
        var i = 0
        var globalMax = 1.0 
        val rawRms = mutableListOf<Double>()
        while (i + bytesPerFrame <= pcm.size) {
            val rms = calculateRms(pcm, i, bytesPerFrame)
            rawRms.add(rms)
            if (rms > globalMax) globalMax = rms
            i += bytesPerFrame
        }
        rawRms.forEach { frames.add((it / globalMax).toFloat().coerceIn(0f, 1f)) }
        return frames
    }

    private fun calculateRms(buffer: ByteArray, offset: Int, length: Int): Double {
        var sum = 0.0
        val shortCount = length / 2
        for (i in 0 until shortCount) {
            val idx = offset + i * 2
            if (idx + 1 >= buffer.size) break
            val sample = (buffer[idx + 1].toInt() shl 8) or (buffer[idx].toInt() and 0xFF)
            sum += (sample * sample).toDouble()
        }
        return if (shortCount > 0) sqrt(sum / shortCount) else 0.0
    }

    private suspend fun fetchAndPlayAzureTTS(text: String) {
        onEventOnMain(VoiceEvent.StatusChanged("speaking..."))
        try {
            val jsonBody = JSONObject().apply { put("text", text) }
            val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(AZURE_TTS_URL).post(requestBody).build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful && response.body != null) {
                val bytes = response.body!!.bytes()
                val tempFile = java.io.File(context.cacheDir, "nova_tts.wav")
                tempFile.writeBytes(bytes)

                val amplitudeFrames = extractAmplitudeTimeline(bytes, SAMPLE_RATE, 80)

                withContext(Dispatchers.Main) {
                    mediaPlayer?.release()
                    isSpeakingAI = true
                    mediaPlayer = android.media.MediaPlayer().apply {
                        setDataSource(tempFile.absolutePath)
                        setOnCompletionListener {
                            it.release()
                            mediaPlayer = null
                            lipSyncJob?.cancel()
                            onLipSync?.invoke(0f)
                            isSpeakingAI = false 
                            onEventOnMain(VoiceEvent.StatusChanged("listening quietly..."))
                        }
                        prepare()
                        start()
                    }

                    lipSyncJob?.cancel()
                    lipSyncJob = scope.launch(Dispatchers.Default) {
                        for (frame in amplitudeFrames) {
                            onLipSync?.invoke(frame)
                            delay(80)
                        }
                        onLipSync?.invoke(0f)
                    }
                }
            } else {
                isSpeakingAI = false
                onEventOnMain(VoiceEvent.StatusChanged("listening quietly..."))
            }
        } catch(e: Exception) {
            Log.e(TAG, "TTS Exception: $e")
            isSpeakingAI = false
            onEventOnMain(VoiceEvent.StatusChanged("listening quietly..."))
        }
    }

    fun disconnect() {
        try { audioRecord?.stop(); audioRecord?.release() } catch (_: Exception) {}
        mediaPlayer?.release()
        audioRecord = null
        mediaPlayer = null
        scope.cancel()
    }
}
