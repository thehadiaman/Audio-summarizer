package com.hadiaman.callsum.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hadiaman.callsum.data.repository.AddCallResult
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.repository.NewCall
import com.hadiaman.callsum.data.settings.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile

/**
 * Seeds sample calls so the UI can be explored (and screenshotted) without an API key.
 * Re-running is safe: samples are de-duplicated by their content hash.
 *
 * adb shell am broadcast -n com.hadiaman.callsum/.debug.DemoDataReceiver [--ez placeholder_key true]
 */
class DemoDataReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun calls(): CallRepository
        fun settings(): SettingsRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val deps = EntryPointAccessors.fromApplication(context, Dependencies::class.java)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // --ez placeholder_key true: hides the "add your key" banner for screenshots. Never replaces a real key.
                if (intent.getBooleanExtra("placeholder_key", false) && !deps.settings().current().hasApiKey) {
                    deps.settings().setApiKey("placeholder-not-a-real-key")
                }
                val added = seed(context, deps.calls())
                Log.i(TAG, "Seeded $added demo calls")
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun seed(context: Context, calls: CallRepository): Int {
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        var added = 0
        DemoData.samples(System.currentTimeMillis()).forEach { sample ->
            val audio = File(dir, "${sample.key}.wav")
            if (!audio.exists()) writeSilentWav(audio, sample.durationMs)
            val result = calls.addCall(
                NewCall(
                    displayName = sample.displayName,
                    sourceUri = null,
                    contentHash = sample.key,
                    localPath = audio.path,
                    mimeType = "audio/wav",
                    sizeBytes = audio.length(),
                    durationMs = sample.durationMs,
                    recordedAt = sample.recordedAt,
                    status = sample.status,
                ),
            )
            if (result is AddCallResult.Added) {
                sample.summary?.let { calls.saveSummary(result.id, it) }
                calls.setStatus(result.id, sample.status)
                added++
            }
        }
        return added
    }

    /** 8 kHz, 16-bit mono silence — enough for the player to show a real duration. */
    private fun writeSilentWav(file: File, durationMs: Long) {
        val sampleRate = 8_000
        val dataBytes = (sampleRate * durationMs / 1000 * 2).toInt()
        RandomAccessFile(file, "rw").use { out ->
            fun intLe(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun shortLe(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            out.writeBytes("RIFF"); intLe(36 + dataBytes); out.writeBytes("WAVE")
            out.writeBytes("fmt "); intLe(16); shortLe(1); shortLe(1); intLe(sampleRate); intLe(sampleRate * 2)
            shortLe(2); shortLe(16)
            out.writeBytes("data"); intLe(dataBytes)
            out.setLength(44L + dataBytes)
        }
    }

    private companion object {
        const val TAG = "CallSumDemo"
    }
}
