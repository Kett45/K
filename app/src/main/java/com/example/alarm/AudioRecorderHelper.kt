package com.example.alarm

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class AudioRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var outputFile: File? = null

    fun startRecording(): String? {
        stopRecording()
        stopPlaying()
        return try {
            val dir = File(context.filesDir, "alarm_recordings").apply { if (!exists()) mkdirs() }
            val file = File(dir, "alarm_rec_${System.currentTimeMillis()}.m4a")
            outputFile = file

            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            file.absolutePath
        } catch (_: Exception) {
            releaseRecorder()
            null
        }
    }

    fun stopRecording(): String? {
        val path = outputFile?.absolutePath
        return try {
            recorder?.stop()
            releaseRecorder()
            path
        } catch (_: Exception) {
            releaseRecorder()
            null
        }
    }

    fun startPlaying(filePath: String, onComplete: () -> Unit): Boolean {
        stopPlaying()
        return try {
            val file = File(filePath)
            if (!file.exists()) return false
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlaying()
                    onComplete()
                }
                start()
            }
            player = mp
            true
        } catch (_: Exception) {
            stopPlaying()
            false
        }
    }

    fun stopPlaying() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }

    private fun releaseRecorder() {
        runCatching { recorder?.release() }
        recorder = null
    }

    fun releaseAll() {
        stopPlaying()
        releaseRecorder()
    }
}
