package com.example.core

import com.example.domain.model.OfferSummary
import java.util.Locale

/**
 * Formats official portal text (which arrives in ALL CAPS from encuentraempleo.trabajo.gob.ec)
 * into clean, readable Spanish Title Case while preserving corporate suffixes, acronyms,
 * and the official "Provincia - Cantón" location format.
 */
object PortalTextFormatter {

    private val spanishLocale = Locale("es", "EC")
    private val whitespaceRegex = Regex("""\s+""")

    private val lowercaseConnectors = setOf(
        "a", "al", "con", "de", "del", "e", "el", "en",
        "la", "las", "lo", "los", "o", "para", "por",
        "sin", "u", "y"
    )

    private val preservedAcronyms = setOf(
        "S.A.", "S.A.S.", "C.A.", "C.LTDA.", "CIA.", "CÍA.", "LTDA.",
        "EP", "E.P.", "ACESS", "IESS", "SRI", "TI", "IT", "RRHH", "MP",
        "SST", "SSO", "QA", "UI", "UX", "B2B", "B2C", "CEO", "CFO", "CTO",
        "ERP", "CRM", "CNC", "ISO", "BI", "SAP", "SQL", "GPS", "VIP",
        "ONG", "GAD", "CEE", "JG", "MRL", "MDT", "SNAI", "MSP", "SERCOP",
        "SENESCYT", "I+D", "PVC", "HVAC", "LED", "II", "III", "IV", "VI"
    )

    private val salaryExtractRegex = Regex(
        """^(M[aá]s\s+de\s+\$\s*[\d.,]+|\$\s*[\d.,]+(?:\s*-\s*\$?\s*[\d.,]+)?|A\s+convenir|Confidencial)(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private val embeddedSalaryRegex = Regex(
        """(?:Remuneraci[oó]n|ci[oó]n)?\s*:?\s*(?:M[aá]s\s+de\s+\$\s*[\d.,]+|\$\s*[\d.,]+(?:\s*-\s*\$?\s*[\d.,]+)?)\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )

    fun formatCompany(raw: String): String {
        val cleaned = normalizeSpacing(raw)
            .replace(Regex("""\s+-\s*([A-ZÁÉÍÓÚÑ]{2,})$"""), " - $1")
        if (cleaned.isBlank()) return "Empresa confidencial"
        return toSmartSpanishTitleCase(cleaned)
    }

    fun formatTitle(raw: String): String {
        val cleaned = normalizeSpacing(raw)
            .trimEnd('*', ' ')
            .replace(Regex("""(\p{L})\s*/\s*(\p{L})"""), "$1 / $2")
        if (cleaned.isBlank()) return "Oferta laboral"
        return toSmartSpanishTitleCase(cleaned)
    }

    fun toDisplayUppercase(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return trimmed
        return trimmed.uppercase(spanishLocale)
    }

    fun formatLocation(raw: String): String {
        val cleaned = normalizeSpacing(raw)
            .trim(' ', '-', '|', '•', ',')
        if (cleaned.isBlank()) return "Ecuador"
        val segments = cleaned.split(Regex("""\s*-\s*"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (segments.isEmpty()) return "Ecuador"
        return segments.joinToString(" - ") { toSmartSpanishTitleCase(it) }
    }

    fun formatSalary(raw: String): String {
        val stripped = normalizeSpacing(raw)
            .replace(Regex("""^Remuneraci[oó]n\s*:\s*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\$\s+(\d)""")) { "\$${it.groupValues[1]}" }
            .replace(Regex("""\s*-\s*"""), " - ")
            .trim(' ', ',', ';')
        if (stripped.isBlank()) return "A convenir"
        return if (stripped.equals("a convenir", ignoreCase = true)) {
            "A convenir"
        } else {
            stripped
        }
    }

    /**
     * Repairs legacy OfferSummary entries persisted before the structured line-based parser
     * (where salaryRange and location could have been merged or repeated).
     */
    fun sanitizeLegacyOffer(offer: OfferSummary): OfferSummary {
        var salary = normalizeSpacing(offer.salaryRange)
        var location = normalizeSpacing(offer.location)
        var recoveredLocation = ""

        val salaryMatch = salaryExtractRegex.find(salary)
        if (salaryMatch != null) {
            val pureSalary = salaryMatch.groupValues[1].trim()
            val trailing = salaryMatch.groupValues[2].trim(' ', '-', '|', '•', ',')
            if (trailing.any { it.isLetter() }) {
                salary = pureSalary
                recoveredLocation = trailing
            }
        }

        val locationLooksCorrupted = location.contains("$") ||
            location.contains("Remuneraci", ignoreCase = true) ||
            location.contains("ci\u00f3n:", ignoreCase = true) ||
            location.contains("cion:", ignoreCase = true)

        if (locationLooksCorrupted) {
            location = recoveredLocation.ifBlank {
                embeddedSalaryRegex.find(location)?.groupValues?.get(1)?.trim().orEmpty()
            }
        } else if (location.isBlank() && recoveredLocation.isNotBlank()) {
            location = recoveredLocation
        }

        return offer.copy(
            company = formatCompany(offer.company),
            title = formatTitle(offer.title),
            salaryRange = formatSalary(salary),
            location = formatLocation(location)
        )
    }

    fun toSmartSpanishTitleCase(input: String): String {
        val normalized = normalizeSpacing(input)
        if (normalized.isBlank()) return ""

        val tokens = normalized.split(" ")
        val result = StringBuilder(normalized.length)
        var isPhraseStart = true

        tokens.forEachIndexed { index, token ->
            if (index > 0) result.append(' ')
            if (token == "-" || token == "/" || token == "|") {
                result.append(token)
                isPhraseStart = true
            } else {
                result.append(formatToken(token, forceCapitalize = isPhraseStart))
                isPhraseStart = token.endsWith("-") || token.endsWith("/") || token.endsWith(":")
            }
        }
        return result.toString()
    }

    private fun formatToken(token: String, forceCapitalize: Boolean): String {
        if (token.isEmpty()) return token

        // Preserve hyphenated words by formatting each sub-part independently
        if (token.contains('-') && token.length > 1) {
            return token.split('-').mapIndexed { idx, part ->
                if (part.isEmpty()) "" else formatSimpleWord(part, forceCapitalize = forceCapitalize || idx > 0)
            }.joinToString("-")
        }

        return formatSimpleWord(token, forceCapitalize)
    }

    private fun formatSimpleWord(word: String, forceCapitalize: Boolean): String {
        val leadingPunct = word.takeWhile { !it.isLetterOrDigit() }
        val trailingPunct = word.takeLastWhile { !it.isLetterOrDigit() }
        val coreEnd = (word.length - trailingPunct.length).coerceAtLeast(leadingPunct.length)
        val core = word.substring(leadingPunct.length, coreEnd)
        if (core.isEmpty()) return word

        val coreWithTrailingDot = if (trailingPunct.startsWith(".")) "$core." else core
        val upperWithDot = coreWithTrailingDot.uppercase(spanishLocale)
        val upperCore = core.uppercase(spanishLocale)

        // Check known acronyms / corporate suffixes (e.g. S.A., C.A., ACESS, MP, JG)
        if (upperWithDot in preservedAcronyms) {
            val restTrailing = if (trailingPunct.startsWith(".")) trailingPunct.drop(1) else trailingPunct
            return leadingPunct + upperWithDot + restTrailing
        }
        if (upperCore in preservedAcronyms) {
            return leadingPunct + upperCore + trailingPunct
        }
        // Preserve dotted abbreviations like "S.A.", "C.A.", "U.E."
        if (Regex("""^(?:\p{L}\.){2,}$""").matches(upperWithDot)) {
            val restTrailing = if (trailingPunct.startsWith(".")) trailingPunct.drop(1) else trailingPunct
            return leadingPunct + upperWithDot + restTrailing
        }

        val lower = core.lowercase(spanishLocale)
        val formattedCore = if (!forceCapitalize && leadingPunct.isEmpty() && lower in lowercaseConnectors) {
            lower
        } else {
            lower.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(spanishLocale) else ch.toString()
            }
        }
        return leadingPunct + formattedCore + trailingPunct
    }

    private fun normalizeSpacing(raw: String): String =
        whitespaceRegex.replace(raw, " ").trim()
}
