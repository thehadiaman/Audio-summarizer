package com.hadiaman.callsum.data.remote

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GeminiClientTest {

    @get:Rule val tmp = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var client: GeminiClient

    @Before
    fun setUp() {
        server.start()
        client = GeminiClient(OkHttpClient(), testJson, server.url("/"))
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `upload follows the two-step resumable protocol`() = runTest {
        val audio = tmp.newFile("call.m4a").apply { writeBytes(ByteArray(2048) { it.toByte() }) }
        server.enqueue(MockResponse.Builder().addHeader("x-goog-upload-url", server.url("/session?upload_id=xyz")).build())
        server.enqueue(
            jsonResponse(
                200,
                """{"file":{"name":"files/abc","uri":"https://example/v1beta/files/abc","mimeType":"audio/m4a",
                    "state":"ACTIVE","expirationTime":"2026-11-28T10:00:00.123456Z"}}""",
            ),
        )

        val file = client.uploadFile("SECRET", audio, "audio/m4a", "call.m4a")

        assertThat(file.name).isEqualTo("files/abc")
        assertThat(file.state).isEqualTo("ACTIVE")

        val start = server.takeRequest()
        assertThat(start.url.encodedPath).isEqualTo("/upload/v1beta/files")
        assertThat(start.headers["X-Goog-Upload-Protocol"]).isEqualTo("resumable")
        assertThat(start.headers["X-Goog-Upload-Command"]).isEqualTo("start")
        assertThat(start.headers["X-Goog-Upload-Header-Content-Length"]).isEqualTo("2048")
        assertThat(start.headers["X-Goog-Upload-Header-Content-Type"]).isEqualTo("audio/m4a")
        assertThat(start.body?.utf8()).contains("\"displayName\":\"call.m4a\"")

        val bytes = server.takeRequest()
        assertThat(bytes.url.queryParameter("upload_id")).isEqualTo("xyz")
        assertThat(bytes.headers["X-Goog-Upload-Command"]).isEqualTo("upload, finalize")
        assertThat(bytes.headers["X-Goog-Upload-Offset"]).isEqualTo("0")
        assertThat(bytes.bodySize).isEqualTo(2048)
    }

    @Test
    fun `api key goes in a header and never in the url`() = runTest {
        server.enqueue(jsonResponse(200, """{"name":"files/abc","state":"ACTIVE"}"""))

        client.getFile("SECRET", "files/abc")

        val request = server.takeRequest()
        assertThat(request.headers["x-goog-api-key"]).isEqualTo("SECRET")
        assertThat(request.url.toString()).doesNotContain("SECRET")
        assertThat(request.url.encodedPath).isEqualTo("/v1beta/files/abc")
    }

    @Test
    fun `invalid api key is reported as non-retryable`() = runTest {
        server.enqueue(apiError(400, "API key not valid. Please pass a valid API key.", "INVALID_ARGUMENT"))

        val error = runCatching { client.getFile("bad", "files/abc") }.exceptionOrNull()

        assertThat(error).isInstanceOf(GeminiException.InvalidApiKey::class.java)
        assertThat((error as GeminiException).retryable).isFalse()
    }

    @Test
    fun `rate limits and server errors are retryable`() = runTest {
        server.enqueue(apiError(429, "Resource has been exhausted", "RESOURCE_EXHAUSTED"))
        server.enqueue(apiError(503, "The model is overloaded", "UNAVAILABLE"))

        val rateLimited = runCatching { client.getFile("k", "files/a") }.exceptionOrNull() as GeminiException
        val overloaded = runCatching { client.getFile("k", "files/a") }.exceptionOrNull() as GeminiException

        assertThat(rateLimited).isInstanceOf(GeminiException.RateLimited::class.java)
        assertThat(overloaded).isInstanceOf(GeminiException.Server::class.java)
        assertThat(rateLimited.retryable).isTrue()
        assertThat(overloaded.retryable).isTrue()
    }

    @Test
    fun `unknown model is reported clearly`() = runTest {
        server.enqueue(apiError(404, "models/gemini-9 is not found", "NOT_FOUND"))

        val error = runCatching {
            client.generateContent("k", "gemini-9", CallPrompt.buildRequest("uri", "audio/m4a", "English"))
        }.exceptionOrNull()

        assertThat(error).isInstanceOf(GeminiException.ModelNotFound::class.java)
    }

    @Test
    fun `awaitActive polls while the file is processing`() = runTest {
        server.enqueue(jsonResponse(200, """{"name":"files/abc","state":"PROCESSING"}"""))
        server.enqueue(jsonResponse(200, """{"name":"files/abc","state":"ACTIVE","uri":"u"}"""))

        val file = client.awaitActive("k", GeminiFile(name = "files/abc", state = "PROCESSING"), pollIntervalMs = 1)

        assertThat(file.state).isEqualTo("ACTIVE")
        assertThat(server.requestCount).isEqualTo(2)
    }

    @Test
    fun `awaitActive surfaces failed processing`() = runTest {
        val failed = GeminiFile(name = "files/abc", state = "FAILED", error = ApiStatus(3, "unsupported codec"))

        val error = runCatching { client.awaitActive("k", failed) }.exceptionOrNull()

        assertThat(error).isInstanceOf(GeminiException.FileProcessing::class.java)
        assertThat(error).hasMessageThat().contains("unsupported codec")
    }

    @Test
    fun `verifyKey makes a cheap authenticated request`() = runTest {
        server.enqueue(jsonResponse(200, """{"models":[]}"""))

        client.verifyKey("SECRET")

        val request = server.takeRequest()
        assertThat(request.url.encodedPath).isEqualTo("/v1beta/models")
        assertThat(request.url.queryParameter("pageSize")).isEqualTo("1")
        assertThat(request.headers["x-goog-api-key"]).isEqualTo("SECRET")
    }

    @Test
    fun `file name is derived from its uri`() {
        assertThat(GeminiClient.fileNameFromUri("https://generativelanguage.googleapis.com/v1beta/files/abc-1"))
            .isEqualTo("files/abc-1")
        assertThat(GeminiClient.fileNameFromUri("https://example.com/other")).isNull()
    }
}
