package com.example.data.parser

import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.data.model.EpgChannelAliasEntity
import com.example.data.model.EpgProgramEntity
import com.example.network.ChannelMatcher
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.BufferedInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.GZIPInputStream
import javax.xml.parsers.SAXParserFactory

data class XmltvParseResult(
    val programs: List<EpgProgramEntity>,
    val aliases: List<EpgChannelAliasEntity>,
    val totalChannelsDeclared: Int
)

object XmltvParser {

    private const val DEFAULT_PAST_RETENTION_MS = 2 * 60 * 60 * 1000L
    private const val DEFAULT_FUTURE_HORIZON_MS = 48 * 60 * 60 * 1000L
    private const val DEFAULT_FALLBACK_DURATION_MS = 30 * 60 * 1000L
    private const val MAX_PROGRAMS_PER_SOURCE = 45_000

    fun normalizeChannelKey(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val base = ChannelMatcher.baseTvgId(trimmed)
        if (!base.isNullOrBlank()) return base
        return ChannelMatcher.normalizeName(trimmed)
    }

    fun programId(sourceId: String, channelKey: String, startTimeMs: Long): String {
        val raw = "$sourceId|$channelKey|$startTimeMs"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    /**
     * Parses XMLTV timestamps such as:
     * - "20261123193000 +0100"
     * - "20261123193000 +01:00"
     * - "20261123193000 -0500"
     * - "20261123193000 Z"
     * - "20261123193000" (UTC)
     * - "202611231930 +0100"
     */
    fun parseXmltvTimestamp(raw: String?): Long? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 8) return null

        var digitEnd = 0
        while (digitEnd < trimmed.length && trimmed[digitEnd].isDigit() && digitEnd < 14) {
            digitEnd++
        }
        if (digitEnd < 8) return null

        val datePart = trimmed.substring(0, digitEnd)
        val year = datePart.substring(0, 4).toIntOrNull() ?: return null
        val month = datePart.substring(4, 6).toIntOrNull() ?: return null
        val day = datePart.substring(6, 8).toIntOrNull() ?: return null
        val hour = if (datePart.length >= 10) datePart.substring(8, 10).toIntOrNull() ?: return null else 0
        val minute = if (datePart.length >= 12) datePart.substring(10, 12).toIntOrNull() ?: return null else 0
        val second = if (datePart.length >= 14) datePart.substring(12, 14).toIntOrNull() ?: return null else 0

        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) {
            return null
        }

        val tzSuffix = trimmed.substring(digitEnd).trim()
        var offsetMinutes = 0
        if (tzSuffix.isNotEmpty() && !tzSuffix.equals("Z", ignoreCase = true) && !tzSuffix.equals("UTC", ignoreCase = true)) {
            val cleanedOffset = tzSuffix.replace(":", "")
            val sign = when {
                cleanedOffset.startsWith("+") -> 1
                cleanedOffset.startsWith("-") -> -1
                else -> 0
            }
            if (sign != 0) {
                val offsetDigits = cleanedOffset.substring(1).takeWhile { it.isDigit() }
                val offH = offsetDigits.take(2).toIntOrNull() ?: 0
                val offM = if (offsetDigits.length >= 4) offsetDigits.substring(2, 4).toIntOrNull() ?: 0 else 0
                offsetMinutes = sign * (offH * 60 + offM)
            }
        }

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis - offsetMinutes * 60_000L
    }

    /**
     * Streams plain XML or GZIP-compressed XML (.xml.gz) via SAXParser without loading the entire file into RAM.
     */
    fun parse(
        inputStream: InputStream,
        sourceId: String,
        nowMs: Long = System.currentTimeMillis(),
        windowStartMs: Long = nowMs - DEFAULT_PAST_RETENTION_MS,
        windowEndMs: Long = nowMs + DEFAULT_FUTURE_HORIZON_MS,
        maxPrograms: Int = MAX_PROGRAMS_PER_SOURCE
    ): XmltvParseResult {
        val buffered = BufferedInputStream(inputStream, 32 * 1024)
        buffered.mark(4)
        val b0 = buffered.read()
        val b1 = buffered.read()
        buffered.reset()

        val isGzip = (b0 == 0x1F && b1 == 0x8B)
        val effectiveStream: InputStream = if (isGzip) {
            GZIPInputStream(buffered, 32 * 1024)
        } else {
            buffered
        }

        val programs = ArrayList<EpgProgramEntity>(1024)
        val aliases = ArrayList<EpgChannelAliasEntity>(512)
        val seenAliases = HashSet<String>(1024)
        val seenProgramIds = HashSet<String>(2048)
        var declaredChannelCount = 0

        val saxFactory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching {
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            }
        }
        val saxParser = saxFactory.newSAXParser()

        val handler = object : DefaultHandler() {
            private var inChannel = false
            private var currentChannelId = ""
            private val currentDisplayNames = ArrayList<String>(3)

            private var inProgramme = false
            private var progChannelId = ""
            private var progStartMs: Long? = null
            private var progStopMs: Long? = null
            private var progTitle: String? = null
            private var progSubtitle: String? = null
            private var progDesc: String? = null
            private var progCategory: String? = null
            private var progIconUrl: String? = null

            private var captureText = false
            private val textBuf = StringBuilder(128)

            override fun startElement(
                uri: String?,
                localName: String?,
                qName: String?,
                attributes: Attributes?
            ) {
                val tag = (localName?.takeIf { it.isNotEmpty() } ?: qName).orEmpty().lowercase()
                when (tag) {
                    "channel" -> {
                        inChannel = true
                        currentChannelId = attributes?.getValue("id")?.trim().orEmpty()
                        currentDisplayNames.clear()
                        if (currentChannelId.isNotEmpty()) declaredChannelCount++
                    }

                    "display-name" -> {
                        if (inChannel) {
                            captureText = true
                            textBuf.setLength(0)
                        }
                    }

                    "programme" -> {
                        if (programs.size < maxPrograms) {
                            inProgramme = true
                            progChannelId = attributes?.getValue("channel")?.trim().orEmpty()
                            progStartMs = parseXmltvTimestamp(attributes?.getValue("start"))
                            progStopMs = parseXmltvTimestamp(attributes?.getValue("stop"))
                                ?: progStartMs?.plus(DEFAULT_FALLBACK_DURATION_MS)
                            progTitle = null
                            progSubtitle = null
                            progDesc = null
                            progCategory = null
                            progIconUrl = null
                        }
                    }

                    "title", "sub-title", "desc", "category" -> {
                        if (inProgramme) {
                            captureText = true
                            textBuf.setLength(0)
                        }
                    }

                    "icon" -> {
                        if (inProgramme && progIconUrl == null) {
                            progIconUrl = attributes?.getValue("src")?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                }
            }

            override fun characters(ch: CharArray?, start: Int, length: Int) {
                if (captureText && ch != null && length > 0) {
                    textBuf.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (localName?.takeIf { it.isNotEmpty() } ?: qName).orEmpty().lowercase()
                when (tag) {
                    "display-name" -> {
                        if (inChannel && captureText) {
                            val text = textBuf.toString().trim()
                            if (text.isNotBlank()) currentDisplayNames.add(text)
                        }
                        captureText = false
                    }

                    "channel" -> {
                        if (inChannel && currentChannelId.isNotEmpty()) {
                            val channelKey = normalizeChannelKey(currentChannelId)
                            if (channelKey.isNotEmpty()) {
                                if (seenAliases.add("$channelKey|$channelKey")) {
                                    aliases.add(
                                        EpgChannelAliasEntity(
                                            sourceId = sourceId,
                                            aliasKey = channelKey,
                                            channelKey = channelKey
                                        )
                                    )
                                }
                                val normIdName = ChannelMatcher.normalizeName(currentChannelId)
                                if (normIdName.isNotEmpty() && seenAliases.add("$normIdName|$channelKey")) {
                                    aliases.add(
                                        EpgChannelAliasEntity(
                                            sourceId = sourceId,
                                            aliasKey = normIdName,
                                            channelKey = channelKey
                                        )
                                    )
                                }
                                for (displayName in currentDisplayNames) {
                                    val normDisplay = ChannelMatcher.normalizeName(displayName)
                                    if (normDisplay.isNotEmpty() && seenAliases.add("$normDisplay|$channelKey")) {
                                        aliases.add(
                                            EpgChannelAliasEntity(
                                                sourceId = sourceId,
                                                aliasKey = normDisplay,
                                                channelKey = channelKey
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        inChannel = false
                        currentChannelId = ""
                        currentDisplayNames.clear()
                    }

                    "title" -> {
                        if (inProgramme && progTitle == null && captureText) {
                            progTitle = textBuf.toString().trim().takeIf { it.isNotBlank() }
                        }
                        captureText = false
                    }

                    "sub-title" -> {
                        if (inProgramme && progSubtitle == null && captureText) {
                            progSubtitle = textBuf.toString().trim().takeIf { it.isNotBlank() }
                        }
                        captureText = false
                    }

                    "desc" -> {
                        if (inProgramme && progDesc == null && captureText) {
                            progDesc = textBuf.toString().trim().takeIf { it.isNotBlank() }
                        }
                        captureText = false
                    }

                    "category" -> {
                        if (inProgramme && progCategory == null && captureText) {
                            progCategory = textBuf.toString().trim().takeIf { it.isNotBlank() }
                        }
                        captureText = false
                    }

                    "programme" -> {
                        if (inProgramme && programs.size < maxPrograms) {
                            val start = progStartMs
                            val stop = progStopMs
                            val title = progTitle
                            val chKey = normalizeChannelKey(progChannelId)
                            if (start != null && stop != null && stop > start &&
                                !title.isNullOrBlank() && chKey.isNotEmpty() &&
                                stop >= windowStartMs && start <= windowEndMs
                            ) {
                                val id = programId(sourceId, chKey, start)
                                if (seenProgramIds.add(id)) {
                                    programs.add(
                                        EpgProgramEntity(
                                            id = id,
                                            sourceId = sourceId,
                                            epgChannelId = progChannelId,
                                            channelKey = chKey,
                                            title = title,
                                            subtitle = progSubtitle,
                                            description = progDesc,
                                            category = progCategory,
                                            iconUrl = progIconUrl,
                                            startTimeMs = start,
                                            stopTimeMs = stop
                                        )
                                    )
                                }
                            }
                        }
                        inProgramme = false
                        captureText = false
                    }
                }
            }
        }

        effectiveStream.use { stream ->
            saxParser.parse(InputSource(stream), handler)
        }

        return XmltvParseResult(
            programs = programs,
            aliases = aliases,
            totalChannelsDeclared = declaredChannelCount
        )
    }

    /**
     * Resolves all candidate EPG channelKeys for a given TV channel using direct tvgId, normalized name, and XMLTV <channel> aliases.
     */
    fun resolveCandidateKeys(
        channel: ChannelEntity,
        aliasMap: Map<String, Set<String>>
    ): List<String> {
        val result = LinkedHashSet<String>(4)
        val tvgKey = ChannelMatcher.baseTvgId(channel.tvgId)
        if (!tvgKey.isNullOrBlank()) {
            result.add(tvgKey)
            aliasMap[tvgKey]?.let { result.addAll(it) }
        }
        val nameKey = ChannelMatcher.normalizeName(channel.name)
        if (nameKey.isNotEmpty()) {
            result.add(nameKey)
            aliasMap[nameKey]?.let { result.addAll(it) }
        }
        return result.toList()
    }

    /**
     * Builds the Now/Next map (channel.id -> ChannelEpgSummary) across all channels cleanly.
     */
    fun buildNowNextMap(
        channels: List<ChannelEntity>,
        programs: List<EpgProgramEntity>,
        aliases: List<EpgChannelAliasEntity>,
        nowMs: Long
    ): Map<String, ChannelEpgSummary> {
        if (channels.isEmpty() || programs.isEmpty()) return emptyMap()

        val programsByKey = programs.groupBy { it.channelKey }
        val aliasMap = HashMap<String, MutableSet<String>>(aliases.size)
        for (alias in aliases) {
            aliasMap.getOrPut(alias.aliasKey) { HashSet() }.add(alias.channelKey)
        }

        val result = HashMap<String, ChannelEpgSummary>(channels.size)
        for (channel in channels) {
            val candidateKeys = resolveCandidateKeys(channel, aliasMap)
            var current: EpgProgramEntity? = null
            var next: EpgProgramEntity? = null
            for (key in candidateKeys) {
                val list = programsByKey[key] ?: continue
                for (prog in list) {
                    if (prog.startTimeMs <= nowMs && prog.stopTimeMs > nowMs) {
                        if (current == null) current = prog
                    } else if (prog.startTimeMs > nowMs) {
                        if (next == null || prog.startTimeMs < next.startTimeMs) {
                            next = prog
                        }
                    }
                }
                if (current != null || next != null) break
            }
            if (current != null || next != null) {
                result[channel.id] = ChannelEpgSummary(current = current, next = next)
            }
        }
        return result
    }
}
