package com.example.data.parser

import com.example.core.PortalDateUtils
import com.example.domain.model.OfferDetail
import com.example.domain.model.OfferSummary
import com.example.domain.model.PublicInstitution
import com.example.domain.model.PublicVacancy
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SearchPageResult
import com.example.domain.model.SelectOption

object JsfParser {

    private val scriptRegex = Regex("""<script\b[^>]*>[\s\S]*?</script>""", RegexOption.IGNORE_CASE)
    private val styleRegex = Regex("""<style\b[^>]*>[\s\S]*?</style>""", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")

    private val entityMap = mapOf(
        "&nbsp;" to " ",
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&#39;" to "'",
        "&apos;" to "'",
        "&aacute;" to "á",
        "&eacute;" to "é",
        "&iacute;" to "í",
        "&oacute;" to "ó",
        "&uacute;" to "ú",
        "&ntilde;" to "ñ",
        "&Aacute;" to "Á",
        "&Eacute;" to "É",
        "&Iacute;" to "Í",
        "&Oacute;" to "Ó",
        "&Uacute;" to "Ú",
        "&Ntilde;" to "Ñ",
        "&uuml;" to "ü",
        "&Uuml;" to "Ü",
        "&iquest;" to "¿",
        "&iexcl;" to "¡",
        "&ndash;" to "–",
        "&mdash;" to "—"
    )

    fun decodeHtmlEntities(input: String): String {
        var result = input
        for ((entity, replacement) in entityMap) {
            if (result.contains(entity)) {
                result = result.replace(entity, replacement)
            }
        }
        result = Regex("""&#(\d+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.let { code ->
                if (code in 1..0x10FFFF) String(Character.toChars(code)) else ""
            } ?: ""
        }
        result = Regex("""&#x([0-9a-fA-F]+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull(16)?.let { code ->
                if (code in 1..0x10FFFF) String(Character.toChars(code)) else ""
            } ?: ""
        }
        return result
    }

    fun stripTags(raw: String): String {
        val noScript = scriptRegex.replace(raw, " ")
        val noStyle = styleRegex.replace(noScript, " ")
        val noTags = tagRegex.replace(noStyle, " ")
        val decoded = decodeHtmlEntities(noTags)
        return whitespaceRegex.replace(decoded, " ").trim()
    }

    fun extractHtmlViewState(html: String): String? {
        val m1 = Regex("""name=["']javax\.faces\.ViewState["'][^>]*value=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)
        if (m1 != null) return decodeHtmlEntities(m1.groupValues[1])
        val m2 = Regex("""value=["']([^"']+)["'][^>]*name=["']javax\.faces\.ViewState["']""", RegexOption.IGNORE_CASE)
            .find(html)
        return m2?.groupValues?.get(1)?.let(::decodeHtmlEntities)
    }

    fun extractAllUpdates(xml: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        val len = xml.length
        var cursor = 0
        while (cursor < len) {
            val openIdx = xml.indexOf("<update", cursor, ignoreCase = true)
            if (openIdx < 0) break
            // Ensure it's an <update> tag and not e.g. <updates>
            val afterTag = openIdx + 7
            if (afterTag >= len || (!xml[afterTag].isWhitespace() && xml[afterTag] != '>')) {
                cursor = afterTag
                continue
            }
            val tagEnd = xml.indexOf('>', afterTag)
            if (tagEnd < 0) break
            val attrs = xml.substring(afterTag, tagEnd)
            val id = extractAttrValue(attrs, "id")
            val closeIdx = xml.indexOf("</update>", tagEnd + 1, ignoreCase = true)
            if (closeIdx < 0) break
            if (!id.isNullOrBlank()) {
                val rawInner = xml.substring(tagEnd + 1, closeIdx)
                result += id to unwrapXmlCdata(rawInner)
            }
            cursor = closeIdx + 9
        }
        return result
    }

    private fun extractAttrValue(attrs: String, attrName: String): String? {
        val dq = Regex("""\b$attrName\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE).find(attrs)
        if (dq != null) return decodeHtmlEntities(dq.groupValues[1])
        val sq = Regex("""\b$attrName\s*=\s*'([^']*)'""", RegexOption.IGNORE_CASE).find(attrs)
        return sq?.groupValues?.get(1)?.let(::decodeHtmlEntities)
    }

    private fun unwrapXmlCdata(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.contains("<![CDATA[")) return raw
        val sb = StringBuilder(trimmed.length)
        var pos = 0
        while (pos < trimmed.length) {
            val start = trimmed.indexOf("<![CDATA[", pos)
            if (start < 0) {
                sb.append(trimmed, pos, trimmed.length)
                break
            }
            if (start > pos) {
                // Keep any non-whitespace literal text between CDATA sections
                val between = trimmed.substring(pos, start)
                if (between.isNotBlank()) sb.append(between)
            }
            val contentStart = start + 9
            val end = trimmed.indexOf("]]>", contentStart)
            if (end < 0) {
                sb.append(trimmed, contentStart, trimmed.length)
                break
            }
            sb.append(trimmed, contentStart, end)
            pos = end + 3
        }
        return sb.toString()
    }

    fun extractXmlViewState(xml: String): String? {
        return extractAllUpdates(xml)
            .firstOrNull { (id, _) -> id.contains("javax.faces.ViewState", ignoreCase = true) }
            ?.second
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    fun extractCdata(xml: String, updateId: String): String? {
        return extractAllUpdates(xml)
            .firstOrNull { (id, _) -> id == updateId }
            ?.second
    }

    fun hasXmlError(xml: String): Boolean {
        return xml.contains("severity:'error'", ignoreCase = true) ||
            xml.contains("severity:\"error\"", ignoreCase = true) ||
            xml.contains("<error-name>", ignoreCase = true)
    }

    fun extractGrowl(xml: String, fallback: String): String {
        val detail = extractJsObjectStringProp(xml, "detail")
        val summary = extractJsObjectStringProp(xml, "summary")
        if (!detail.isNullOrBlank()) return decodeHtmlEntities(detail)
        if (!summary.isNullOrBlank()) return decodeHtmlEntities(summary)

        val errMsgStart = xml.indexOf("<error-message>", ignoreCase = true)
        if (errMsgStart >= 0) {
            val errMsgEnd = xml.indexOf("</error-message>", errMsgStart + 15, ignoreCase = true)
            if (errMsgEnd > errMsgStart) {
                val cleaned = stripTags(unwrapXmlCdata(xml.substring(errMsgStart + 15, errMsgEnd)))
                if (cleaned.isNotBlank()) return cleaned
            }
        }

        val span = Regex("""<span\s+class=["'][^"']*ui-growl-title[^"']*["']>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.get(1)
        if (!span.isNullOrBlank()) {
            val cleaned = stripTags(span)
            if (cleaned.isNotBlank()) return cleaned
        }
        return fallback
    }

    private fun extractJsObjectStringProp(source: String, propName: String): String? {
        val propRegex = Regex("""\b$propName\s*:\s*(['"])""")
        val match = propRegex.find(source) ?: return null
        val quote = match.groupValues[1][0]
        val start = match.range.last + 1
        val sb = StringBuilder()
        var escaped = false
        for (i in start until source.length) {
            val ch = source[i]
            if (escaped) {
                sb.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == quote) {
                return sb.toString()
            } else {
                sb.append(ch)
            }
        }
        return null
    }

    fun parseSelectOptions(html: String, selectId: String): List<SelectOption> {
        val selectRegex = Regex(
            """<select\b[^>]*id=["']${Regex.escape(selectId)}["'][^>]*>([\s\S]*?)</select>""",
            RegexOption.IGNORE_CASE
        )
        val selectBlock = selectRegex.find(html)?.groupValues?.get(1) ?: return emptyList()
        val optionRegex = Regex("""<option\b([^>]*)>([\s\S]*?)</option>""", RegexOption.IGNORE_CASE)
        return optionRegex.findAll(selectBlock).mapNotNull { match ->
            val attrs = match.groupValues[1]
            val label = stripTags(match.groupValues[2])
            val valueMatch = Regex("""value=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(attrs)
            val value = decodeHtmlEntities(valueMatch?.groupValues?.get(1) ?: label)
            if (label.isBlank() && value.isBlank()) null
            else SelectOption(value = value, label = label)
        }.toList()
    }

    fun parseSearchCatalogs(html: String): SearchCatalogs {
        return SearchCatalogs(
            provinces = parseSelectOptions(html, "formBuscaOferta:provincia_input"),
            areas = parseSelectOptions(html, "formBuscaOferta:areaLaboral_input"),
            salaries = parseSelectOptions(html, "formBuscaOferta:remuneracion_input")
        )
    }

    fun extractPrivateSearchButtonId(html: String): String {
        val buttonRegex = Regex("""<button\b([^>]*)>([\s\S]*?)</button>""", RegexOption.IGNORE_CASE)
        buttonRegex.findAll(html).forEach { match ->
            val attrs = match.groupValues[1]
            val id = Regex("""\bid=["'](formBuscaOferta:[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1) ?: return@forEach
            val label = stripTags(match.groupValues[2])
            if (label.equals("Buscar", ignoreCase = true) || label.contains("Buscar", ignoreCase = true)) {
                return id
            }
        }

        val inputRegex = Regex("""<input\b([^>]*)>""", RegexOption.IGNORE_CASE)
        inputRegex.findAll(html).forEach { match ->
            val attrs = match.groupValues[1]
            val id = Regex("""\bid=["'](formBuscaOferta:[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1) ?: return@forEach
            val value = Regex("""\bvalue=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1).orEmpty()
            if (value.contains("Buscar", ignoreCase = true)) {
                return id
            }
        }

        return "formBuscaOferta:j_idt45"
    }

    fun extractPrivateNextPageButtonId(html: String): String {
        val elemRegex = Regex("""<(button|a)\b([^>]*)>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
        elemRegex.findAll(html).forEach { match ->
            val attrs = match.groupValues[2]
            val id = Regex("""\bid=["'](formBuscaOferta:[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.get(1) ?: return@forEach
            val label = stripTags(match.groupValues[3])
            if (label.contains("Siguiente", ignoreCase = true) || label == ">>" || label == "»") {
                return id
            }
        }
        return "formBuscaOferta:j_idt77"
    }

    fun hasPrivateSearchValidationError(xmlOrHtml: String): Boolean {
        if (hasXmlError(xmlOrHtml)) return true
        if (xmlOrHtml.contains("ViewExpiredException", ignoreCase = true)) return true
        if (xmlOrHtml.contains("<error-name>", ignoreCase = true)) return true
        if (xmlOrHtml.contains("ui-messages-error", ignoreCase = true)) return true
        if (xmlOrHtml.contains("ui-message-error", ignoreCase = true)) return true
        if (xmlOrHtml.contains("Validation Error", ignoreCase = true)) return true
        return false
    }

    /**
     * Verifies that the echoed filter controls inside `formBuscaOferta` actually reflect the
     * filters submitted by the client. When JSF aborts INVOKE_APPLICATION due to a stale
     * SelectOneMenu or ViewState mismatch, the portal silently echoes blank/previous controls
     * along with the default unfiltered 570+ offers.
     */
    fun verifyPrivateSearchFiltersApplied(htmlOrCdata: String, expected: SearchFilters): Boolean {
        fun readInputValue(fieldId: String): String? {
            val tag = Regex(
                """<input\b[^>]*\b(?:id|name)=["']${Regex.escape(fieldId)}["'][^>]*>""",
                RegexOption.IGNORE_CASE
            ).find(htmlOrCdata)?.value ?: return null
            val valueMatch = Regex("""\bvalue=["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)
            return decodeHtmlEntities(valueMatch?.groupValues?.get(1).orEmpty()).trim()
        }

        fun readSelectedOptionValue(selectId: String): String? {
            val selectBlock = Regex(
                """<select\b[^>]*\b(?:id|name)=["']${Regex.escape(selectId)}["'][^>]*>([\s\S]*?)</select>""",
                RegexOption.IGNORE_CASE
            ).find(htmlOrCdata)?.groupValues?.get(1) ?: return null
            val selectedOpt = Regex(
                """<option\b([^>]*\bselected(?:\s*=\s*["']selected["'])?[^>]*)>""",
                RegexOption.IGNORE_CASE
            ).find(selectBlock)?.groupValues?.get(1) ?: return "-1"
            return Regex("""\bvalue=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(selectedOpt)?.groupValues?.get(1)?.let(::decodeHtmlEntities)?.trim() ?: "-1"
        }

        val expectedVacante = expected.vacante.trim()
        if (expectedVacante.isNotBlank()) {
            val echoed = readInputValue("formBuscaOferta:vacante")
            if (echoed != null && !echoed.equals(expectedVacante, ignoreCase = true)) return false
        }

        val expectedCode = expected.ofertaNumero.trim()
        if (expectedCode.isNotBlank()) {
            val echoed = readInputValue("formBuscaOferta:ofertaNumero")
            if (echoed != null && !echoed.equals(expectedCode, ignoreCase = true)) return false
        }

        if (expected.provincia != "-1") {
            val echoed = readSelectedOptionValue("formBuscaOferta:provincia_input")
            if (echoed != null && echoed != expected.provincia) return false
        }

        if (expected.ciudad != "-1") {
            val echoed = readSelectedOptionValue("formBuscaOferta:ciudad_input")
            if (echoed != null && echoed != expected.ciudad) return false
        }

        if (expected.area != "-1") {
            val echoed = readSelectedOptionValue("formBuscaOferta:areaLaboral_input")
            if (echoed != null && echoed != expected.area) return false
        }

        if (expected.remuneracion != "-1") {
            val echoed = readSelectedOptionValue("formBuscaOferta:remuneracion_input")
            if (echoed != null && echoed != expected.remuneracion) return false
        }

        return true
    }

    fun parsePrivateSearchResult(htmlOrCdata: String): SearchPageResult {
        val plainAll = stripTags(htmlOrCdata)
        val currentPage = Regex("""Pag\.\s*actual\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(plainAll)?.groupValues?.get(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val totalPages = Regex("""Total\s*p[aá]ginas\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(plainAll)?.groupValues?.get(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        val fieldsetRegex = Regex(
            """<fieldset\b[^>]*id=["']formBuscaOferta:listResult:(\d+):[^"']*["'][^>]*>([\s\S]*?)</fieldset>""",
            RegexOption.IGNORE_CASE
        )
        val offers = fieldsetRegex.findAll(htmlOrCdata).map { match ->
            val index = match.groupValues[1].toIntOrNull() ?: 0
            val block = match.groupValues[2]

            val rawCompany = Regex("""<legend\b[^>]*>([\s\S]*?)</legend>""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.get(1)?.let(::stripTags).orEmpty()

            val rawTitle = Regex("""<span\b[^>]*class=["'][^"']*subTitle[^"']*["'][^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.get(1)?.let(::stripTags).orEmpty()

            val contentHtml = Regex(
                """<div\b[^>]*class=["'][^"']*ui-fieldset-content[^"']*["'][^>]*>([\s\S]*?)</div>""",
                RegexOption.IGNORE_CASE
            ).find(block)?.groupValues?.get(1) ?: block

            val lines = extractContentLines(contentHtml)
            val joinedLines = lines.joinToString("\n")
            val code = Regex("""OFERTA-\d+-\d+""").find(joinedLines)?.value
                ?: Regex("""OFERTA-\d+-\d+""").find(stripTags(block))?.value.orEmpty()

            val salaryLineIndex = lines.indexOfFirst {
                Regex("""Remuneraci[oó]n\s*:""", RegexOption.IGNORE_CASE).containsMatchIn(it)
            }
            val rawSalary = if (salaryLineIndex >= 0) {
                lines[salaryLineIndex]
                    .replace(Regex("""^.*?Remuneraci[oó]n\s*:\s*""", RegexOption.IGNORE_CASE), "")
                    .trim()
            } else {
                lines.firstOrNull { line ->
                    line.contains("$") && !Regex("""HACE\s*:""", RegexOption.IGNORE_CASE).containsMatchIn(line)
                }?.let { line ->
                    Regex("""M[aá]s\s+de\s+\$\s*[\d.,]+|\$\s*[\d.,]+(?:\s*-\s*\$?\s*[\d.,]+)?""", RegexOption.IGNORE_CASE)
                        .find(line)?.value
                }.orEmpty()
            }

            val haceRegex = Regex("""HACE\s*:\s*(\d+)\s*D[IÍ]AS?""", RegexOption.IGNORE_CASE)
            val haceLine = lines.firstOrNull { haceRegex.containsMatchIn(it) }
            val haceMatch = haceLine?.let { haceRegex.find(it) }
            val daysAgo = haceMatch?.groupValues?.get(1)?.toIntOrNull()

            val rawLocation = when {
                haceLine != null && haceMatch != null -> {
                    haceLine.substring(0, haceMatch.range.first)
                        .replace(Regex("""^(?:Lugar|Ubicaci[oó]n|Provincia|Ciudad)\s*:\s*""", RegexOption.IGNORE_CASE), "")
                        .trim()
                }
                salaryLineIndex >= 0 && salaryLineIndex + 1 < lines.size -> {
                    lines[salaryLineIndex + 1]
                        .takeUnless { it.startsWith("OFERTA-", ignoreCase = true) }
                        .orEmpty()
                }
                else -> ""
            }

            val actionId = Regex("""mojarra\.jsfcljs\([^,]+,\s*\{\s*['"]([^'"]+)['"]\s*:\s*['"]\1['"]""")
                .find(block)?.groupValues?.get(1)
                ?: Regex("""id=["'](formBuscaOferta:listResult:$index:[^"']+)["']""")
                    .find(block)?.groupValues?.get(1)
                ?: "formBuscaOferta:listResult:$index:j_idt70"

            OfferSummary(
                index = index,
                actionId = actionId,
                code = code,
                title = com.example.core.PortalTextFormatter.formatTitle(rawTitle.ifBlank { code }),
                company = com.example.core.PortalTextFormatter.formatCompany(rawCompany),
                salaryRange = com.example.core.PortalTextFormatter.formatSalary(rawSalary),
                location = com.example.core.PortalTextFormatter.formatLocation(rawLocation),
                daysAgo = daysAgo,
                sourcePage = currentPage
            )
        }.toList()

        val totalRecords = Regex("""Total\s*:\s*([\d.,]+)\s*registro""", RegexOption.IGNORE_CASE)
            .find(plainAll)?.groupValues?.get(1)
            ?.replace(".", "")
            ?.replace(",", "")
            ?.toIntOrNull() ?: offers.size

        return SearchPageResult(
            offers = offers,
            totalRecords = totalRecords,
            currentPage = currentPage,
            totalPages = totalPages
        )
    }

    private fun extractContentLines(contentHtml: String): List<String> {
        val withoutScripts = scriptRegex.replace(contentHtml, "")
        val withoutStyles = styleRegex.replace(withoutScripts, "")
        val withoutLinks = Regex("""<a\b[^>]*>[\s\S]*?</a>""", RegexOption.IGNORE_CASE)
            .replace(withoutStyles, "")
        val withNewlines = Regex("""<\s*br\s*/?\s*>|</\s*(?:tr|div|p|li|legend)\s*>""", RegexOption.IGNORE_CASE)
            .replace(withoutLinks, "\n")
        return withNewlines.split('\n')
            .map { line ->
                val noTags = tagRegex.replace(line, " ")
                val decoded = decodeHtmlEntities(noTags)
                whitespaceRegex.replace(decoded, " ").trim()
            }
            .filter { it.isNotBlank() }
    }

    fun parseOfferDetail(idOfeLab: String, url: String, html: String): OfferDetail {
        val fields = linkedMapOf<String, String>()
        val rowRegex = Regex(
            """<td\b[^>]*class=["'][^"']*form-label[^"']*["'][^>]*>([\s\S]*?)</td>\s*<td\b[^>]*class=["'][^"']*form-input[^"']*["'][^>]*>([\s\S]*?)</td>""",
            RegexOption.IGNORE_CASE
        )
        val selectedOptionRegex = Regex(
            """<option\b[^>]*\bselected(?:\s*=\s*["']selected["'])?[^>]*>([\s\S]*?)</option>""",
            RegexOption.IGNORE_CASE
        )

        rowRegex.findAll(html).forEach { match ->
            val label = stripTags(match.groupValues[1])
                .trimStart('*', ' ')
                .trimEnd(':', ' ')
                .trim()
            if (label.isBlank()) return@forEach

            val inputHtml = match.groupValues[2]
            val rawValue = when {
                inputHtml.contains("<select", ignoreCase = true) -> {
                    // Never fall back to stripTags(inputHtml): unselected PrimeFaces selects list every option twice
                    selectedOptionRegex.find(inputHtml)?.groupValues?.get(1)?.let(::stripTags).orEmpty()
                }
                inputHtml.contains("<textarea", ignoreCase = true) -> {
                    Regex("""<textarea\b[^>]*>([\s\S]*?)</textarea>""", RegexOption.IGNORE_CASE)
                        .find(inputHtml)?.groupValues?.get(1)?.let(::stripTags).orEmpty()
                }
                inputHtml.contains("<input", ignoreCase = true) -> {
                    Regex("""value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                        .find(inputHtml)?.groupValues?.get(1)?.let(::decodeHtmlEntities).orEmpty()
                }
                else -> stripTags(inputHtml)
            }.trim()

            fields[label] = rawValue.ifBlank { "No especificado" }
        }

        // Also parse lower "Experiencia y Capacitación" ui-datalist blocks (Area Capacitación / Area Experiencia)
        val datalistSectionRegex = Regex(
            """<tr\b[^>]*>\s*((?:<td\b[^>]*>\s*<label\b[^>]*subTitle[^>]*>[\s\S]*?</label>\s*</td>\s*)+)</tr>\s*<tr\b[^>]*>\s*((?:<td\b[^>]*>[\s\S]*?ui-datalist[\s\S]*?</td>\s*)+)</tr>""",
            RegexOption.IGNORE_CASE
        )
        datalistSectionRegex.findAll(html).forEach { secMatch ->
            val headerLabels = Regex("""<label\b[^>]*>([\s\S]*?)</label>""", RegexOption.IGNORE_CASE)
                .findAll(secMatch.groupValues[1])
                .map { stripTags(it.groupValues[1]).trimStart('*', ' ').trimEnd(':', ' ').trim() }
                .toList()
            val listCells = Regex("""<td\b[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
                .findAll(secMatch.groupValues[2])
                .map { it.groupValues[1] }
                .toList()

            headerLabels.forEachIndexed { idx, headerLabel ->
                if (headerLabel.isBlank() || idx >= listCells.size) return@forEachIndexed
                val cellHtml = listCells[idx]
                val items = Regex("""<li\b[^>]*class=["'][^"']*ui-datalist-item[^"']*["'][^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
                    .findAll(cellHtml)
                    .map { stripTags(it.groupValues[1]) }
                    .filter { it.isNotBlank() && !it.equals("No records found.", ignoreCase = true) }
                    .toList()
                fields[headerLabel] = if (items.isEmpty()) "No especificado" else items.joinToString(" · ")
            }
        }

        val code = fields.entries.firstOrNull { (k, _) ->
            k.contains("código", ignoreCase = true) || k.contains("oferta", ignoreCase = true)
        }?.value?.takeUnless { it == "No especificado" }
            ?: Regex("""OFERTA-\d+-\d+""").find(html)?.value.orEmpty()

        val endDate = fields.entries.firstOrNull { (k, _) ->
            k.contains("finalización", ignoreCase = true) || k.contains("finalizacion", ignoreCase = true)
        }?.value?.takeUnless { it == "No especificado" }

        val expired = PortalDateUtils.isOfferExpired(endDate)
        return OfferDetail(
            idOfeLab = idOfeLab,
            url = url,
            code = code,
            active = !expired,
            expired = expired,
            notFound = false,
            fields = fields
        )
    }

    fun parsePublicInstitutions(htmlOrCdata: String): Pair<List<PublicInstitution>, Pair<Int, Int>> {
        val tbody = Regex(
            """<tbody\b[^>]*id=["']formBuscaPublica:itemsTable_data["'][^>]*>([\s\S]*?)</tbody>""",
            RegexOption.IGNORE_CASE
        ).find(htmlOrCdata)?.groupValues?.get(1) ?: ""

        val rows = Regex("""<tr\b([^>]*)>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
            .findAll(tbody).mapIndexedNotNull { idx, trMatch ->
                val trContent = trMatch.groupValues[2]
                if (trContent.contains("No se encontraron", ignoreCase = true) ||
                    trContent.contains("ui-datatable-empty-message", ignoreCase = true)
                ) return@mapIndexedNotNull null

                val cells = Regex("""<td\b[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
                    .findAll(trContent).map { it.groupValues[1] }.toList()
                if (cells.isEmpty()) return@mapIndexedNotNull null

                val name = stripTags(cells.getOrElse(0) { "" })
                val vacanciesLabel = stripTags(cells.getOrElse(1) { "" })
                val vacanciesCount = Regex("""\d+""").find(vacanciesLabel)?.value?.toIntOrNull() ?: 0
                val email = stripTags(cells.getOrElse(2) { "" })
                val phone = stripTags(cells.getOrElse(3) { "" })

                val actionId = Regex("""id=["'](formBuscaPublica:itemsTable:\d+:[^"']+)["']""")
                    .find(trContent)?.groupValues?.get(1)
                    ?: Regex("""PrimeFaces\.ab\(\{[^}]*s\s*:\s*["']([^"']+)["']""")
                        .find(trContent)?.groupValues?.get(1)
                    ?: "formBuscaPublica:itemsTable:$idx:j_idt33"

                PublicInstitution(
                    index = idx,
                    actionId = actionId,
                    name = name,
                    vacanciesLabel = vacanciesLabel.ifBlank { "$vacanciesCount" },
                    vacanciesCount = vacanciesCount,
                    email = email,
                    phone = phone
                )
            }.toList()

        val pageMatch = Regex("""\((\d+)\s+of\s+(\d+)\)""", RegexOption.IGNORE_CASE).find(htmlOrCdata)
        val currentPage = pageMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val totalPages = pageMatch?.groupValues?.get(2)?.toIntOrNull() ?: 1
        return rows to (currentPage to totalPages.coerceAtLeast(1))
    }

    fun parsePublicVacancies(htmlOrCdata: String): Pair<List<PublicVacancy>, Pair<Int, Int>> {
        val tbody = Regex(
            """<tbody\b[^>]*id=["']vacantesMpForm:vacantesTableMp_data["'][^>]*>([\s\S]*?)</tbody>""",
            RegexOption.IGNORE_CASE
        ).find(htmlOrCdata)?.groupValues?.get(1) ?: ""

        val vacancies = Regex("""<tr\b[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
            .findAll(tbody).mapIndexedNotNull { idx, trMatch ->
                val trContent = trMatch.groupValues[1]
                if (trContent.contains("ui-datatable-empty-message", ignoreCase = true)) {
                    return@mapIndexedNotNull null
                }
                val cells = Regex("""<td\b[^>]*>([\s\S]*?)</td>""", RegexOption.IGNORE_CASE)
                    .findAll(trContent).map { it.groupValues[1] }.toList()
                if (cells.size < 4) return@mapIndexedNotNull null

                val pdfActionId = Regex("""id=["'](vacantesMpForm:vacantesTableMp:\d+:[^"']+)["']""")
                    .findAll(trContent)
                    .map { it.groupValues[1] }
                    .firstOrNull { !it.endsWith("j_idt118") && !it.endsWith("j_idt119") }
                    ?: "vacantesMpForm:vacantesTableMp:$idx:j_idt70"

                PublicVacancy(
                    index = idx,
                    code = stripTags(cells.getOrElse(0) { "" }),
                    title = stripTags(cells.getOrElse(1) { "" }),
                    vacancies = stripTags(cells.getOrElse(2) { "" }),
                    rmu = stripTags(cells.getOrElse(3) { "" }),
                    location = stripTags(cells.getOrElse(4) { "" }),
                    pdfActionId = pdfActionId,
                    stage = stripTags(cells.lastOrNull() ?: "")
                )
            }.toList()

        val pageMatch = Regex("""\((\d+)\s+of\s+(\d+)\)""", RegexOption.IGNORE_CASE).find(htmlOrCdata)
        val currentPage = pageMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val totalPages = pageMatch?.groupValues?.get(2)?.toIntOrNull() ?: 1
        return vacancies to (currentPage to totalPages.coerceAtLeast(1))
    }
}
