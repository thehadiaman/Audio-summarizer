package com.hadiaman.callsum.debug

import android.accessibilityservice.AccessibilityService
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Step 0 feasibility probe (debug builds only).
 *
 * When a phone call starts, records [SECONDS] seconds from each candidate audio source, twice:
 *  - pass 1 (one buzz): stay silent, so anything captured is the other person;
 *  - pass 2 (two buzzes): talk, to confirm your own voice is captured;
 *  - three buzzes: done.
 * Each clip is saved as WAV under Android/data/com.hadiaman.callsum/files/probe/ and its loudness is logged
 * (logcat tag "CallSumProbe"), so we can tell which sources hear which side of the call.
 */
class CallAudioProbeService : AccessibilityService() {

    private val executor = Executors.newSingleThreadExecutor()

    @Volatile private var running = false
    private var audioManager: AudioManager? = null
    private var modeListener: AudioManager.OnModeChangedListener? = null

    override fun onServiceConnected() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Log.w(TAG, "Probe needs Android 12+")
            return
        }
        registerCallListener()
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerCallListener() {
        val am = getSystemService(AudioManager::class.java)
        audioManager = am
        val listener = AudioManager.OnModeChangedListener { mode ->
            Log.i(TAG, "audio mode -> $mode")
            if (mode == AudioManager.MODE_IN_CALL) startProbe(am)
        }
        modeListener = listener
        am.addOnModeChangedListener(mainExecutor, listener)
        Log.i(TAG, "Probe ready (mode=${am.mode}). Start a phone call.")
        if (am.mode == AudioManager.MODE_IN_CALL) startProbe(am)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun startProbe(am: AudioManager) {
        if (running) return
        running = true
        executor.execute {
            try {
                runProbe(am)
            } catch (e: Exception) {
                Log.e(TAG, "Probe crashed", e)
            } finally {
                running = false
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun runProbe(am: AudioManager) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = File(getExternalFilesDir(null), "probe/$stamp").apply { mkdirs() }
        Log.i(TAG, "=== PROBE START $stamp → ${dir.path}")
        for (pass in 1..2) {
            buzz(pass)
            Log.i(TAG, "--- pass $pass: ${if (pass == 1) "stay SILENT" else "TALK"}")
            for ((name, source) in SOURCES) {
                if (am.mode != AudioManager.MODE_IN_CALL) {
                    Log.i(TAG, "=== PROBE STOPPED: call ended")
                    return
                }
                val result = probe(source, File(dir, "pass${pass}_$name.wav"))
                Log.i(TAG, "pass=$pass source=$name $result")
            }
        }
        buzz(3)
        Log.i(TAG, "=== PROBE DONE")
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun probe(source: Int, out: File): String {
        val minBuffer = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = try {
            @Suppress("MissingPermission") // granted via adb for this debug probe
            AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuffer * 4)
        } catch (e: Exception) {
            return "CREATE FAILED ${e.javaClass.simpleName}: ${e.message}"
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return "NOT INITIALIZED (blocked)"
        }
        return try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) return "START FAILED"
            val samples = ShortArray(RATE * SECONDS)
            val chunk = ShortArray(RATE / 10)
            var read = 0
            var silencedSeen = false
            while (read < samples.size) {
                val n = record.read(chunk, 0, minOf(chunk.size, samples.size - read))
                if (n <= 0) break
                chunk.copyInto(samples, read, 0, n)
                read += n
                if (record.activeRecordingConfiguration?.isClientSilenced == true) silencedSeen = true
            }
            writeWav(out, samples, read)
            val perSecond = (0 until read / RATE).map { s -> rmsDb(samples, s * RATE, RATE) }
            val peak = (0 until read).maxOfOrNull { abs(samples[it].toInt()) } ?: 0
            "silenced=$silencedSeen rmsDb=${perSecond.joinToString(",") { "%.0f".format(Locale.US, it) }} peak=$peak"
        } catch (e: Exception) {
            "READ FAILED ${e.javaClass.simpleName}: ${e.message}"
        } finally {
            runCatching { record.stop() }
            record.release()
        }
    }

    private fun rmsDb(samples: ShortArray, from: Int, count: Int): Double {
        var sum = 0.0
        for (i in from until from + count) sum += samples[i].toDouble() * samples[i]
        val rms = sqrt(sum / count)
        return if (rms < 1) -96.0 else 20 * log10(rms / 32768.0)
    }

    private fun writeWav(file: File, samples: ShortArray, count: Int) {
        val dataBytes = count * 2
        RandomAccessFile(file, "rw").use { out ->
            fun intLe(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun shortLe(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            out.setLength(0)
            out.writeBytes("RIFF"); intLe(36 + dataBytes); out.writeBytes("WAVE")
            out.writeBytes("fmt "); intLe(16); shortLe(1); shortLe(1); intLe(RATE); intLe(RATE * 2); shortLe(2); shortLe(16)
            out.writeBytes("data"); intLe(dataBytes)
            val bytes = ByteArray(dataBytes)
            for (i in 0 until count) {
                bytes[2 * i] = samples[i].toByte()
                bytes[2 * i + 1] = (samples[i].toInt() shr 8).toByte()
            }
            out.write(bytes)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun buzz(times: Int) {
        val vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
        val pattern = LongArray(times * 2) { if (it % 2 == 0) 250L else 300L }
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0) + pattern, -1))
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            modeListener?.let { audioManager?.removeOnModeChangedListener(it) }
        }
        executor.shutdownNow()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "CallSumProbe"
        const val RATE = 16_000
        const val SECONDS = 4

        /** VOICE_* sources need CAPTURE_AUDIO_OUTPUT and are expected to be blocked; the rest are mic paths. */
        val SOURCES = listOf(
            "VOICE_CALL" to MediaRecorder.AudioSource.VOICE_CALL,
            "VOICE_DOWNLINK" to MediaRecorder.AudioSource.VOICE_DOWNLINK,
            "VOICE_UPLINK" to MediaRecorder.AudioSource.VOICE_UPLINK,
            "MIC" to MediaRecorder.AudioSource.MIC,
            "VOICE_RECOGNITION" to MediaRecorder.AudioSource.VOICE_RECOGNITION,
            "UNPROCESSED" to MediaRecorder.AudioSource.UNPROCESSED,
            "VOICE_COMMUNICATION" to MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            "CAMCORDER" to MediaRecorder.AudioSource.CAMCORDER,
        )
    }
}
