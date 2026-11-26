package com.hadiaman.callsum.data.local

import androidx.room.TypeConverter
import com.hadiaman.callsum.domain.model.ActionItem
import com.hadiaman.callsum.domain.model.TranscriptLine
import kotlinx.serialization.json.Json

/**
 * Stores list columns as JSON. Non-ASCII text is kept as-is (not \u-escaped), so SQL LIKE
 * search works on transcripts in any script — Arabic, Malayalam, Hindi, etc.
 */
class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun stringsToJson(value: List<String>): String = json.encodeToString(value)

    @TypeConverter fun jsonToStrings(value: String): List<String> = json.decodeFromString(value)

    @TypeConverter fun actionItemsToJson(value: List<ActionItem>): String = json.encodeToString(value)

    @TypeConverter fun jsonToActionItems(value: String): List<ActionItem> = json.decodeFromString(value)

    @TypeConverter fun transcriptToJson(value: List<TranscriptLine>): String = json.encodeToString(value)

    @TypeConverter fun jsonToTranscript(value: String): List<TranscriptLine> = json.decodeFromString(value)
}
