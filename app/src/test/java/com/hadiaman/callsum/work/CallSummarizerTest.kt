package com.hadiaman.callsum.work

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.hadiaman.callsum.data.remote.GeminiCallAnalyzer
import com.hadiaman.callsum.data.remote.GeminiClient
import com.hadiaman.callsum.data.remote.GeminiException
import com.hadiaman.callsum.data.remote.geminiAnswer
import com.hadiaman.callsum.data.remote.jsonResponse
import com.hadiaman.callsum.data.remote.testJson
import com.hadiaman.callsum.data.repository.NewCall
import com.hadiaman.callsum.data.repository.RemoteFile
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.fakes.FakeCallRepository
import com.hadiaman.callsum.fakes.FakeSecretCipher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CallSummarizerTest {

    @get:Rule val tmp = TemporaryFolder()

    private val server = MockWebServer()
    private val clock = Clock.fixed(Instant.parse("2026-11-26T08:00:00Z"), ZoneOffset.UTC)
    private val calls = FakeCallRepository()
    private lateinit var settings: SettingsRepository
    private lateinit var summarizer: CallSummarizer
    private lateinit var audio: File

    @Before
    fun setUp() {
        server.start()
        val gemini = GeminiClient(OkHttpClient(), testJson, server.url("/"))
        val dataStore = PreferenceDataStoreFactory.create { File(tmp.root, "settings.preferences_pb") }
        settings = SettingsRepository(dataStore, FakeSecretCipher())
        summarizer = CallSummarizer(calls, settings, gemini, GeminiCallAnalyzer(gemini, testJson, clock), clock)
        audio = tmp.newFile("call.m4a").apply { writeBytes(ByteArray(512)) }
    }

    @After
    fun tearDown() = server.close()

    private suspend fun addCall(): Long = calls.addCall(
        NewCall("Call with garage", null, "hash-1", audio.path, "audio/mp4", audio.length(), 60_000, null, CallStatus.QUEUED),
    ).id

    private fun enqueueUpload(name: String = "files/abc") {
        server.enqueue(MockResponse.Builder().addHeader("x-goog-upload-url", server.url("/session")).build())
        server.enqueue(
            jsonResponse(
                200,
                """{"file":{"name":"$name","uri":"https://g/v1beta/$name","state":"ACTIVE",
                    "expirationTime":"2026-11-28T08:00:00Z"}}""",
            ),
        )
    }

    @Test
    fun `uploads, summarises, saves and then deletes the uploaded audio`() = runTest {
        settings.setApiKey("KEY")
        val id = addCall()
        enqueueUpload()
        server.enqueue(geminiAnswer("""{"title":"Garage booking","overview":"Booked.","sentiment":"positive"}"""))
        server.enqueue(jsonResponse(200, "{}")) // DELETE files/abc

        summarizer.summarize(id)

        val call = calls.calls.getValue(id)
        assertThat(call.status).isEqualTo(CallStatus.DONE)
        assertThat(call.summary?.title).isEqualTo("Garage booking")
        assertThat(calls.statusHistory)
            .containsExactly(CallStatus.UPLOADING, CallStatus.ANALYZING, CallStatus.DONE).inOrder()
        assertThat(calls.remoteFiles).isEmpty()

        val paths = List(server.requestCount) { server.takeRequest().let { "${it.method} ${it.url.encodedPath}" } }
        assertThat(paths).containsExactly(
            "POST /upload/v1beta/files",
            "POST /session",
            "POST /v1beta/models/gemini-3.8-flash:generateContent",
            "DELETE /v1beta/files/abc",
        ).inOrder()
    }

    @Test
    fun `a still-valid upload from a failed attempt is reused`() = runTest {
        settings.setApiKey("KEY")
        val id = addCall()
        calls.setRemoteFile(id, RemoteFile("https://g/v1beta/files/old", clock.millis() + 10 * 3_600_000))
        server.enqueue(geminiAnswer("""{"title":"Reused"}"""))
        server.enqueue(jsonResponse(200, "{}"))

        summarizer.summarize(id)

        assertThat(server.takeRequest().url.encodedPath).endsWith(":generateContent")
        assertThat(calls.calls.getValue(id).summary?.title).isEqualTo("Reused")
    }

    @Test
    fun `re-uploads once when a reused upload has disappeared`() = runTest {
        settings.setApiKey("KEY")
        val id = addCall()
        calls.setRemoteFile(id, RemoteFile("https://g/v1beta/files/gone", clock.millis() + 10 * 3_600_000))
        server.enqueue(jsonResponse(403, """{"error":{"code":403,"message":"File files/gone not found"}}"""))
        enqueueUpload("files/new")
        server.enqueue(geminiAnswer("""{"title":"Fresh upload"}"""))
        server.enqueue(jsonResponse(200, "{}"))

        summarizer.summarize(id)

        assertThat(calls.calls.getValue(id).summary?.title).isEqualTo("Fresh upload")
        assertThat(server.requestCount).isEqualTo(5)
    }

    @Test
    fun `missing api key fails before any network call`() = runTest {
        val id = addCall()

        val error = runCatching { summarizer.summarize(id) }.exceptionOrNull()

        assertThat(error).isInstanceOf(GeminiException.MissingApiKey::class.java)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun `missing audio file is a permanent recording error`() = runTest {
        settings.setApiKey("KEY")
        val id = addCall()
        audio.delete()

        val error = runCatching { summarizer.summarize(id) }.exceptionOrNull()

        assertThat(error).isInstanceOf(RecordingException::class.java)
    }
}
