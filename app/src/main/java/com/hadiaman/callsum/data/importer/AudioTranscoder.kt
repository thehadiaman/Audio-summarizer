package com.hadiaman.callsum.data.importer

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import javax.inject.Inject

/**
 * Re-encodes audio the device can decode (e.g. AMR-NB/WB or 3GP call recordings, which Gemini doesn't
 * accept) into AAC-LC in an M4A container, using only the platform MediaCodec APIs.
 */
class AudioTranscoder @Inject constructor() {

    fun toM4a(input: File, output: File) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(input.path)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IOException("No audio track in ${input.name}")
            extractor.selectTrack(track)
            val inputFormat = extractor.getTrackFormat(track)
            decoder = MediaCodec.createDecoderByType(inputFormat.getString(MediaFormat.KEY_MIME)!!).apply {
                configure(inputFormat, null, null, 0)
                start()
            }
            muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            encoder = transcode(extractor, decoder, muxer)
            muxer.stop()
        } catch (e: Exception) {
            output.delete()
            throw IOException("Couldn't convert ${input.name}: ${e.message}", e)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    /** Pumps extractor → decoder → PCM → encoder → muxer until the encoder signals end of stream. */
    private fun transcode(extractor: MediaExtractor, decoder: MediaCodec, muxer: MediaMuxer): MediaCodec? {
        val info = MediaCodec.BufferInfo()
        var encoder: MediaCodec? = null
        var sampleRate = 0
        var channels = 0
        var muxerTrack = -1
        var extractorDone = false
        var decoderDone = false
        var encoderInputDone = false
        var framesQueued = 0L
        var pending: ByteBuffer? = null // decoded PCM not yet handed to the encoder
        var idleLoops = 0

        while (true) {
            if (idleLoops++ > MAX_IDLE_LOOPS) throw IOException("codec stalled")
            // 1. Compressed samples → decoder.
            if (!extractorDone) {
                val index = decoder.dequeueInputBuffer(TIMEOUT_US)
                if (index >= 0) {
                    val buffer = decoder.getInputBuffer(index)!!
                    val size = extractor.readSampleData(buffer, 0)
                    idleLoops = 0
                    if (size < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        extractorDone = true
                    } else {
                        decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            // 2. Decoder output → pending PCM. The encoder is created once the real PCM format is known.
            if (!decoderDone && pending == null) {
                val index = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && encoder == null) {
                    val format = decoder.outputFormat
                    sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoder = createEncoder(sampleRate, channels)
                } else if (index >= 0) {
                    idleLoops = 0
                    if (info.size > 0) {
                        val out = decoder.getOutputBuffer(index)!!
                        out.position(info.offset).limit(info.offset + info.size)
                        pending = ByteBuffer.allocate(info.size).put(out).flip() as ByteBuffer
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) decoderDone = true
                    decoder.releaseOutputBuffer(index, false)
                }
            }

            // Some decoders never send INFO_OUTPUT_FORMAT_CHANGED; fall back to the input format.
            if (encoder == null && (pending != null || decoderDone)) {
                val format = decoder.outputFormat
                sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                encoder = createEncoder(sampleRate, channels)
            }
            val enc = encoder ?: continue

            // 3. Pending PCM → encoder (split across input buffers if needed), then end-of-stream.
            if (!encoderInputDone && (pending != null || decoderDone)) {
                val index = enc.dequeueInputBuffer(TIMEOUT_US)
                if (index >= 0) {
                    idleLoops = 0
                    val buffer = enc.getInputBuffer(index)!!
                    val pcm = pending
                    val ptsUs = framesQueued * 1_000_000L / sampleRate
                    if (pcm != null) {
                        val chunk = minOf(buffer.remaining(), pcm.remaining())
                        val slice = pcm.duplicate().apply { limit(position() + chunk) }
                        buffer.put(slice)
                        pcm.position(pcm.position() + chunk)
                        framesQueued += chunk / (BYTES_PER_SAMPLE * channels)
                        enc.queueInputBuffer(index, 0, chunk, ptsUs, 0)
                        if (!pcm.hasRemaining()) pending = null
                    } else {
                        enc.queueInputBuffer(index, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        encoderInputDone = true
                    }
                }
            }

            // 4. Encoded AAC → muxer.
            val outIndex = enc.dequeueOutputBuffer(info, TIMEOUT_US)
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    muxerTrack = muxer.addTrack(enc.outputFormat)
                    muxer.start()
                }
                outIndex >= 0 -> {
                    idleLoops = 0
                    val isConfig = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (!isConfig && info.size > 0 && muxerTrack >= 0) {
                        muxer.writeSampleData(muxerTrack, enc.getOutputBuffer(outIndex)!!, info)
                    }
                    enc.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return enc
                }
            }
        }
    }

    private fun createEncoder(sampleRate: Int, channels: Int): MediaCodec {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (sampleRate <= 16_000) 32_000 else 64_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        }
        return MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
        const val BYTES_PER_SAMPLE = 2 // decoders output 16-bit PCM by default

        /** ~10s without any buffer moving (each idle loop waits up to TIMEOUT_US per codec). */
        const val MAX_IDLE_LOOPS = 500
    }
}
