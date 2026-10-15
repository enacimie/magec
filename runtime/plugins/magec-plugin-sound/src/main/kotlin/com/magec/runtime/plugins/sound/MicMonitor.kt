package com.magec.runtime.plugins.sound

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Microphone capture loop: reads PCM16 chunks, analyzes levels and reports
 * them through [onLevel]. Runs on the caller's thread (the plugin launches
 * it on IO); [stop] ends the loop and releases the recorder. Idempotent.
 */
class MicMonitor(
    private val onLevel: (SoundLevel.Level) -> Unit,
) {
    private val running = AtomicBoolean(false)

    @Volatile
    private var record: AudioRecord? = null

    fun isMonitoring(): Boolean = running.get() && record != null

    /**
     * Captures until [stop] (or cancellation), emitting at most every
     * [intervalMs]. Returns failure when the device cannot open the mic
     * (permission denied, another app holding it, no hardware).
     */
    suspend fun run(intervalMs: Long): Result<Unit> {
        if (!running.compareAndSet(false, true)) return Result.success(Unit)
        return try {
            val minBuffer = AudioRecord.getMinBufferSize(
                SoundLevel.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            require(minBuffer > 0) { "this device cannot capture PCM at ${SoundLevel.SAMPLE_RATE} Hz" }
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SoundLevel.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2,
            )
            check(recorder.state == AudioRecord.STATE_INITIALIZED) {
                "microphone unavailable (in use by another app?)"
            }
            record = recorder
            try {
                recorder.startRecording()
                val chunk = ShortArray(minBuffer)
                var lastEmit = 0L
                while (running.get() && currentCoroutineContext().isActive) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read < 0) break
                    if (read == 0) continue
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= intervalMs) {
                        lastEmit = now
                        onLevel(SoundLevel.analyze(chunk, read))
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                record = null
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        } finally {
            running.set(false)
        }
    }

    /** Ends capture (the loop exits and releases the recorder). */
    fun stop() {
        running.set(false)
    }
}
