package com.example.vera

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WhisperLib {
    init {
        System.loadLibrary("whisper-native")
    }

    external fun initContext(modelPath: String): Long
    external fun fullTranscribe(contextPtr: Long, audioData: FloatArray): String
    external fun freeContext(contextPtr: Long)
    external fun getSystemInfo(): String
}

class WhisperEngine(private val context: Context) {
    private var contextPtr: Long = 0L

    companion object {
        private const val TAG = "WhisperEngine"
    }

    suspend fun initialize(modelName: String = "ggml-model-q8_0.bin"): Boolean = withContext(Dispatchers.IO) {
        val modelFile = File(context.filesDir, modelName)
        if (!modelFile.exists()) {
            copyAssetsToStorage(modelName, modelFile)
        }
        
        contextPtr = WhisperLib.initContext(modelFile.absolutePath)
        Log.d(TAG, "Initialized Whisper context: $contextPtr")
        contextPtr != 0L
    }

    private fun copyAssetsToStorage(assetName: String, outFile: File) {
        context.assets.open(assetName).use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
    }

    suspend fun transcribe(samples: FloatArray): String = withContext(Dispatchers.Default) {
        if (contextPtr == 0L) return@withContext "Error: Context not initialized"
        WhisperLib.fullTranscribe(contextPtr, samples)
    }

    fun release() {
        if (contextPtr != 0L) {
            WhisperLib.freeContext(contextPtr)
            contextPtr = 0L
        }
    }
}
