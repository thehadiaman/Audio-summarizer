package com.hadiaman.callsum.data.importer

import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Extracts a readable title (usually the contact) and the call time from call-recorder file names,
 * e.g. Samsung "Call recording Ahmed_241126_093012.m4a" or Xiaomi "Ahmed(+971501234567)_20241126093012.mp3".
 */
object RecordingNames {

    data class Parsed(val title: String, val recordedAt: Long?)

    // Samsung One UI: "[Call recording ]<name>_yyMMdd_HHmmss"
    private val samsung = Regex("""^(.*?)[ _](\d{2})(\d{2})(\d{2})[ _](\d{2})(\d{2})(\d{2})$""")

    // Xiaomi / MIUI: "<name>[(<number>)]_yyyyMMddHHmmss"
    private val xiaomi = Regex("""^(.*?)(?:\(([+\d ]+)\))?[ _](\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})$""")

    // Generic: a "yyyy-MM-dd HH-mm[-ss]" or "yyyyMMdd_HHmm[ss]" stamp anywhere in the name.
    private val generic = Regex("""(\d{4})[-.]?(\d{2})[-.]?(\d{2})[ _T-]+(\d{2})[-.:h]?(\d{2})(?:[-.:m]?(\d{2}))?""")

    private val prefixes = Regex("""^(call[ _]?recording|recording)[ _-]+""", RegexOption.IGNORE_CASE)

    fun parse(fileName: String, zone: ZoneId): Parsed {
        val base = fileName.substringBeforeLast('.', fileName)

        xiaomi.matchEntire(base)?.let { m ->
            val (name, number, y, mo, d, h, mi, s) = m.destructured
            val time = time(y.toInt(), mo, d, h, mi, s, zone)
            if (time != null) return Parsed(clean(name).ifEmpty { number.trim() }.ifEmpty { "Call" }, time)
        }
        samsung.matchEntire(base)?.let { m ->
            val (name, y, mo, d, h, mi, s) = m.destructured
            val time = time(2000 + y.toInt(), mo, d, h, mi, s, zone)
            if (time != null) return Parsed(clean(name).ifEmpty { "Call" }, time)
        }
        generic.find(base)?.let { m ->
            val (y, mo, d, h, mi, s) = m.destructured
            val time = time(y.toInt(), mo, d, h, mi, s.ifEmpty { "00" }, zone)
            if (time != null) return Parsed(clean(base.removeRange(m.range)).ifEmpty { "Call" }, time)
        }
        return Parsed(clean(base).ifEmpty { "Call" }, null)
    }

    /** Leftovers like "call" or "rec" after the timestamp is removed aren't a useful title. */
    private val genericWords = setOf("call", "calls", "recording", "record", "rec", "audio", "voice", "sound")

    private fun clean(raw: String): String {
        val title = raw.replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '.')
            .replace(prefixes, "")
            .trim()
        return if (title.lowercase() in genericWords) "" else title
    }

    private fun time(year: Int, mo: String, d: String, h: String, mi: String, s: String, zone: ZoneId): Long? =
        runCatching {
            LocalDateTime.of(year, mo.toInt(), d.toInt(), h.toInt(), mi.toInt(), s.toInt())
                .atZone(zone).toInstant().toEpochMilli()
        }.getOrNull()
}
