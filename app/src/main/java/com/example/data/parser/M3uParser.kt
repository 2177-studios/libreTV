package com.example.data.parser

import com.example.data.model.ChannelEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.security.MessageDigest

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun deterministicId(streamUrl: String): String {
        val normalized = streamUrl.trim()
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    /**
     * Scans the #EXTM3U header attributes (url-tvg="..." or x-tvg-url="...") for embedded XMLTV guide URLs.
     */
    fun extractEpgUrls(inputStream: InputStream): List<String> {
        val urls = LinkedHashSet<String>()
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 8 * 1024).use { reader ->
            var linesRead = 0
            while (linesRead < 8) {
                val line = reader.readLine()?.trim() ?: break
                linesRead++
                if (line.startsWith("#EXTM3U", ignoreCase = true)) {
                    for (match in attrRegex.findAll(line)) {
                        val key = match.groupValues[1].lowercase()
                        if (key == "url-tvg" || key == "x-tvg-url" || key == "tvg-url") {
                            match.groupValues[2]
                                .split(",")
                                .map { it.trim() }
                                .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
                                .forEach { urls.add(it) }
                        }
                    }
                    break
                }
            }
        }
        return urls.toList()
    }

    fun parse(
        inputStream: InputStream,
        playlistId: String,
        defaultCountry: String? = null,
        defaultCategory: String? = null,
        countryByStreamUrl: Map<String, Pair<String, String>> = emptyMap(),
        existingStates: Map<String, Pair<Boolean, Long>> = emptyMap()
    ): List<ChannelEntity> {
        val channels = ArrayList<ChannelEntity>(1024)
        val seenUrls = HashSet<String>(1024)

        var currentTitle = ""
        var currentLogo: String? = null
        var currentTvgId: String? = null
        var currentGroup = ""
        var currentCountryAttr = ""
        var currentLanguageAttr = ""
        var currentUserAgent: String? = null
        var currentReferrer: String? = null
        var hasPendingExtInf = false

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 32 * 1024).use { reader ->
            var rawLine = reader.readLine()
            while (rawLine != null) {
                val line = rawLine.trim()
                if (line.isNotEmpty()) {
                    when {
                        line.startsWith("#EXTINF:", ignoreCase = true) -> {
                            hasPendingExtInf = true
                            currentUserAgent = null
                            currentReferrer = null
                            currentLogo = null
                            currentTvgId = null
                            currentGroup = ""
                            currentCountryAttr = ""
                            currentLanguageAttr = ""

                            val commaIndex = findMetadataCommaIndex(line)
                            val metaPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
                            currentTitle = if (commaIndex >= 0 && commaIndex + 1 < line.length) {
                                line.substring(commaIndex + 1).trim()
                            } else {
                                ""
                            }

                            for (match in attrRegex.findAll(metaPart)) {
                                val key = match.groupValues[1].lowercase()
                                val value = match.groupValues[2].trim()
                                if (value.isEmpty()) continue
                                when (key) {
                                    "tvg-id" -> currentTvgId = value
                                    "tvg-logo" -> currentLogo = value
                                    "group-title" -> currentGroup = value
                                    "tvg-country" -> currentCountryAttr = value
                                    "tvg-language" -> currentLanguageAttr = value
                                    "tvg-name" -> if (currentTitle.isBlank()) currentTitle = value
                                }
                            }
                        }

                        line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                            val opt = line.substringAfter(":", "").trim()
                            when {
                                opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                                    currentUserAgent = opt.substringAfter("=").trim()
                                }
                                opt.startsWith("http-referrer=", ignoreCase = true) -> {
                                    currentReferrer = opt.substringAfter("=").trim()
                                }
                            }
                        }

                        line.startsWith("#") -> {
                            // Other M3U directives (#EXTM3U, #EXTGRP, etc.)
                            if (line.startsWith("#EXTGRP:", ignoreCase = true) && currentGroup.isBlank()) {
                                currentGroup = line.substringAfter(":").trim()
                            }
                        }

                        line.startsWith("http://", ignoreCase = true) ||
                            line.startsWith("https://", ignoreCase = true) ||
                            line.startsWith("rtsp://", ignoreCase = true) -> {
                            val (cleanUrl, pipeUa, pipeRef) = splitPipeHeaders(line)
                            if (cleanUrl.isNotBlank() && seenUrls.add(cleanUrl)) {
                                val effectiveUa = currentUserAgent ?: pipeUa
                                val effectiveRef = currentReferrer ?: pipeRef

                                val rawGroup = currentGroup.split(";").firstOrNull()?.trim().orEmpty()
                                val isNsfw = isAdultGroup(rawGroup, currentTitle)

                                val lookupCountry = countryByStreamUrl[cleanUrl]
                                val (countryName, countryFlag) = when {
                                    defaultCountry != null -> {
                                        val (fr, flag) = CountryMapper.mapCountry(defaultCountry)
                                        fr to flag
                                    }
                                    currentCountryAttr.isNotBlank() -> {
                                        CountryMapper.mapCountry(currentCountryAttr)
                                    }
                                    lookupCountry != null -> lookupCountry
                                    CountryMapper.looksLikeCountry(rawGroup) -> {
                                        CountryMapper.mapCountry(rawGroup)
                                    }
                                    else -> "International" to "🌐"
                                }

                                val categoryName = when {
                                    defaultCategory != null -> CategoryMapper.mapCategory(defaultCategory)
                                    rawGroup.isNotBlank() && !CountryMapper.looksLikeCountry(rawGroup) -> {
                                        CategoryMapper.mapCategory(rawGroup)
                                    }
                                    else -> "Généraliste"
                                }

                                val isGeoBlocked = currentTitle.contains("geo-blocked", ignoreCase = true) ||
                                    currentTitle.contains("geoblocked", ignoreCase = true)

                                val displayName = currentTitle
                                    .replace(Regex("""\s*\(\d+p\)\s*$""", RegexOption.IGNORE_CASE), "")
                                    .replace(Regex("""\s*\[(Not 24/7|Geo-blocked)\]\s*""", RegexOption.IGNORE_CASE), "")
                                    .trim()
                                    .ifBlank { cleanUrl.substringAfterLast("/").substringBefore("?").ifBlank { "Chaîne TV" } }

                                val id = deterministicId(cleanUrl)
                                val savedState = existingStates[id]

                                channels.add(
                                    ChannelEntity(
                                        id = id,
                                        name = displayName,
                                        streamUrl = cleanUrl,
                                        logoUrl = currentLogo,
                                        tvgId = currentTvgId,
                                        category = categoryName,
                                        rawCategory = rawGroup,
                                        country = countryName,
                                        countryFlag = countryFlag,
                                        language = currentLanguageAttr,
                                        playlistId = playlistId,
                                        userAgent = effectiveUa,
                                        referrer = effectiveRef,
                                        isFavorite = savedState?.first ?: false,
                                        lastWatchedAt = savedState?.second ?: 0L,
                                        isNsfw = isNsfw,
                                        isGeoBlocked = isGeoBlocked
                                    )
                                )
                            }
                            hasPendingExtInf = false
                            currentTitle = ""
                            currentUserAgent = null
                            currentReferrer = null
                        }
                    }
                }
                rawLine = reader.readLine()
            }
        }
        return channels
    }

    /**
     * Fast scan of an M3U playlist (such as iptv-org index.country.m3u) returning streamUrl -> (FrenchCountryName, FlagEmoji).
     */
    fun parseCountryIndex(inputStream: InputStream): Map<String, Pair<String, String>> {
        val map = HashMap<String, Pair<String, String>>(8192)
        var currentGroup = ""
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 32 * 1024).use { reader ->
            var rawLine = reader.readLine()
            while (rawLine != null) {
                val line = rawLine.trim()
                if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                    currentGroup = ""
                    val commaIndex = findMetadataCommaIndex(line)
                    val metaPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
                    for (match in attrRegex.findAll(metaPart)) {
                        if (match.groupValues[1].equals("group-title", ignoreCase = true)) {
                            currentGroup = match.groupValues[2].trim()
                            break
                        }
                    }
                } else if (line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true)
                ) {
                    val cleanUrl = line.substringBefore("|").trim()
                    if (currentGroup.isNotBlank() && cleanUrl.isNotBlank()) {
                        val mapped = CountryMapper.mapCountry(currentGroup.split(";").first().trim())
                        map[cleanUrl] = mapped
                    }
                }
                rawLine = reader.readLine()
            }
        }
        return map
    }

    private fun findMetadataCommaIndex(extInfLine: String): Int {
        var inQuotes = false
        for (i in extInfLine.indices) {
            when (extInfLine[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    private fun splitPipeHeaders(urlLine: String): Triple<String, String?, String?> {
        val pipeIdx = urlLine.indexOf('|')
        if (pipeIdx < 0) return Triple(urlLine, null, null)
        val baseUrl = urlLine.substring(0, pipeIdx).trim()
        val params = urlLine.substring(pipeIdx + 1)
        var ua: String? = null
        var ref: String? = null
        params.split("&").forEach { part ->
            val eqIdx = part.indexOf('=')
            if (eqIdx > 0) {
                val key = part.substring(0, eqIdx).trim().lowercase()
                val value = part.substring(eqIdx + 1).trim()
                when (key) {
                    "user-agent" -> ua = value
                    "referer", "referrer" -> ref = value
                }
            }
        }
        return Triple(baseUrl, ua, ref)
    }

    private fun isAdultGroup(group: String, title: String): Boolean {
        val g = group.lowercase()
        val t = title.lowercase()
        return g == "xxx" || g.contains("adult") || g.contains("18+") ||
            t.contains("xxx") || t.contains("porn")
    }
}

object CategoryMapper {
    private val map = mapOf(
        "news" to "Actualités",
        "business" to "Économie",
        "sports" to "Sport",
        "sport" to "Sport",
        "movies" to "Cinéma",
        "series" to "Séries",
        "entertainment" to "Divertissement",
        "music" to "Musique",
        "kids" to "Jeunesse",
        "animation" to "Animation",
        "documentary" to "Documentaires",
        "education" to "Éducation",
        "science" to "Sciences",
        "culture" to "Culture",
        "general" to "Généraliste",
        "classic" to "Classiques",
        "comedy" to "Humour",
        "cooking" to "Cuisine",
        "lifestyle" to "Art de vivre",
        "travel" to "Voyage",
        "weather" to "Météo",
        "religious" to "Spiritualité",
        "shop" to "Téléachat",
        "outdoor" to "Nature & Plein air",
        "auto" to "Automobile",
        "family" to "Famille",
        "legislative" to "Institutions",
        "relax" to "Détente",
        "public" to "Service public",
        "undefined" to "Autre",
        "other" to "Autre"
    )

    fun mapCategory(raw: String): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return "Généraliste"
        return map[clean.lowercase()] ?: clean.replaceFirstChar { it.uppercase() }
    }
}

object CountryMapper {
    private val countries = mapOf(
        "france" to ("France" to "🇫🇷"),
        "fr" to ("France" to "🇫🇷"),
        "belgium" to ("Belgique" to "🇧🇪"),
        "be" to ("Belgique" to "🇧🇪"),
        "switzerland" to ("Suisse" to "🇨🇭"),
        "ch" to ("Suisse" to "🇨🇭"),
        "canada" to ("Canada" to "🇨🇦"),
        "ca" to ("Canada" to "🇨🇦"),
        "united states" to ("États-Unis" to "🇺🇸"),
        "usa" to ("États-Unis" to "🇺🇸"),
        "us" to ("États-Unis" to "🇺🇸"),
        "united kingdom" to ("Royaume-Uni" to "🇬🇧"),
        "uk" to ("Royaume-Uni" to "🇬🇧"),
        "gb" to ("Royaume-Uni" to "🇬🇧"),
        "germany" to ("Allemagne" to "🇩🇪"),
        "de" to ("Allemagne" to "🇩🇪"),
        "spain" to ("Espagne" to "🇪🇸"),
        "es" to ("Espagne" to "🇪🇸"),
        "italy" to ("Italie" to "🇮🇹"),
        "it" to ("Italie" to "🇮🇹"),
        "portugal" to ("Portugal" to "🇵🇹"),
        "pt" to ("Portugal" to "🇵🇹"),
        "netherlands" to ("Pays-Bas" to "🇳🇱"),
        "nl" to ("Pays-Bas" to "🇳🇱"),
        "morocco" to ("Maroc" to "🇲🇦"),
        "ma" to ("Maroc" to "🇲🇦"),
        "algeria" to ("Algérie" to "🇩🇿"),
        "dz" to ("Algérie" to "🇩🇿"),
        "tunisia" to ("Tunisie" to "🇹🇳"),
        "tn" to ("Tunisie" to "🇹🇳"),
        "senegal" to ("Sénégal" to "🇸🇳"),
        "sn" to ("Sénégal" to "🇸🇳"),
        "ivory coast" to ("Côte d'Ivoire" to "🇨🇮"),
        "ci" to ("Côte d'Ivoire" to "🇨🇮"),
        "cameroon" to ("Cameroun" to "🇨🇲"),
        "cm" to ("Cameroun" to "🇨🇲"),
        "japan" to ("Japon" to "🇯🇵"),
        "jp" to ("Japon" to "🇯🇵"),
        "south korea" to ("Corée du Sud" to "🇰🇷"),
        "kr" to ("Corée du Sud" to "🇰🇷"),
        "china" to ("Chine" to "🇨🇳"),
        "cn" to ("Chine" to "🇨🇳"),
        "brazil" to ("Brésil" to "🇧🇷"),
        "br" to ("Brésil" to "🇧🇷"),
        "mexico" to ("Mexique" to "🇲🇽"),
        "mx" to ("Mexique" to "🇲🇽"),
        "argentina" to ("Argentine" to "🇦🇷"),
        "ar" to ("Argentine" to "🇦🇷"),
        "india" to ("Inde" to "🇮🇳"),
        "in" to ("Inde" to "🇮🇳"),
        "australia" to ("Australie" to "🇦🇺"),
        "au" to ("Australie" to "🇦🇺"),
        "turkey" to ("Turquie" to "🇹🇷"),
        "tr" to ("Turquie" to "🇹🇷"),
        "poland" to ("Pologne" to "🇵🇱"),
        "pl" to ("Pologne" to "🇵🇱"),
        "romania" to ("Roumanie" to "🇷🇴"),
        "ro" to ("Roumanie" to "🇷🇴"),
        "greece" to ("Grèce" to "🇬🇷"),
        "gr" to ("Grèce" to "🇬🇷"),
        "sweden" to ("Suède" to "🇸🇪"),
        "se" to ("Suède" to "🇸🇪"),
        "norway" to ("Norvège" to "🇳🇴"),
        "no" to ("Norvège" to "🇳🇴"),
        "luxembourg" to ("Luxembourg" to "🇱🇺"),
        "lu" to ("Luxembourg" to "🇱🇺"),
        "monaco" to ("Monaco" to "🇲🇨"),
        "mc" to ("Monaco" to "🇲🇨"),
        "international" to ("International" to "🌐"),
        "unsorted" to ("International" to "🌐")
    )

    fun looksLikeCountry(raw: String): Boolean {
        val clean = raw.trim().lowercase()
        return countries.containsKey(clean)
    }

    fun mapCountry(raw: String): Pair<String, String> {
        val clean = raw.trim()
        if (clean.isEmpty()) return "International" to "🌐"
        return countries[clean.lowercase()] ?: (clean to "🌍")
    }
}
