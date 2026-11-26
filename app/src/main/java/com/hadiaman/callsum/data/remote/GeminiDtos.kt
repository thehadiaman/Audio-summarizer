package com.hadiaman.callsum.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// Minimal subset of the Gemini REST API (v1beta) used by CallSum.

@Serializable
data class GenerateContentRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null,
)

@Serializable
data class Content(
    val role: String? = null,
    val parts: List<Part> = emptyList(),
)

@Serializable
data class Part(
    val text: String? = null,
    val fileData: FileData? = null,
    /** True for "thinking" parts, which are not part of the answer. */
    val thought: Boolean? = null,
)

@Serializable
data class FileData(
    val mimeType: String,
    val fileUri: String,
)

@Serializable
data class GenerationConfig(
    val responseMimeType: String,
    val responseJsonSchema: JsonElement,
)

@Serializable
data class GenerateContentResponse(
    val candidates: List<Candidate> = emptyList(),
    val promptFeedback: PromptFeedback? = null,
    val modelVersion: String? = null,
)

@Serializable
data class Candidate(
    val content: Content? = null,
    val finishReason: String? = null,
)

@Serializable
data class PromptFeedback(
    val blockReason: String? = null,
)

@Serializable
data class FileEnvelope(val file: GeminiFile)

@Serializable
data class UploadStartRequest(val file: UploadMetadata)

@Serializable
data class UploadMetadata(val displayName: String)

@Serializable
data class GeminiFile(
    /** Resource name, e.g. "files/abc-123". */
    val name: String,
    val uri: String? = null,
    val mimeType: String? = null,
    val state: String? = null,
    /** RFC 3339 timestamp; uploaded files are deleted after ~48h. */
    val expirationTime: String? = null,
    val error: ApiStatus? = null,
)

@Serializable
data class ApiStatus(
    val code: Int = 0,
    val message: String = "",
)

@Serializable
data class ErrorEnvelope(val error: ErrorBody)

@Serializable
data class ErrorBody(
    val code: Int = 0,
    val message: String = "",
    val status: String? = null,
)
