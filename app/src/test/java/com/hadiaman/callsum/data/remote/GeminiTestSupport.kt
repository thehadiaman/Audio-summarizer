package com.hadiaman.callsum.data.remote

import com.hadiaman.callsum.di.NetworkModule
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import mockwebserver3.MockResponse

internal val testJson = NetworkModule.provideJson()

internal fun jsonResponse(code: Int, body: String): MockResponse = MockResponse.Builder()
    .code(code)
    .addHeader("Content-Type", "application/json")
    .body(body)
    .build()

internal fun apiError(code: Int, message: String, status: String) =
    jsonResponse(code, """{"error":{"code":$code,"message":"$message","status":"$status"}}""")

/** A generateContent response whose answer is [text]; optional "thinking" part goes first. */
internal fun geminiAnswer(text: String, finishReason: String = "STOP", thought: String? = null): MockResponse {
    val body = buildJsonObject {
        putJsonArray("candidates") {
            addJsonObject {
                putJsonObject("content") {
                    put("role", "model")
                    putJsonArray("parts") {
                        if (thought != null) addJsonObject { put("text", thought); put("thought", true) }
                        addJsonObject { put("text", text) }
                    }
                }
                put("finishReason", finishReason)
            }
        }
        put("modelVersion", "gemini-3.8-flash-001")
        putJsonObject("usageMetadata") { put("totalTokenCount", 1234) }
        putJsonArray("unknownFutureField") { add(1) }
    }
    return jsonResponse(200, body.toString())
}
