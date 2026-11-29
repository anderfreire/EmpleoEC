package com.example

import com.example.core.PortalDateUtils
import com.example.data.parser.JsfParser
import com.example.data.repository.JobsRepositoryImpl
import com.example.domain.model.PublicInstitution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class JsfParserTest {

    @Test
    fun stripTags_removesScriptsStylesAndDecodesEntities() {
        val raw = """
            <div>Hola &amp; bienvenido<script>alert('x')</script><style>.a{color:red}</style> <b>Quito</b></div>
        """.trimIndent()
        assertEquals("Hola & bienvenido Quito", JsfParser.stripTags(raw))
    }

    @Test
    fun isOfferExpired_respects235959EcuadorTime() {
        val tz = TimeZone.getTimeZone("GMT-05:00")
        val beforeMidnight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 20, 23, 59, 0)
        }.timeInMillis
        val afterMidnight = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 21, 0, 0, 5)
        }.timeInMillis

        assertFalse(PortalDateUtils.isOfferExpired("20-nov-2026", beforeMidnight))
        assertTrue(PortalDateUtils.isOfferExpired("20-nov-2026", afterMidnight))
    }

    @Test
    fun extractViewState_readsHtmlAndXmlCdata() {
        val html = """<input type="hidden" name="javax.faces.ViewState" id="j_id1:javax.faces.ViewState:0" value="123456:7890" />"""
        assertEquals("123456:7890", JsfParser.extractHtmlViewState(html))

        val xml = """<partial-response><changes><update id="j_id1:javax.faces.ViewState:0"><![CDATA[9999:1111]]></update></changes></partial-response>"""
        assertEquals("9999:1111", JsfParser.extractXmlViewState(xml))
    }

    @Test
    fun filterActivePublicPage_hidesAllWhenZeroVacanciesAndCapsPagination() {
        val allEmpty = listOf(
            PublicInstitution(index = 0, name = "Ministerio A", vacanciesCount = 0),
            PublicInstitution(index = 1, name = "Ministerio B", vacanciesCount = 0)
        )
        val result = JobsRepositoryImpl.filterActivePublicPage(allEmpty, currentPage = 1, portalTotalPages = 10)
        assertTrue(result.institutions.isEmpty())
        assertEquals(1, result.totalPages)
    }

    @Test
    fun filterActivePublicPage_filtersZeroVacanciesSortsDescAndCapsTailPage() {
        val mixed = listOf(
            PublicInstitution(index = 0, name = "Inst A", vacanciesCount = 2),
            PublicInstitution(index = 1, name = "Inst B", vacanciesCount = 5),
            PublicInstitution(index = 2, name = "Inst C", vacanciesCount = 0),
            PublicInstitution(index = 3, name = "Inst D", vacanciesCount = 0),
            PublicInstitution(index = 4, name = "Inst E", vacanciesCount = 0)
        )
        val result = JobsRepositoryImpl.filterActivePublicPage(mixed, currentPage = 2, portalTotalPages = 15)
        assertEquals(listOf("Inst B", "Inst A"), result.institutions.map { it.name })
        assertEquals(2, result.totalPages)
    }

    @Test
    fun filterActivePublicPage_keepsPortalTotalPagesWhenFullActivePage() {
        val fullActive = (1..5).map { i ->
            PublicInstitution(index = i, name = "Inst $i", vacanciesCount = i)
        }
        val result = JobsRepositoryImpl.filterActivePublicPage(fullActive, currentPage = 1, portalTotalPages = 8)
        assertEquals(5, result.institutions.size)
        assertEquals(5, result.institutions.first().vacanciesCount)
        assertEquals(8, result.totalPages)
    }

    @Test
    fun parsePrivateSearchResult_separatesSalaryAndLocationCleanlyAcrossBothPortalVariants() {
        val realPortalHtml = """
            <fieldset id="formBuscaOferta:listResult:0:j_idt61" class="ui-fieldset">
              <legend class="ui-fieldset-legend">IMPORTANTE EMPRESA</legend>
              <div class="ui-fieldset-content">
                <span class="subTitle">TRABAJADOR ACUICOLA</span> <br />
                <span style="font-weight: bold">OFERTA-00064396-2026</span><br /><br />
                Remuneración: ${'$'}470 - ${'$'}500<br />
                EL ORO - MACHALA    HACE: 1 DIAS<br />
                <script type="text/javascript" src="/socioEmpleo-war/javax.faces.resource/jsf.js.jsf"></script>
                <a href="#" onclick="mojarra.jsfcljs(document.getElementById('formBuscaOferta'),{'formBuscaOferta:listResult:0:j_idt70':'formBuscaOferta:listResult:0:j_idt70'},'');return false">Ver toda la oferta &gt;&gt;</a>
              </div>
            </fieldset>
            <fieldset id="formBuscaOferta:listResult:1:j_idt48" class="ui-fieldset">
              <legend class="ui-fieldset-legend">CONDUTO ECUADOR S.A.</legend>
              <div class="ui-fieldset-content">
                <span class="subTitle">SUPERVISOR DE PROCESOS PRODUCTIVOS/ MP MECANICO *</span> <br />
                <table><tbody><tr><td><span style="font-weight: bold">OFERTA-00064402-2026</span></td><td></td></tr></tbody></table><br /><br />
                Remuneración: ${'$'}1001 - ${'$'}1500<br />
                ORELLANA - LA JOYA DE LOS SACHAS    HACE: 4 DIAS<br />
                <a href="#" onclick="mojarra.jsfcljs(document.getElementById('formBuscaOferta'),{'formBuscaOferta:listResult:1:j_idt60':'formBuscaOferta:listResult:1:j_idt60'},'');return false">Ver toda la oferta &gt;&gt;</a>
              </div>
            </fieldset>
            <fieldset id="formBuscaOferta:listResult:2:j_idt48" class="ui-fieldset">
              <legend class="ui-fieldset-legend">AGENCIA DE ASEGURAMIENTO DE LA CALIDAD -ACESS</legend>
              <div class="ui-fieldset-content">
                <span class="subTitle">ODONTÓLOGO GENERAL 2</span> <br />
                <table><tbody><tr><td><span style="font-weight: bold">OFERTA-00064409-2026</span></td><td></td></tr></tbody></table><br /><br />
                Remuneración: Más de ${'$'} 5001<br />
                PASTAZA - PASTAZA    HACE: 0 DIAS<br />
                <a href="#" onclick="mojarra.jsfcljs(document.getElementById('formBuscaOferta'),{'formBuscaOferta:listResult:2:j_idt60':'formBuscaOferta:listResult:2:j_idt60'},'');return false">Ver toda la oferta &gt;&gt;</a>
              </div>
            </fieldset>
            <td>Total: 668 registros, </td><td>Pag. actual: 2, </td><td>Total páginas: 134</td>
        """.trimIndent()

        val result = JsfParser.parsePrivateSearchResult(realPortalHtml)
        assertEquals(668, result.totalRecords)
        assertEquals(2, result.currentPage)
        assertEquals(134, result.totalPages)
        assertEquals(3, result.offers.size)

        val first = result.offers[0]
        assertEquals("Importante Empresa", first.company)
        assertEquals("Trabajador Acuicola", first.title)
        assertEquals("OFERTA-00064396-2026", first.code)
        assertEquals("${'$'}470 - ${'$'}500", first.salaryRange)
        assertEquals("El Oro - Machala", first.location)
        assertEquals(1, first.daysAgo)
        assertEquals(2, first.sourcePage)
        assertEquals("formBuscaOferta:listResult:0:j_idt70", first.actionId)

        val second = result.offers[1]
        assertEquals("Conduto Ecuador S.A.", second.company)
        assertEquals("Supervisor de Procesos Productivos / MP Mecanico", second.title)
        assertEquals("${'$'}1001 - ${'$'}1500", second.salaryRange)
        assertEquals("Orellana - La Joya de los Sachas", second.location)
        assertEquals(4, second.daysAgo)
        assertEquals(2, second.sourcePage)
        assertEquals("formBuscaOferta:listResult:1:j_idt60", second.actionId)

        val third = result.offers[2]
        assertEquals("Agencia de Aseguramiento de la Calidad - ACESS", third.company)
        assertEquals("Odontólogo General 2", third.title)
        assertEquals("Más de ${'$'}5001", third.salaryRange)
        assertEquals("Pastaza - Pastaza", third.location)
        assertEquals(0, third.daysAgo)
        assertEquals(2, third.sourcePage)
    }

    @Test
    fun sanitizeLegacyOffer_repairsCorruptedMergedSalaryAndLocation() {
        val corrupted = com.example.domain.model.OfferSummary(
            index = 0,
            code = "OFERTA-00064396-2026",
            company = "CONDUTO ECUADOR S.A.",
            title = "AUXILIAR DE SERVICIO GENERAL *",
            salaryRange = "${'$'}470 - ${'$'}500 EL ORO - MACHALA",
            location = "ción: ${'$'}470 - ${'$'}500 EL ORO - MACHALA",
            daysAgo = 1
        )
        val clean = com.example.core.PortalTextFormatter.sanitizeLegacyOffer(corrupted)
        assertEquals("Conduto Ecuador S.A.", clean.company)
        assertEquals("Auxiliar de Servicio General", clean.title)
        assertEquals("${'$'}470 - ${'$'}500", clean.salaryRange)
        assertEquals("El Oro - Machala", clean.location)
    }

    @Test
    fun mergeUniqueOffers_preservesOrderAndDeduplicatesAcrossPages() {
        val page1 = listOf(
            com.example.domain.model.OfferSummary(index = 0, code = "OFERTA-1-2026", title = "Cargo 1", sourcePage = 1),
            com.example.domain.model.OfferSummary(index = 1, code = "OFERTA-2-2026", title = "Cargo 2", sourcePage = 1)
        )
        val page2 = listOf(
            com.example.domain.model.OfferSummary(index = 0, code = "OFERTA-2-2026", title = "Cargo 2", sourcePage = 2),
            com.example.domain.model.OfferSummary(index = 1, code = "OFERTA-3-2026", title = "Cargo 3", sourcePage = 2)
        )
        val merged = com.example.ui.screens.jobs.JobsViewModel.mergeUniqueOffers(page1, page2)
        assertEquals(listOf("OFERTA-1-2026", "OFERTA-2-2026", "OFERTA-3-2026"), merged.map { it.code })
        assertEquals(listOf(1, 1, 2), merged.map { it.sourcePage })
    }

    @Test
    fun parseOfferDetail_stripsLeadingAsterisksHandlesUnselectedSelectsAndParsesDatalists() {
        val realDetailHtml = """
            <table><tbody>
              <tr>
                <td class="form-label">*Cargo solicitado:</td>
                <td class="form-input">SUPERVISOR DE MANTENIMIENTO</td>
              </tr>
              <tr>
                <td class="form-label">*Tipo Contrato:</td>
                <td class="form-input">
                  <div class="ui-selectonemenu">
                    <select id="form:tipoContrato_input">
                      <option value="1">Eventual</option>
                      <option value="2" selected="selected">Indefinido</option>
                    </select>
                    <ul class="ui-selectonemenu-items"><li>Eventual</li><li>Indefinido</li></ul>
                  </div>
                </td>
              </tr>
              <tr>
                <td class="form-label"></td>
                <td class="form-input"></td>
              </tr>
              <tr>
                <td class="form-label">*Capacitaciones / Certificaciones:</td>
                <td class="form-input">
                  <div class="ui-selectonemenu">
                    <select id="form:capacitacion_input">
                      <option value="1">ADMINISTRACION</option>
                      <option value="2">AGRICULTURA</option>
                      <option value="3">FINANZAS</option>
                    </select>
                    <ul class="ui-selectonemenu-items">
                      <li>ADMINISTRACION</li>
                      <li>AGRICULTURA</li>
                      <li>FINANZAS</li>
                    </ul>
                  </div>
                </td>
              </tr>
              <tr>
                <td class="form-label">Información adicional:</td>
                <td class="form-input">   </td>
              </tr>
              <tr>
                <td class="form-label">*Conocimientos del cargo:</td>
                <td class="form-input">Mantenimiento industrial preventivo</td>
              </tr>
              <tr>
                <td class="form-label">*Fecha finalización:</td>
                <td class="form-input">20-nov-2030</td>
              </tr>
            </tbody></table>
            <table><tbody>
              <tr>
                <td><label class="subTitle">Area Capacitación:</label></td>
                <td><label class="subTitle">Area Experiencia:</label></td>
              </tr>
              <tr>
                <td>
                  <div class="ui-datalist"><div class="ui-datalist-empty-message">No records found.</div></div>
                </td>
                <td>
                  <div class="ui-datalist">
                    <ul>
                      <li class="ui-datalist-item">Fabricación</li>
                      <li class="ui-datalist-item">Operaciones</li>
                    </ul>
                  </div>
                </td>
              </tr>
            </tbody></table>
        """.trimIndent()

        val detail = JsfParser.parseOfferDetail(
            idOfeLab = "64396",
            url = "https://encuentraempleo.trabajo.gob.ec/socioEmpleo-war/paginas/verOferta.jsf?idOfeLab=64396",
            html = realDetailHtml
        )

        assertEquals("SUPERVISOR DE MANTENIMIENTO", detail.fields["Cargo solicitado"])
        assertEquals("Indefinido", detail.fields["Tipo Contrato"])
        assertEquals("No especificado", detail.fields["Capacitaciones / Certificaciones"])
        assertEquals("No especificado", detail.fields["Información adicional"])
        assertEquals("Mantenimiento industrial preventivo", detail.fields["Conocimientos del cargo"])
        assertEquals("No especificado", detail.fields["Area Capacitación"])
        assertEquals("Fabricación · Operaciones", detail.fields["Area Experiencia"])
        assertTrue(detail.fields.keys.none { it.startsWith("*") || it.endsWith(":") || it.isBlank() })

        // Verify grouping preserves 100% of fields and routes Conocimientos del cargo to Funciones
        val grouped = com.example.ui.screens.jobs.groupOfferDetailFields(detail.fields)
        val totalGrouped = grouped.sumOf { it.fields.size }
        assertEquals(detail.fields.size, totalGrouped)

        val funcionesSection = grouped.first { it.title == "Funciones y detalles del puesto" }
        assertTrue(funcionesSection.fields.any { it.first == "Conocimientos del cargo" })
        val perfilSection = grouped.first { it.title == "Perfil y requisitos" }
        assertTrue(perfilSection.fields.any { it.first == "Capacitaciones / Certificaciones" && it.second == "No especificado" })
        assertTrue(perfilSection.fields.any { it.first == "Area Experiencia" && it.second == "Fabricación · Operaciones" })
    }

    @Test
    fun extractPrivateSearchButtonId_ignoresPrecedingButtonsAndFindsBuscar() {
        val html = """
            <form id="formBuscaOferta">
              <button id="formBuscaOferta:j_idt12" type="button"><span>Limpiar</span></button>
              <button id="formBuscaOferta:j_idt45" type="submit"><span class="ui-button-text">Buscar</span></button>
              <a id="formBuscaOferta:j_idt76">Anterior</a>
              <a id="formBuscaOferta:j_idt77">Siguiente</a>
            </form>
        """.trimIndent()
        assertEquals("formBuscaOferta:j_idt45", JsfParser.extractPrivateSearchButtonId(html))
        assertEquals("formBuscaOferta:j_idt77", JsfParser.extractPrivateNextPageButtonId(html))
    }

    @Test
    fun verifyPrivateSearchFiltersApplied_detectsSilentJsfResetToUnfilteredResults() {
        val echoedUnfilteredHtml = """
            <form id="formBuscaOferta">
              <input id="formBuscaOferta:vacante" name="formBuscaOferta:vacante" value="" />
              <select id="formBuscaOferta:provincia_input">
                <option value="-1" selected="selected">Todas</option>
                <option value="17">PICHINCHA</option>
              </select>
            </form>
        """.trimIndent()
        val echoedFilteredHtml = """
            <form id="formBuscaOferta">
              <input id="formBuscaOferta:vacante" name="formBuscaOferta:vacante" value="sistemas" />
              <select id="formBuscaOferta:provincia_input">
                <option value="-1">Todas</option>
                <option value="17" selected="selected">PICHINCHA</option>
              </select>
            </form>
        """.trimIndent()

        val filters = com.example.domain.model.SearchFilters(vacante = "sistemas", provincia = "17")
        assertFalse(JsfParser.verifyPrivateSearchFiltersApplied(echoedUnfilteredHtml, filters))
        assertTrue(JsfParser.verifyPrivateSearchFiltersApplied(echoedFilteredHtml, filters))
        assertTrue(JsfParser.hasPrivateSearchValidationError("""<div class="ui-messages-error">Error</div>"""))
        assertTrue(JsfParser.hasPrivateSearchValidationError("""<error-name>javax.faces.application.ViewExpiredException</error-name>"""))
        assertFalse(JsfParser.hasPrivateSearchValidationError(echoedFilteredHtml))
    }

    @Test
    fun alertRecencyGuard_blocksOldShiftedOffersAndAllowsTrulyNewOffers() {
        val tz = TimeZone.getTimeZone("GMT-05:00")
        val baselineNov23Morning = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 23, 9, 0, 0)
        }.timeInMillis
        val checkNov23Afternoon = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 23, 15, 0, 0)
        }.timeInMillis

        val seen = setOf("OFERTA-100-2026")
        val oldNov18Offer = com.example.domain.model.OfferSummary(
            code = "OFERTA-090-2026",
            title = "Auxiliar (abierta 18 nov)",
            daysAgo = 5
        )
        val todayNewOffer = com.example.domain.model.OfferSummary(
            code = "OFERTA-105-2026",
            title = "Ingeniero de Sistemas",
            daysAgo = 0
        )
        val midnightBoundaryOffer = com.example.domain.model.OfferSummary(
            code = "OFERTA-104-2026",
            title = "Analista TI",
            daysAgo = 1
        )
        val alreadySeenOffer = com.example.domain.model.OfferSummary(
            code = "OFERTA-100-2026",
            title = "Ya vista",
            daysAgo = 0
        )
        val noDaysAgoOffer = com.example.domain.model.OfferSummary(
            code = "OFERTA-106-2026",
            title = "Sin etiqueta hace dias",
            daysAgo = null
        )

        val result = com.example.data.repository.AlertsRepositoryImpl.filterEligibleNewOffers(
            offers = listOf(oldNov18Offer, todayNewOffer, midnightBoundaryOffer, alreadySeenOffer, noDaysAgoOffer),
            seenSet = seen,
            baselineMillis = baselineNov23Morning,
            nowMillis = checkNov23Afternoon
        )

        assertEquals(
            listOf("OFERTA-105-2026", "OFERTA-104-2026", "OFERTA-106-2026"),
            result.map { it.code }
        )

        // When phone was offline for 3 days, 2-day-old offers are caught but 7-day-old shifted offers are blocked
        val check3DaysLater = baselineNov23Morning + (3L * 86_400_000L)
        assertTrue(
            com.example.data.repository.AlertsRepositoryImpl.isOfferEligibleAsNew(
                offer = com.example.domain.model.OfferSummary(code = "OFERTA-201-2026", daysAgo = 2),
                seenSet = emptySet(),
                baselineMillis = baselineNov23Morning,
                nowMillis = check3DaysLater
            )
        )
        assertFalse(
            com.example.data.repository.AlertsRepositoryImpl.isOfferEligibleAsNew(
                offer = com.example.domain.model.OfferSummary(code = "OFERTA-202-2026", daysAgo = 7),
                seenSet = emptySet(),
                baselineMillis = baselineNov23Morning,
                nowMillis = check3DaysLater
            )
        )
    }

    @Test
    fun extractCdataAndAllUpdates_handleSplitCdataAndExtraAttributes() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <partial-response id="j_id1">
              <changes>
                <update id="formBuscaOferta:panel" data-extra="1"><![CDATA[<form id="formBuscaOferta"><script>var a = [1, [2]]]]><![CDATA[>;</script><select name="formBuscaOferta:provincia_input"><option value="17">PICHINCHA</option></select></form>]]></update>
                <update id="j_id1:javax.faces.ViewState:0"><![CDATA[8888:7777]]></update>
              </changes>
            </partial-response>
        """.trimIndent()

        val panel = JsfParser.extractCdata(xml, "formBuscaOferta:panel")
        assertTrue(panel != null && panel.contains("var a = [1, [2]]>;") && panel.contains("formBuscaOferta:provincia_input"))
        assertEquals("8888:7777", JsfParser.extractXmlViewState(xml))
        assertEquals(2, JsfParser.extractAllUpdates(xml).size)
    }

    @Test
    fun hasXmlErrorAndExtractGrowl_detectJsfErrorTagsAndPreserveApostrophes() {
        val jsfErrorXml = """
            <partial-response>
              <error>
                <error-name>java.lang.NullPointerException</error-name>
                <error-message><![CDATA[Error interno al cargar el módulo]]></error-message>
              </error>
            </partial-response>
        """.trimIndent()

        assertTrue(JsfParser.hasXmlError(jsfErrorXml))
        assertEquals("Error interno al cargar el módulo", JsfParser.extractGrowl(jsfErrorXml, "fallback"))

        val growlWithQuotes = """
            <eval><![CDATA[PrimeFaces.cw("Growl","w",{msgs:[{summary:"Validación",detail:"El campo 'Provincia' es obligatorio",severity:"error"}]});]]></eval>
        """.trimIndent()
        assertTrue(JsfParser.hasXmlError(growlWithQuotes))
        assertEquals("El campo 'Provincia' es obligatorio", JsfParser.extractGrowl(growlWithQuotes, "fallback"))
    }
}
