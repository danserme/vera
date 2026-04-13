package com.example.vera

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioRecorder {
    private var audioRecord: AudioRecord? = null
    private var isRecording = false

    companion object {
        const val SAMPLE_RATE = 16000
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private const val TAG = "AudioRecorder"
    }

    @SuppressLint("MissingPermission")
    suspend fun startRecording(outputFile: File) = withContext(Dispatchers.IO) {
        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        if (bufferSize <= 0) return@withContext

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord?.release()
                audioRecord = null
                return@withContext
            }

            val buffer = ShortArray(bufferSize / 2)
            isRecording = true
            audioRecord?.startRecording()

            FileOutputStream(outputFile).use { fos ->
                while (isRecording) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (read > 0) {
                        val byteBuffer = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) byteBuffer.putShort(buffer[i])
                        fos.write(byteBuffer.array())
                    } else if (read < 0) break
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Recording error", e)
        } finally {
            stopRecording()
        }
    }

    fun stopRecording() {
        isRecording = false
        audioRecord?.apply {
            try {
                if (state == AudioRecord.STATE_INITIALIZED && recordingState == AudioRecord.RECORDSTATE_RECORDING) stop()
            } finally {
                release()
            }
        }
        audioRecord = null
    }

    /**
     * Converts 16-bit PCM ShortArray to normalized FloatArray [-1.0, 1.0]
     */
    fun getNormalizedAudioData(pcmFile: File): FloatArray {
        if (!pcmFile.exists()) return floatArrayOf()
        return try {
            val bytes = pcmFile.readBytes()
            val shortBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val floats = FloatArray(shortBuffer.capacity())
            for (i in 0 until floats.size) {
                floats[i] = shortBuffer.get(i).toFloat() / 32768.0f
            }
            floats
        } catch (e: Exception) {
            floatArrayOf()
        }
    }
}
