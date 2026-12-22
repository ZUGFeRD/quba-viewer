/*
 * Copyright (c) 2024-2025 Andreas Rudolph <andy@openindex.de>.
 * Copyright (c) 2025-2026 Mustangproject contributors (Quba-Viewer).
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package de.openindex.zugferd.manager.utils

import de.openindex.zugferd.manager.APP_LOGGER
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.mustangproject.ZUGFeRD.ZUGFeRDVisualizer
import java.io.ByteArrayInputStream

/** The app's [Language] as a language of Mustang's visualization templates. */
internal fun Language.toVisualizerLanguage(): ZUGFeRDVisualizer.Language =
    when (this) {
        Language.DE -> ZUGFeRDVisualizer.Language.DE
        Language.EN -> ZUGFeRDVisualizer.Language.EN
        Language.FR -> ZUGFeRDVisualizer.Language.FR
        // Mustang's visualization templates currently cover DE/EN/FR only.
        Language.PT, Language.ES -> ZUGFeRDVisualizer.Language.EN
    }

/**
 * HTML visualization via Mustang's [ZUGFeRDVisualizer.visualize], with business term ids.
 *
 * One shared instance, so Mustang compiles its stylesheets only once per app run. The
 * instance keeps its templates in plain fields, so calls are serialized.
 */
internal object InvoiceHtmlRenderer {
    private val visualizer = ZUGFeRDVisualizer().setShowBTs(true)

    /** Minimal CII invoice, only used to make Mustang compile its stylesheets ahead of time. */
    private const val WARM_UP_XML = """<?xml version="1.0" encoding="UTF-8"?>
<rsm:CrossIndustryInvoice xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100" xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100" xmlns:udt="urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100">
  <rsm:ExchangedDocumentContext><ram:GuidelineSpecifiedDocumentContextParameter><ram:ID>urn:cen.eu:en16931:2017</ram:ID></ram:GuidelineSpecifiedDocumentContextParameter></rsm:ExchangedDocumentContext>
  <rsm:ExchangedDocument><ram:ID>0</ram:ID><ram:TypeCode>380</ram:TypeCode><ram:IssueDateTime><udt:DateTimeString format="102">20240101</udt:DateTimeString></ram:IssueDateTime></rsm:ExchangedDocument>
  <rsm:SupplyChainTradeTransaction/>
</rsm:CrossIndustryInvoice>"""

    /** Lets Mustang compile its stylesheets in the background, before the first invoice is opened. */
    fun warmUp() {
        val started = System.currentTimeMillis()
        try {
            render(WARM_UP_XML.toByteArray(Charsets.UTF_8), getCurrentLanguage())
            APP_LOGGER.info("Visualisierung vorbereitet in ${System.currentTimeMillis() - started} ms")
        } catch (e: Exception) {
            APP_LOGGER.warn("XSLT-Vorkompilierung fehlgeschlagen: ${e.message}")
        }
    }

    /** Renders [xml] as HTML in [language]; null if Mustang couldn't visualize it. */
    fun render(xml: ByteArray, language: Language): String? = synchronized(visualizer) {
        visualizer.visualize(ByteArrayInputStream(xml), language.toVisualizerLanguage())
    }
}

@Suppress("SpellCheckingInspection")
private val CUSTOM_VISUALIZATION_CSS = """
    body > form {
        position: fixed !important;
        left: 0 !important;
        right: 0 !important;
        z-index: 1 !important;
    }

    .inhalt {
        padding-top: 75px !important;
    }

    .menue > .innen {
        text-align: center !important;
    }

    .menue > .innen > button {
        font-family: sans-serif !important;
        font-size: 14px !important;
    }

""".trimIndent()

/**
 * One Jsoup pass over the rendered HTML: custom CSS and BT ids for the XRechnung layout
 * (UBL, Order-X), and attachment links rewired to references into [source].
 */
internal fun postProcessInvoiceHtml(rawHtml: String, source: InvoiceSource): String {
    val doc = Jsoup.parse(rawHtml)
    doc.head().appendElement("style").appendText(CUSTOM_VISUALIZATION_CSS)
    addBusinessTermIds(doc)
    linkAttachments(doc, source)
    return doc.outerHtml()
}

/**
 * The XRechnung layout (UBL, Order-X) has no BT labels of its own; the CII layout shows them
 * itself (`showBT`) and has none of these elements.
 */
private fun addBusinessTermIds(doc: Document) {
    // 1. BT ids in boxzeile
    for (row in doc.select("div.boxzeile")) {
        val legend = row.selectFirst("div.boxdaten.legende") ?: continue
        val value = row.selectFirst("div.boxdaten.wert[id]") ?: continue
        val btId = value.id()
        val legendText = legend.text()
        if (!legendText.contains(btId)) {
            legend.text("${legendText.removeSuffix(":").trim()} [$btId]")
        }
    }

    // 2. BT ids in rechnungsZeile → rechnungSp1 gets the id of rechnungSp3
    for (row in doc.select("div.rechnungsZeile")) {
        val label = row.selectFirst("div.rechnungSp1") ?: continue
        val idSource = row.selectFirst("div.rechnungSp3[id]") ?: continue
        val btId = idSource.id()
        val labelText = label.text()
        if (!labelText.contains(btId)) {
            label.text("${labelText.removeSuffix(":").trim()} [$btId]")
        }
    }
}
