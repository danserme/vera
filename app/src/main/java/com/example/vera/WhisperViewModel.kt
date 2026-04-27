package com.example.vera

import android.app.Application
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File

class WhisperViewModel(application: Application) : AndroidViewModel(application) {
    private val whisperHelper = WhisperEngine(application)
    private val audioRecorder = AudioRecorder()
    private val pcmFile = File(application.filesDir, "recording.pcm")

    private var recordingJob: Job? = null

    var state by mutableStateOf(RecordingState.Idle)
    var seconds by mutableIntStateOf(0)
    var transcriptionText by mutableStateOf("")
    var detectedIntent by mutableStateOf("")
    var isInitialized by mutableStateOf(false)
    
    // Model Selection State
    val availableModels = listOf(
        "B-ggml-model-q8_0.bin",
        "P1-ggml-model-q8_0.bin",
        "P2-ggml-model-q8_0.bin"
    )
    var currentModel by mutableStateOf<String?>(null)
    var showModelSelection by mutableStateOf(true)

    fun selectModel(modelName: String) {
        currentModel = modelName
        showModelSelection = false
        initializeModel(modelName)
    }

    private fun initializeModel(modelName: String) {
        isInitialized = false
        viewModelScope.launch {
            Log.d("WhisperViewModel", "Initializing WhisperHelper with $modelName...")
            isInitialized = whisperHelper.initialize(modelName)
            Log.d("WhisperViewModel", "WhisperHelper initialized: $isInitialized")
        }
    }

    fun startRecording() {
        if (!isInitialized || state == RecordingState.Recording) return
        
        Log.d("WhisperViewModel", "Starting recording process...")
        transcriptionText = ""
        detectedIntent = ""
        seconds = 0
        state = RecordingState.Recording
        
        recordingJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                if (pcmFile.exists()) pcmFile.delete()
                
                val audioJob = launch {
                    audioRecorder.startRecording(pcmFile)
                }
                
                // Max recording duration set to 30 seconds
                while (isActive && state == RecordingState.Recording && seconds < 30) {
                    delay(1000)
                    seconds++
                }
                
                if (state == RecordingState.Recording) {
                    withContext(Dispatchers.Main) {
                        stopRecording()
                    }
                }
                audioJob.join()
            } catch (e: Exception) {
                Log.e("WhisperViewModel", "Error during recording", e)
                withContext(Dispatchers.Main) {
                    state = RecordingState.Idle
                    transcriptionText = "Errore registrazione: ${e.message}"
                }
            }
        }
    }

    fun stopRecording() {
        if (state != RecordingState.Recording) return
        Log.d("WhisperViewModel", "Stopping recording requested...")
        state = RecordingState.Transcribing
        
        viewModelScope.launch {
            try {
                audioRecorder.stopRecording()
                recordingJob?.join()
                recordingJob = null
                
                Log.d("WhisperViewModel", "Recording stopped. File exists: ${pcmFile.exists()}, Size: ${pcmFile.length()} bytes")
                
                if (!pcmFile.exists() || pcmFile.length() < 100) {
                    Log.e("WhisperViewModel", "Audio file too small or missing")
                    transcriptionText = "Errore: Registrazione troppo breve o fallita."
                    state = RecordingState.Finished
                    return@launch
                }

                // Switch to normalized FloatArray as recommended for the new engine
                val audioData = withContext(Dispatchers.IO) {
                    audioRecorder.getNormalizedAudioData(pcmFile)
                }
                
                if (audioData.isEmpty()) {
                    Log.e("WhisperViewModel", "Audio data extraction failed")
                    transcriptionText = "Errore: Impossibile leggere l'audio."
                    state = RecordingState.Finished
                    return@launch
                }

                Log.d("WhisperViewModel", "Starting transcription with ${audioData.size} samples...")
                
                val result = withContext(Dispatchers.Default) {
                    try {
                        withTimeout(60000) {
                            whisperHelper.transcribe(audioData)
                        }
                    } catch (e: TimeoutCancellationException) {
                        Log.e("WhisperViewModel", "Transcription timed out")
                        "Errore: Timeout elaborazione (troppo tempo)"
                    }
                }
                
                Log.d("WhisperViewModel", "Transcription result received: $result")
                transcriptionText = result
                detectedIntent = extractIntent(result)
                
            } catch (e: Exception) {
                Log.e("WhisperViewModel", "Exception in stopRecording/transcribe", e)
                transcriptionText = "Errore imprevisto: ${e.message}"
            } finally {
                state = RecordingState.Finished
            }
        }
    }

    private fun extractIntent(transcription: String): String {
        val text = transcription.lowercase()
        return when {
            listOf("chiama", "chiamata", "telefono", "emergenza", "contatto", "call").any { text.contains(it) } -> "PHONE_CALLS"
            listOf("apri", "chiudi", "vai", "scorri", "indietro", "open", "close").any { text.contains(it) } -> "APP_NAVIGATION"
            listOf("si", "no", "uno", "due", "stop", "yes", "cella", "muto").any { text.contains(it) } -> "GENERAL_WORDS"
            else -> "GENERAL_CHAT"
        }
    }

    override fun onCleared() {
        super.onCleared()
        whisperHelper.release()
    }
}
