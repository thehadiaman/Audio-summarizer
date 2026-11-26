package com.hadiaman.callsum.data.remote

import com.google.common.truth.Truth.assertThat
import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.SummaryLanguages
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class GeminiCallAnalyzerTest {

    private val server = MockWebServer()
    private val clock = Clock.fixed(Instant.parse("2026-11-26T08:00:00Z"), ZoneOffset.UTC)
    private lateinit var analyzer: GeminiCallAnalyzer

    @Before
    fun setUp() {
        server.start()
        analyzer = GeminiCallAnalyzer(GeminiClient(OkHttpClient(), testJson, server.url("/")), testJson, clock)
    }

    @After
    fun tearDown() = server.close()

    private suspend fun analyze(language: String = "English") =
        analyzer.analyze("KEY", "gemini-3.8-flash", "https://x/v1beta/files/abc", "audio/m4a", language)

    @Test
    fun `sends audio, instructions and the JSON schema to generateContent`() = runTest {
        server.enqueue(geminiAnswer(MIXED_LANGUAGE_ANSWER))

        analyze("English")

        val request = server.takeRequest()
        assertThat(request.url.encodedPath).isEqualTo("/v1beta/models/gemini-3.8-flash:generateContent")
        val body = testJson.parseToJsonElement(request.body!!.utf8()).jsonObject
        val config = body.getValue("generationConfig").jsonObject
        assertThat(config.getValue("responseMimeType").jsonPrimitive.content).isEqualTo("application/json")
        assertThat(config.getValue("responseJsonSchema").jsonObject.keys).contains("properties")
        val requestText = body.toString()
        assertThat(requestText).contains("\"fileUri\":\"https://x/v1beta/files/abc\"")
        assertThat(requestText).contains("Never translate the transcript")
        assertThat(requestText).contains("in English")
    }

    @Test
    fun `parses a mixed-language call into a clean summary`() = runTest {
        server.enqueue(geminiAnswer(MIXED_LANGUAGE_ANSWER, thought = "Let me think about this call..."))

        val summary = analyze()

        assertThat(summary.title).isEqualTo("Car service booking")
        assertThat(summary.spokenLanguages).containsExactly("Arabic", "English").inOrder()
        assertThat(summary.sentiment).isEqualTo(Sentiment.POSITIVE)
        assertThat(summary.keyPoints).containsExactly("Service booked for Saturday 10 AM", "Cost is 450 AED")
        assertThat(summary.actionItems).containsExactly(
            ActionItem("Bring the car to the Al Quoz branch", owner = "Hadi", due = "Saturday 10 AM"),
            ActionItem("Send booking confirmation by SMS", owner = "Speaker 2 (service advisor)", due = null),
        )
        assertThat(summary.transcript.first().text).isEqualTo("مرحبا، أريد حجز موعد صيانة")
        assertThat(summary.transcript).hasSize(2) // blank line dropped
        assertThat(summary.model).isEqualTo("gemini-3.8-flash")
        assertThat(summary.summaryLanguage).isEqualTo("English")
        assertThat(summary.createdAt).isEqualTo(clock.millis())
    }

    @Test
    fun `same-as-call language resolves to the main spoken language`() = runTest {
        server.enqueue(geminiAnswer(MIXED_LANGUAGE_ANSWER))

        val summary = analyze(SummaryLanguages.SAME_AS_CALL)

        assertThat(summary.summaryLanguage).isEqualTo("Arabic")
        assertThat(server.takeRequest().body!!.utf8()).contains("main language spoken in the call")
    }

    @Test
    fun `tolerates a markdown code fence around the JSON`() = runTest {
        server.enqueue(geminiAnswer("```json\n$MIXED_LANGUAGE_ANSWER\n```"))

        assertThat(analyze().title).isEqualTo("Car service booking")
    }

    @Test
    fun `truncated answers fail without retry`() = runTest {
        server.enqueue(geminiAnswer("{\"title\": \"Cut of", finishReason = "MAX_TOKENS"))

        val error = runCatching { analyze() }.exceptionOrNull() as GeminiException

        assertThat(error).isInstanceOf(GeminiException.Truncated::class.java)
        assertThat(error.retryable).isFalse()
    }

    @Test
    fun `blocked prompts are reported`() = runTest {
        server.enqueue(jsonResponse(200, """{"promptFeedback":{"blockReason":"PROHIBITED_CONTENT"}}"""))

        val error = runCatching { analyze() }.exceptionOrNull()

        assertThat(error).isInstanceOf(GeminiException.Blocked::class.java)
        assertThat(error).hasMessageThat().contains("PROHIBITED_CONTENT")
    }

    @Test
    fun `malformed JSON is a retryable bad response`() = runTest {
        server.enqueue(geminiAnswer("this is not json"))

        val error = runCatching { analyze() }.exceptionOrNull() as GeminiException

        assertThat(error).isInstanceOf(GeminiException.BadResponse::class.java)
        assertThat(error.retryable).isTrue()
    }

    private companion object {
        val MIXED_LANGUAGE_ANSWER = """
            {
              "spoken_languages": ["Arabic", " English "],
              "transcript": [
                {"speaker": "Speaker 1", "timestamp": "00:00", "text": "مرحبا، أريد حجز موعد صيانة"},
                {"speaker": "Speaker 2", "timestamp": "00:04", "text": "   "},
                {"speaker": "", "timestamp": "00:09", "text": "Sure, Saturday at 10 works. It will be 450 dirhams."}
              ],
              "participants": ["Hadi", "Speaker 2 (service advisor)"],
              "title": " Car service booking ",
              "overview": "Hadi booked a car service for Saturday morning.",
              "key_points": ["Service booked for Saturday 10 AM", "", "Cost is 450 AED"],
              "action_items": [
                {"task": "Bring the car to the Al Quoz branch", "owner": "Hadi", "due": "Saturday 10 AM"},
                {"task": "Send booking confirmation by SMS", "owner": "Speaker 2 (service advisor)", "due": ""},
                {"task": "  "}
              ],
              "sentiment": "Positive"
            }
        """.trimIndent()
    }
}
