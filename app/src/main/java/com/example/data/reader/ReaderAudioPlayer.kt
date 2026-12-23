package com.example.data.reader

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Lightweight local MediaPlayer controller for imported temporary audio files.
 * Guarantees MediaPlayer.reset() before release() and deletes temp files when discarded.
 */
class ReaderAudioPlayer {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var tempFile: File? = null
    private var isPrepared = false

    fun load(
        file: File,
        onPrepared: (durationMs: Long) -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit,
    ) {
        release(deleteFile = true)
        tempFile = file
        isPrepared = false

        mainHandler.post {
            val mp = MediaPlayer()
            player = mp
            val ok = runCatching {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                mp.setDataSource(file.absolutePath)
                mp.setOnPreparedListener { readyMp ->
                    if (player !== readyMp) return@setOnPreparedListener
                    isPrepared = true
                    val duration = runCatching { readyMp.duration.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
                    onPrepared(duration)
                }
                mp.setOnCompletionListener { doneMp ->
                    if (player !== doneMp) return@setOnCompletionListener
                    onCompletion()
                }
                mp.setOnErrorListener { errMp, _, _ ->
                    if (player === errMp) {
                        isPrepared = false
                        onError("Não foi possível reproduzir este arquivo de áudio.")
                    }
                    true
                }
                mp.prepareAsync()
            }
            if (ok.isFailure) {
                release(deleteFile = false)
                onError("Formato de áudio não suportado pelo reprodutor do dispositivo.")
            }
        }
    }

    fun play(): Boolean {
        val mp = player ?: return false
        if (!isPrepared) return false
        return runCatching {
            if (!mp.isPlaying) mp.start()
            true
        }.getOrDefault(false)
    }

    fun pause(): Boolean {
        val mp = player ?: return false
        if (!isPrepared) return false
        return runCatching {
            if (mp.isPlaying) mp.pause()
            true
        }.getOrDefault(false)
    }

    fun seekTo(positionMs: Long) {
        val mp = player ?: return
        if (!isPrepared) return
        runCatching {
            mp.seekTo(positionMs.coerceAtLeast(0L).toInt())
        }
    }

    fun currentPositionMs(): Long {
        val mp = player ?: return 0L
        if (!isPrepared) return 0L
        return runCatching { mp.currentPosition.toLong().coerceAtLeast(0L) }.getOrDefault(0L)
    }

    fun isPlaying(): Boolean {
        val mp = player ?: return false
        if (!isPrepared) return false
        return runCatching { mp.isPlaying }.getOrDefault(false)
    }

    fun release(deleteFile: Boolean = true) {
        val oldPlayer = player
        val oldFile = tempFile
        player = null
        isPrepared = false
        if (deleteFile) tempFile = null
        if (oldPlayer != null) {
            runCatching { oldPlayer.setOnPreparedListener(null) }
            runCatching { oldPlayer.setOnCompletionListener(null) }
            runCatching { oldPlayer.setOnErrorListener(null) }
            runCatching {
                if (oldPlayer.isPlaying) oldPlayer.stop()
            }
            runCatching { oldPlayer.reset() }
            runCatching { oldPlayer.release() }
        }
        if (deleteFile && oldFile != null) {
            runCatching { oldFile.delete() }
        }
    }
}
