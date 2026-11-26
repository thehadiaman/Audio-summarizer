package com.hadiaman.callsum.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class GeminiBaseUrl

/**
 * Thin REST client for the Gemini API: Files API (resumable upload) + generateContent.
 * The API key travels only in the `x-goog-api-key` header — never in URLs or logs.
 */
@Singleton
class GeminiClient @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
    @param:GeminiBaseUrl private val baseUrl: HttpUrl,
) {

    /** Uploads [file] with the two-step resumable protocol and returns its metadata. */
    suspend fun uploadFile(apiKey: String, file: File, mimeType: String, displayName: String): GeminiFile {
        val start = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("upload/v1beta/files").build())
            .header(API_KEY_HEADER, apiKey)
            .header("X-Goog-Upload-Protocol", "resumable")
            .header("X-Goog-Upload-Command", "start")
            .header("X-Goog-Upload-Header-Content-Length", file.length().toString())
            .header("X-Goog-Upload-Header-Content-Type", mimeType)
            .post(json.encodeToString(UploadStartRequest(UploadMetadata(displayName))).toRequestBody(JSON))
            .build()

        val uploadUrl = execute(start) { response ->
            response.header("x-goog-upload-url")
                ?: throw GeminiException.BadResponse("upload session URL missing")
        }

        val upload = Request.Builder()
            .url(uploadUrl)
            .header(API_KEY_HEADER, apiKey)
            .header("X-Goog-Upload-Offset", "0")
            .header("X-Goog-Upload-Command", "upload, finalize")
            .post(file.asRequestBody(mimeType.toMediaType()))
            .build()

        return execute(upload) { response -> decode<FileEnvelope>(response).file }
    }

    suspend fun getFile(apiKey: String, name: String): GeminiFile {
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("v1beta/$name").build())
            .header(API_KEY_HEADER, apiKey)
            .get()
            .build()
        return execute(request) { response -> decode<GeminiFile>(response) }
    }

    /** Best effort: uploaded audio is deleted as soon as it's no longer needed (it would expire in 48h anyway). */
    suspend fun deleteFile(apiKey: String, name: String) {
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("v1beta/$name").build())
            .header(API_KEY_HEADER, apiKey)
            .delete()
            .build()
        runCatching { execute(request) { } }
    }

    /** Cheap authenticated call used to check an API key when it's saved. */
    suspend fun verifyKey(apiKey: String) {
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("v1beta/models").addQueryParameter("pageSize", "1").build())
            .header(API_KEY_HEADER, apiKey)
            .get()
            .build()
        execute(request) { }
    }

    /** Audio files are usually ACTIVE immediately, but the API allows a PROCESSING phase. */
    suspend fun awaitActive(
        apiKey: String,
        file: GeminiFile,
        pollIntervalMs: Long = 2_000,
        timeoutMs: Long = 5 * 60_000,
    ): GeminiFile {
        var current = file
        var waited = 0L
        while (true) {
            when (current.state) {
                null, STATE_ACTIVE -> return current
                STATE_FAILED -> throw GeminiException.FileProcessing(current.error?.message ?: "processing failed")
            }
            if (waited >= timeoutMs) throw GeminiException.Server(504, "file still processing after ${timeoutMs / 1000}s")
            delay(pollIntervalMs)
            waited += pollIntervalMs
            current = getFile(apiKey, current.name)
        }
    }

    suspend fun generateContent(apiKey: String, model: String, body: GenerateContentRequest): GenerateContentResponse {
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("v1beta/models").addPathSegment("$model:generateContent").build())
            .header(API_KEY_HEADER, apiKey)
            .post(json.encodeToString(body).toRequestBody(JSON))
            .build()
        return execute(request) { response -> decode<GenerateContentResponse>(response) }
    }

    /**
     * Main-safe: reading and closing a response touches the socket (e.g. an HTTP/2 RST_STREAM on close),
     * so everything after the request is sent runs on the IO dispatcher, whoever the caller is.
     */
    private suspend fun <T> execute(request: Request, onSuccess: (Response) -> T): T = withContext(Dispatchers.IO) {
        val response = try {
            http.newCall(request).await()
        } catch (e: IOException) {
            throw GeminiException.Network(e)
        }
        response.use {
            if (!it.isSuccessful) throw errorFor(it.code, it.body.string())
            onSuccess(it)
        }
    }

    private inline fun <reified T> decode(response: Response): T {
        val text = response.body.string()
        return try {
            json.decodeFromString<T>(text)
        } catch (e: IllegalArgumentException) {
            throw GeminiException.BadResponse("could not parse ${T::class.simpleName}", e)
        }
    }

    private fun errorFor(code: Int, body: String): GeminiException {
        val error = runCatching { json.decodeFromString<ErrorEnvelope>(body).error }.getOrNull()
        val detail = error?.message?.takeIf { it.isNotBlank() } ?: "HTTP $code"
        val mentionsKey = detail.contains("API key", ignoreCase = true) || detail.contains("API_KEY")
        return when {
            code == 401 || (code in 400..403 && mentionsKey) -> GeminiException.InvalidApiKey(detail)
            code == 404 -> GeminiException.ModelNotFound(detail)
            code == 408 || code == 429 -> GeminiException.RateLimited(detail)
            code >= 500 -> GeminiException.Server(code, detail)
            else -> GeminiException.Request(code, detail)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/"
        const val STATE_ACTIVE = "ACTIVE"
        const val STATE_FAILED = "FAILED"
        private const val API_KEY_HEADER = "x-goog-api-key"
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** "https://…/v1beta/files/abc" → "files/abc". */
        fun fileNameFromUri(uri: String): String? = uri.substringAfter("/v1beta/", "").takeIf { it.startsWith("files/") }
    }
}

/** Suspends on an OkHttp call; cancelling the coroutine cancels the HTTP request. */
private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(
        object : Callback {
            override fun onResponse(call: Call, response: Response) = continuation.resume(response) { _, _, _ ->
                response.close()
            }

            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)
        },
    )
}
