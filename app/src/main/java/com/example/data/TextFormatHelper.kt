package com.example.data

import java.util.Locale

/**
 * Offline Hindi (Devanagari) -> English phonetic transliterator + Bihar Bhumi
 * name/relation/address cleanup formatter.
 */
object TextFormatHelper {

    private val devanagariDigits = mapOf(
        '०' to '0', '१' to '1', '२' to '2', '३' to '3', '४' to '4',
        '५' to '5', '६' to '6', '७' to '7', '८' to '8', '९' to '9'
    )

    // Common Bihar registered deed & revenue terms for clean readable output
    private val wordDictionary = linkedMapOf(
        "सुल्तानगंज" to "Sultanganj",
        "भागलपुर" to "Bhagalpur",
        "अकबरनगर" to "Akbarnagar",
        "बिहार" to "Bihar",
        "पटना" to "Patna",
        "गया" to "Gaya",
        "मुजफ्फरपुर" to "Muzaffarpur",
        "दरभंगा" to "Darbhanga",
        "पूर्णिया" to "Purnia",
        "मोतिहारी" to "Motihari",
        "बांका" to "Banka",
        "मुंगेर" to "Munger",
        "खगड़िया" to "Khagaria",
        "कटिहार" to "Katihar",
        "कुमार" to "Kumar",
        "प्रसाद" to "Prasad",
        "सिंह" to "Singh",
        "यादव" to "Yadav",
        "मंडल" to "Mandal",
        "शर्मा" to "Sharma",
        "वर्मा" to "Verma",
        "देवी" to "Devi",
        "कुमारी" to "Kumari",
        "राम" to "Ram",
        "मोहन" to "Mohan",
        "सुरेश" to "Suresh",
        "राजीव" to "Rajeev",
        "रंजन" to "Ranjan",
        "शंकर" to "Shankar",
        "उमा" to "Uma",
        "निज" to "Nij",
        "रास्ता" to "Rasta",
        "रोड" to "Road",
        "सड़क" to "Sadak",
        "नहर" to "Canal",
        "गली" to "Gali",
        "उत्तर" to "North",
        "दक्षिण" to "South",
        "पूर्व" to "East",
        "पश्चिम" to "West",
        "पुत्र" to "Son of",
        "पत्नी" to "Wife of",
        "पुत्री" to "Daughter of",
        "स्व०" to "Late",
        "स्व." to "Late",
        "श्री" to "Sri",
        "श्रीमती" to "Smt",
        "ग्राम" to "Gram",
        "गाँव" to "Village",
        "मौजा" to "Mauza",
        "अंचल" to "Anchal",
        "थाना" to "Thana",
        "जिला" to "District",
        "पोस्ट" to "PO",
        "पता" to "Address",
        "सं०" to "No.",
        "खाता" to "Khata",
        "खेसरा" to "Khesra",
        "रकबा" to "Rakba",
        "एकड़" to "Acre",
        "डिसमील" to "Decimal"
    )

    private val independentVowels = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee",
        'उ' to "u", 'ऊ' to "oo", 'ऋ' to "ri", 'ए' to "e",
        'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऍ' to "e"
    )

    private val consonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
        'क़' to "q", 'ख़' to "kh", 'ग़' to "gh", 'ज़' to "z",
        'ड़' to "r", 'ढ़' to "rh", 'फ़' to "f", 'ळ' to "l"
    )

    private val matras = mapOf(
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ॉ' to "o", 'ॅ' to "e"
    )

    fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    fun normalizeDigits(text: String): String =
        buildString(text.length) {
            for (ch in text) append(devanagariDigits[ch] ?: ch)
        }

    fun transliterateToEnglish(input: String): String {
        val raw = normalizeDigits(input).trim()
        if (raw.isEmpty() || !containsDevanagari(raw)) return raw

        var working = raw
        // Replace known dictionary words cleanly first
        for ((hi, en) in wordDictionary) {
            if (working.contains(hi)) {
                working = working.replace(hi, en)
            }
        }

        val out = StringBuilder()
        var i = 0
        while (i < working.length) {
            val ch = working[i]
            val indVowel = independentVowels[ch]
            val cons = consonants[ch]
            when {
                indVowel != null -> {
                    out.append(indVowel)
                    i++
                }
                cons != null -> {
                    out.append(cons)
                    val next = working.getOrNull(i + 1)
                    when {
                        next == '्' -> {
                            // Halant suppresses inherent vowel
                            i += 2
                        }
                        next != null && matras.containsKey(next) -> {
                            out.append(matras[next])
                            i += 2
                        }
                        next == 'ं' || next == 'ँ' -> {
                            out.append("an")
                            i += 2
                        }
                        next == 'ः' -> {
                            out.append("ah")
                            i += 2
                        }
                        next == null || next.isWhitespace() || !containsDevanagari(next.toString()) -> {
                            // Drop trailing schwa for natural Indian names (e.g., कमल -> Kamal, राम -> Ram)
                            i++
                        }
                        else -> {
                            out.append('a')
                            i++
                        }
                    }
                }
                ch == 'ं' || ch == 'ँ' -> {
                    out.append('n')
                    i++
                }
                ch == 'ः' -> {
                    out.append('h')
                    i++
                }
                ch == '्' || ch == '़' -> {
                    i++
                }
                ch == '।' || ch == '॥' -> {
                    out.append(", ")
                    i++
                }
                ch == '०' || ch == '॰' -> {
                    out.append('.')
                    i++
                }
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }

        return cleanupSpacesAndTitleCase(out.toString(), uppercase = false)
    }

    fun normalizeRelation(raw: String): String {
        val v = raw.trim().lowercase(Locale.ROOT)
        return when {
            v.isEmpty() -> ""
            v.contains("wife") || v.contains("w/o") || v.contains("पत्नी") -> "Wife of"
            v.contains("daughter") || v.contains("d/o") || v.contains("पुत्री") -> "Daughter of"
            v.contains("son") || v.contains("s/o") || v.contains("पुत्र") -> "Son of"
            else -> raw.trim()
        }
    }

    fun formatAddress(raw: String, uppercase: Boolean = false): String {
        if (raw.isBlank()) return ""
        var text = transliterateToEnglish(raw)
        text = text.replace(Regex("\\s+"), " ")
            .replace(Regex("\\bAT\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "AT- ")
            .replace(Regex("\\bP\\.?O\\.?\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "PO- ")
            .replace(Regex("\\bP\\.?S\\.?\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "PS- ")
            .replace(Regex("\\bDIST\\.?\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "DIST- ")
            .replace(Regex("\\bPIN\\s*(?:CODE)?\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE), "PIN- ")
            .replace(Regex("\\s*,\\s*,+"), ", ")
            .replace(Regex("\\s+,"), ",")
            .trim(' ', ',', '-')
        return if (uppercase) text.uppercase(Locale.ROOT) else text
    }

    private fun cleanupSpacesAndTitleCase(raw: String, uppercase: Boolean): String {
        val collapsed = raw.replace(Regex("\\s+"), " ").replace(Regex("\\s+,"), ",").trim()
        if (uppercase) return collapsed.uppercase(Locale.ROOT)
        val keepUpper = setOf("AT-", "PO-", "PS-", "DIST-", "PIN-", "PAN", "PO", "PS", "SRO")
        return collapsed.split(" ").joinToString(" ") { token ->
            val t = token.trim()
            when {
                t.isEmpty() -> ""
                t.uppercase(Locale.ROOT) in keepUpper -> t.uppercase(Locale.ROOT)
                t.all { it.isDigit() || it == '-' || it == '/' || it == '.' } -> t
                t.length <= 2 && t.all { it.isLetter() } -> t.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
                else -> t.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase() }
            }
        }
    }

    fun formatDeedForPortal(deed: RegisteredDeed, uppercaseNames: Boolean = true): RegisteredDeed {
        fun cleanName(s: String): String {
            val tr = transliterateToEnglish(s)
            return if (uppercaseNames) tr.uppercase(Locale.ROOT) else tr
        }
        val cleanedPlots = deed.parsedPlotRows().map { r ->
            r.copy(
                khataNumber = normalizeDigits(r.khataNumber).trim(),
                khesraNumber = normalizeDigits(r.khesraNumber).trim(),
                transactedAreaAcre = normalizeDigits(r.transactedAreaAcre).trim(),
                transactedAreaDecimal = normalizeDigits(r.transactedAreaDecimal).trim(),
                boundaryNorth = transliterateToEnglish(r.boundaryNorth),
                boundarySouth = transliterateToEnglish(r.boundarySouth),
                boundaryEast = transliterateToEnglish(r.boundaryEast),
                boundaryWest = transliterateToEnglish(r.boundaryWest)
            )
        }
        val cleanedBuyers = deed.parsedBuyers().map { p ->
            p.copy(
                name = cleanName(p.name),
                fatherOrSpouse = cleanName(p.fatherOrSpouse),
                relation = normalizeRelation(p.relation),
                pan = normalizeDigits(p.pan).trim().uppercase(Locale.ROOT),
                mobile = normalizeDigits(p.mobile).trim(),
                address = formatAddress(p.address, uppercase = uppercaseNames)
            )
        }
        val cleanedSellers = deed.parsedSellers().map { p ->
            p.copy(
                name = cleanName(p.name),
                fatherOrSpouse = cleanName(p.fatherOrSpouse),
                relation = normalizeRelation(p.relation),
                pan = normalizeDigits(p.pan).trim().uppercase(Locale.ROOT),
                address = formatAddress(p.address, uppercase = uppercaseNames)
            )
        }
        return deed.copy(
            buyerName = cleanName(deed.buyerName),
            buyerFatherOrSpouse = cleanName(deed.buyerFatherOrSpouse),
            buyerRelation = normalizeRelation(deed.buyerRelation),
            buyerAddress = formatAddress(deed.buyerAddress, uppercase = uppercaseNames),
            sellerName = cleanName(deed.sellerName),
            sellerFatherOrSpouse = cleanName(deed.sellerFatherOrSpouse),
            sellerAddress = formatAddress(deed.sellerAddress, uppercase = uppercaseNames),
            propertyAddress = formatAddress(deed.propertyAddress, uppercase = uppercaseNames),
            wardOrVillage = transliterateToEnglish(deed.wardOrVillage),
            tehsilOrTaluka = transliterateToEnglish(deed.tehsilOrTaluka),
            district = transliterateToEnglish(deed.district),
            state = transliterateToEnglish(deed.state),
            pinCode = normalizeDigits(deed.pinCode).trim(),
            boundaries = transliterateToEnglish(deed.boundaries),
            plotOrSurveyNumber = normalizeDigits(deed.plotOrSurveyNumber).trim(),
            khataOrGataNumber = normalizeDigits(deed.khataOrGataNumber).trim()
        ).withPlotRows(cleanedPlots)
            .let { updated ->
                if (cleanedBuyers.isNotEmpty() || cleanedSellers.isNotEmpty()) {
                    updated.withParties(cleanedBuyers, cleanedSellers)
                } else updated
            }
    }
}
