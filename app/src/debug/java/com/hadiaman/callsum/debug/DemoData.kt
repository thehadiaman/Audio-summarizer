package com.hadiaman.callsum.debug

import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.CallSummary
import com.hadiaman.callsum.domain.model.Sentiment
import com.hadiaman.callsum.domain.model.TranscriptLine

/** Fictional sample calls showing mixed-language transcripts and every list state. */
internal object DemoData {

    data class Sample(
        val key: String,
        val displayName: String,
        val recordedAt: Long,
        val durationMs: Long,
        val status: CallStatus,
        val summary: CallSummary?,
    )

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private const val MODEL = "gemini-3.8-flash"

    fun samples(now: Long): List<Sample> = listOf(
        Sample("demo-landlord", "Landlord", now - 4 * MINUTE, 3 * MINUTE + 5_000, CallStatus.ANALYZING, null),
        Sample(
            key = "demo-garage",
            displayName = "Omar",
            recordedAt = now - 2 * HOUR,
            durationMs = 4 * MINUTE + 12_000,
            status = CallStatus.DONE,
            summary = CallSummary(
                title = "Car service booked for Saturday 10 AM",
                overview = "Omar from the service centre booked the 60,000 km service for Saturday at 10 AM. " +
                    "It costs AED 450 including oil and filters; an AC check was added, with AED 150 extra " +
                    "if it needs a gas refill. Omar will confirm on WhatsApp.",
                keyPoints = listOf(
                    "60,000 km service on Saturday at 10 AM",
                    "AED 450 including oil and filters",
                    "AC check added: AED 150 extra if a gas refill is needed",
                    "Bring the car's service book",
                ),
                actionItems = listOf(
                    ActionItem("Send the booking confirmation on WhatsApp", "Omar", "Today"),
                    ActionItem("Drop the car off with the service book", "Speaker 2", "Saturday 10 AM"),
                ),
                participants = listOf("Omar (service advisor)", "Speaker 2 (car owner)"),
                spokenLanguages = listOf("Arabic", "English"),
                sentiment = Sentiment.POSITIVE,
                transcript = listOf(
                    TranscriptLine("Omar", "السلام عليكم، معك عمر من مركز الصيانة.", "00:00"),
                    TranscriptLine("Speaker 2", "وعليكم السلام. I want to book the 60,000 km service for my car.", "00:04"),
                    TranscriptLine("Omar", "أكيد. Saturday at 10 AM works? It's 450 dirhams including oil and filters.", "00:11"),
                    TranscriptLine("Speaker 2", "Saturday 10 is fine. Can you also check the AC? It's not cooling well.", "00:20"),
                    TranscriptLine("Omar", "نعم، we'll check it. If it needs a gas refill it's 150 dirhams extra.", "00:27"),
                    TranscriptLine("Speaker 2", "OK. Please send me the confirmation on WhatsApp.", "00:36"),
                    TranscriptLine("Omar", "تمام، I'll send it in a few minutes. Please bring the service book.", "00:40"),
                ),
                model = MODEL,
                summaryLanguage = "English",
                createdAt = now - 2 * HOUR + 3 * MINUTE,
            ),
        ),
        Sample(
            key = "demo-family",
            displayName = "Amma",
            recordedAt = now - DAY - 3 * HOUR,
            durationMs = 2 * MINUTE + 38_000,
            status = CallStatus.DONE,
            summary = CallSummary(
                title = "Planning Ammu's birthday dinner on Friday",
                overview = "Amma suggested a family dinner for Ammu's birthday this Friday. They agreed on a " +
                    "Kerala restaurant at 8 PM; Speaker 2 will book the table and Amma will order the cake.",
                keyPoints = listOf(
                    "Ammu's birthday is this Friday",
                    "Dinner at a Kerala restaurant at 8 PM",
                    "Amma will order the cake",
                ),
                actionItems = listOf(
                    ActionItem("Book a table for Friday 8 PM", "Speaker 2", "Tomorrow"),
                    ActionItem("Order the birthday cake", "Amma", "Before Friday"),
                ),
                participants = listOf("Amma", "Speaker 2"),
                spokenLanguages = listOf("Malayalam", "English"),
                sentiment = Sentiment.POSITIVE,
                transcript = listOf(
                    TranscriptLine("Amma", "ഹലോ മോനേ, സുഖമാണോ? ഭക്ഷണം കഴിച്ചോ?", "00:00"),
                    TranscriptLine("Speaker 2", "സുഖമാണ് അമ്മേ. Just reached home from the office.", "00:05"),
                    TranscriptLine("Amma", "ഈ വെള്ളിയാഴ്ച അമ്മുവിന്റെ birthday ആണ്. നമുക്ക് dinner-ന് പോയാലോ?", "00:10"),
                    TranscriptLine("Speaker 2", "Sure, Friday 8 PM-ന് ഞാൻ table book ചെയ്യാം. Kerala restaurant മതിയോ?", "00:18"),
                    TranscriptLine("Amma", "മതി. Cake ഞാൻ order ചെയ്യാം.", "00:26"),
                    TranscriptLine("Speaker 2", "ശരി, ഞാൻ നാളെ confirm ചെയ്യാം.", "00:31"),
                ),
                model = MODEL,
                summaryLanguage = "English",
                createdAt = now - DAY - 3 * HOUR + 2 * MINUTE,
            ),
        ),
        Sample(
            key = "demo-bank",
            displayName = "+971 4 555 0142",
            recordedAt = now - 2 * DAY - 5 * HOUR,
            durationMs = 7 * MINUTE + 45_000,
            status = CallStatus.DONE,
            summary = CallSummary(
                title = "Disputed card charge, refund within 5 days",
                overview = "Priya from card services blocked the card after an unrecognised AED 1,249 online " +
                    "charge and raised dispute DSP-48213. A temporary credit should appear within 5 working " +
                    "days, and a replacement card will be couriered.",
                keyPoints = listOf(
                    "Unrecognised online charge of AED 1,249",
                    "Card blocked; dispute reference DSP-48213",
                    "Temporary credit within 5 working days",
                    "Replacement card will be couriered",
                ),
                actionItems = listOf(
                    ActionItem("Send the dispute reference by SMS", "Priya", "Today"),
                    ActionItem("Check for the AED 1,249 temporary credit", "Speaker 2", "Within 5 working days"),
                    ActionItem("Activate the replacement card", "Speaker 2"),
                ),
                participants = listOf("Priya (card services)", "Speaker 2 (cardholder)"),
                spokenLanguages = listOf("English"),
                sentiment = Sentiment.MIXED,
                transcript = listOf(
                    TranscriptLine("Priya", "Thank you for calling card services, this is Priya. How can I help?", "00:00"),
                    TranscriptLine("Speaker 2", "Hi, I see a charge of 1,249 dirhams from an online store I never used.", "00:06"),
                    TranscriptLine("Priya", "I'm sorry about that. I've blocked the card and raised dispute DSP-48213.", "00:14"),
                    TranscriptLine("Speaker 2", "Will I get the money back?", "00:25"),
                    TranscriptLine(
                        "Priya",
                        "A temporary credit will appear within 5 working days while we investigate. " +
                            "A new card will be couriered to you.",
                        "00:28",
                    ),
                    TranscriptLine("Speaker 2", "OK, please send me the reference by SMS.", "00:40"),
                ),
                model = MODEL,
                summaryLanguage = "English",
                createdAt = now - 2 * DAY - 5 * HOUR + 4 * MINUTE,
            ),
        ),
        Sample("demo-new", "Ahmed Ali", now - 3 * DAY - 2 * HOUR, MINUTE + 12_000, CallStatus.NEW, null),
    )
}
