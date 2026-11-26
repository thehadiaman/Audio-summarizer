package com.hadiaman.callsum.data.remote

/**
 * Every failure talking to Gemini, with a message fit to show the user and whether
 * retrying later could succeed (drives WorkManager's retry/backoff).
 */
sealed class GeminiException(
    message: String,
    val retryable: Boolean,
    cause: Throwable? = null,
) : Exception(message, cause) {

    class MissingApiKey : GeminiException("Add your Gemini API key in Settings.", retryable = false)

    class InvalidApiKey(detail: String) :
        GeminiException("Gemini rejected the API key. Check it in Settings. ($detail)", retryable = false)

    class ModelNotFound(detail: String) :
        GeminiException("Model not available. Pick another model in Settings. ($detail)", retryable = false)

    class RateLimited(detail: String) :
        GeminiException("Gemini rate limit reached; will retry automatically. ($detail)", retryable = true)

    class Server(code: Int, detail: String) :
        GeminiException("Gemini server error $code; will retry automatically. ($detail)", retryable = true)

    class Request(code: Int, detail: String) :
        GeminiException("Gemini refused the request ($code): $detail", retryable = false)

    class Network(cause: Throwable) :
        GeminiException("Network problem: ${cause.message ?: cause::class.simpleName}", retryable = true, cause)

    class FileProcessing(detail: String) :
        GeminiException("Gemini couldn't process this audio: $detail", retryable = false)

    class Blocked(reason: String) :
        GeminiException("Gemini declined to analyse this recording ($reason).", retryable = false)

    class Truncated :
        GeminiException(
            "The call is too long for one response. Try a shorter recording or a model with a larger output limit.",
            retryable = false,
        )

    class BadResponse(detail: String, cause: Throwable? = null) :
        GeminiException("Gemini returned an unexpected response: $detail", retryable = true, cause)
}
