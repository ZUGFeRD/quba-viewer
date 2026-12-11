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
import de.openindex.zugferd.quba.generated.resources.AppVisualisationAttachmentEmbeddedFiles
import de.openindex.zugferd.quba.generated.resources.AppVisualisationAttachmentFile
import de.openindex.zugferd.quba.generated.resources.AppVisualisationAttachmentMissing
import de.openindex.zugferd.quba.generated.resources.AppVisualisationAttachmentOpen
import de.openindex.zugferd.quba.generated.resources.Res
import kotlinx.coroutines.runBlocking
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.net.URLEncoder
import java.util.Base64

private val DOWNLOAD_TARGET_ID = Regex("""downloadData\s*\(\s*['"]([^'"]+)['"]""")
private val CAMEL_CASE_BOUNDARY = Regex("(?<=[a-zäöüß])(?=[A-ZÄÖÜ])")
private val NAME_SEPARATORS = Regex("[^A-Za-z0-9ÄÖÜäöüß]+")


/** File extension → MIME type for the formats that occur as invoice attachments. */
private val MIME_BY_EXTENSION = mapOf(
    "pdf" to "application/pdf",
    "png" to "image/png",
    "jpg" to "image/jpeg",
    "jpeg" to "image/jpeg",
    "gif" to "image/gif",
    "bmp" to "image/bmp",
    "webp" to "image/webp",
    "svg" to "image/svg+xml",
    "tif" to "image/tiff",
    "tiff" to "image/tiff",
    "txt" to "text/plain",
    "csv" to "text/csv",
    "xml" to "application/xml",
    "htm" to "text/html",
    "html" to "text/html",
    "json" to "application/json",
    "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "xls" to "application/vnd.ms-excel",
    "ods" to "application/vnd.oasis.opendocument.spreadsheet",
    "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "doc" to "application/msword",
    "odt" to "application/vnd.oasis.opendocument.text",
    "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "zip" to "application/zip",
    "eml" to "message/rfc822",
)

private val EXTENSION_BY_MIME: Map<String, String> = buildMap {
    MIME_BY_EXTENSION.forEach { (ext, mime) -> putIfAbsent(mime, ext) }
    put("image/jpeg", "jpg")
    put("text/xml", "xml")
}

/** Lower-case extension of [name], or null if it has none. */
internal fun extensionOf(name: String): String? =
    name.substringAfterLast('/').substringAfterLast('\\')
        .let { if ('.' in it) it.substringAfterLast('.').lowercase().ifEmpty { null } else null }

/** The declared MIME type if there is one, otherwise derived from the file extension. */
internal fun mimeTypeFor(name: String, declared: String?): String =
    declared?.trim()?.takeIf { it.isNotEmpty() && it != "application/octet-stream" }
        ?: extensionOf(name)?.let { MIME_BY_EXTENSION[it] }
        ?: "application/octet-stream"

/** Appends an extension from [mimeType] if [name] has none, so viewers and the OS recognise the file. */
internal fun withExtension(name: String, mimeType: String): String {
    if (extensionOf(name) != null) return name
    val ext = EXTENSION_BY_MIME[mimeType.substringBefore(';').trim().lowercase()] ?: return name
    return "$name.$ext"
}

private class AttachmentLink(
    val index: Int,
    /** Mustang's hidden data div (XRechnung layout); null for a plain `#ef=` reference. */
    val div: Element?,
    val link: Element,
    /** BT-125 file name from the data div, may be empty. */
    val declaredName: String,
    /** File name from a BT-124 `#ef=` reference (a file embedded in the PDF), if any. */
    val reference: String?,
    val declaredMime: String,
) {
    /** Where the attachment's bytes are and what they look like; null while unassigned. */
    var data: AttachmentData? = null
    var matchedName: String? = null

    /** Names this link is looking for, most specific first. */
    val wantedNames: List<String> = listOfNotNull(declaredName.ifEmpty { null }, reference)

    val wantedExtension: String?
        get() = wantedNames.firstNotNullOfOrNull { extensionOf(it) }
            ?: declaredMime.takeIf { it.isNotBlank() }?.let { EXTENSION_BY_MIME[it.lowercase()] }

    val displayName: String
        get() = withExtension(
            declaredName.ifEmpty { matchedName ?: reference ?: "Anhang_${index + 1}" },
            mimeTypeFor(matchedName ?: declaredName, declaredMime),
        )
}

private class AttachmentData(val location: AttachmentLocation, val size: Int, val contentHash: Int) {
    val contentId: String get() = "$size-$contentHash"
}

private class EmbeddedFile(val name: String, val size: Int, val contentHash: Int) {
    var used = false
    val data: AttachmentData get() = AttachmentData(AttachmentLocation.PdfEmbedded(name), size, contentHash)
}

/**
 * Wires every attachment of the HTML visualization to a reference into the invoice file.
 *
 * Mustang renders each attachment as a hidden `<div id=… filename=… mimeType=…>BASE64</div>`
 * plus a link calling `downloadData(id)`. That script opens a popup, which Quba blocks, so
 * a link that isn't rewired only jumps to the top of the page.
 *
 * 1. If the div carries Base64 data (attachment inside the XML), that data is the attachment.
 *    It is decoded once here for size and hash; the link remembers its position in the XML.
 * 2. Otherwise the attachment is a file embedded in the PDF, usually referenced as
 *    `#ef=<name>` (BT-124). The referenced name often differs from the real file name
 *    (`ElektronRapport_neu-red.pdf` vs. `EN16931_Elektron_ElektronRapport.pdf`), so all links
 *    are matched together against all embedded files, in passes from strict to loose, and
 *    each file is used at most once (see [matchEmbeddedFiles]).
 * 3. A link that still has no data shows a short note instead of a dead link.
 * 4. Embedded files that no link points to get their own list in the "Anhänge" tab (or at
 *    the end of the page in the CII layout, which has no tabs).
 *
 * Each link points to an [AttachmentRef] (file, position, size, hash), not to the bytes:
 * those are read from the invoice file only when the user opens the attachment. Base64
 * payloads are removed from the page once rewired, which keeps the HTML small.
 */
internal fun linkAttachments(doc: Document, source: InvoiceSource) {
    val embedded = source.attachments
        .filterNot { it.name.lowercase() in INVOICE_XML_NAMES }
        .map { EmbeddedFile(it.name, it.size, it.contentHash) }

    val linksById = HashMap<String, Element>()
    for (link in doc.select("a[onclick]")) {
        val id = DOWNLOAD_TARGET_ID.find(link.attr("onclick"))?.groupValues?.get(1) ?: continue
        linksById.putIfAbsent(id, link)
    }

    val links = ArrayList<AttachmentLink>()
    var binaryIndex = 0 // position among the Base64 attachments, same order as in the XML
    for ((index, div) in doc.select("div[filename], div[data-filename], div[mimetype]").withIndex()) {
        val id = div.id()
        if (id.isEmpty()) continue
        val link = linksById[id] ?: continue
        val reference = div.parent()?.parent()
            ?.selectFirst("a[href^='#ef=']")?.attr("href")
            ?.removePrefix("#ef=")?.trim()?.ifEmpty { null }
        val declaredName = div.attr("filename").ifEmpty { div.attr("data-filename") }.trim()

        links += AttachmentLink(
            index = index,
            div = div,
            link = link,
            declaredName = declaredName,
            reference = reference,
            declaredMime = div.attr("mimetype").ifEmpty { div.attr("type") }.trim(),
        ).also { attachment ->
            decodeBase64OrNull(div.wholeText())?.let { bytes ->
                val location = AttachmentLocation.XmlBinary(binaryIndex++, declaredName.ifEmpty { null })
                attachment.data = AttachmentData(location, bytes.size, bytes.contentHashCode())
            }
        }
    }

    if (embedded.isNotEmpty()) links += referenceLinks(doc, firstIndex = links.size)

    matchEmbeddedFiles(links.filter { it.data == null }, embedded)

    val linkedContent = HashSet<String>()
    for (attachment in links) {
        val data = attachment.data
        val div = attachment.div
        if (data == null) {
            APP_LOGGER.warn("Kein passender Anhang gefunden für '${attachment.wantedNames.joinToString(" / ")}'")
            // A plain reference stays plain text; a dead download link gets a note.
            if (div == null) attachment.link.unwrap() else markMissing(attachment.link)
            continue
        }
        val name = attachment.displayName
        val key = registerAttachment(source.refTo(name, mimeTypeFor(name, attachment.declaredMime), data))
        attachment.link.attr("href", attachmentUrl(key))
        attachment.link.removeAttr("onclick")
        attachment.link.removeAttr("download")
        if (div != null) {
            attachment.link.text(runBlocking { getString(Res.string.AppVisualisationAttachmentOpen) })
            div.empty()
        }
        linkedContent += data.contentId
    }

    linkDataUrlAttachments(doc, source, linkedContent)

    // Download links whose data div couldn't be identified at all.
    for (link in doc.select("a[onclick*=downloadData]")) markMissing(link)

    val unlinked = embedded.filter { !it.used && it.data.contentId !in linkedContent }
    if (unlinked.isNotEmpty()) appendEmbeddedFiles(doc, unlinked, source)
}

/**
 * Mustang's CII layout shows references to files embedded in the PDF only as text: a BT-124
 * reference (`#ef=Aufmass.png`) or, for an attachment without content, its BT-125 file name.
 * Each such text becomes a link with the same text, to be matched to an embedded file like
 * the references of the XRechnung layout. Text that already is a link is left alone, which
 * includes attachments with content (rendered as `data:` links, see [linkDataUrlAttachments]).
 */
private fun referenceLinks(doc: Document, firstIndex: Int): List<AttachmentLink> {
    val result = ArrayList<AttachmentLink>()

    fun wrap(textNode: TextNode, declaredName: String, reference: String?) {
        val link = Element("a").text(textNode.text().trim())
        textNode.replaceWith(link)
        result += AttachmentLink(
            index = firstIndex + result.size,
            div = null,
            link = link,
            declaredName = declaredName,
            reference = reference,
            declaredMime = "",
        )
    }

    for (element in doc.body().getElementsContainingOwnText(EF_PREFIX)) {
        if (element.closest("a") != null) continue
        for (textNode in element.textNodes()) {
            val text = textNode.text().trim()
            val reference = text.removePrefix(EF_PREFIX).trim()
            if (text.startsWith(EF_PREFIX) && reference.isNotEmpty()) wrap(textNode, declaredName = "", reference = reference)
        }
    }

    // <span class="im">name.pdf<span class="cd"> (application/pdf)</span><span class="bt">BT-125</span></span>
    for (element in doc.body().select("span.im:has(> span.bt:containsOwn(BT-125))")) {
        if (element.closest("a") != null || element.selectFirst("a") != null) continue
        val textNode = element.textNodes().firstOrNull { it.text().isNotBlank() } ?: continue
        wrap(textNode, declaredName = textNode.text().trim(), reference = null)
    }
    return result
}

private const val EF_PREFIX = "#ef="

/**
 * Mustang's CII layout renders each attachment inside the XML as a download link with a
 * `data:` URL (`<a class="att" download=… href="data:…;base64,…">`). Each link is matched by
 * size and hash to its binary object in the XML and rewired to a reference, which keeps the
 * Base64 payload out of the page.
 */
private fun linkDataUrlAttachments(doc: Document, source: InvoiceSource, linkedContent: MutableSet<String>) {
    val links = doc.select("a[href^=data:]")
    if (links.isEmpty()) return
    val binaries = source.xml?.let { xmlBinaryObjects(it.toByteArray(Charsets.UTF_8)) }.orEmpty().toMutableList()

    for (link in links) {
        val href = link.attr("href")
        val bytes = decodeBase64OrNull(href.substringAfter("base64,", "")) ?: continue
        val hash = bytes.contentHashCode()
        val binary = binaries.firstOrNull { it.size == bytes.size && it.contentHash == hash }
        if (binary == null) {
            APP_LOGGER.warn("Anhang '${link.attr("download")}' nicht in der Rechnungs-XML gefunden.")
            markMissing(link)
            continue
        }
        binaries.remove(binary)

        val declaredMime = href.removePrefix("data:").substringBefore(';').substringBefore(',')
        val name = withExtension(link.attr("download").ifEmpty { binary.fileName ?: "Anhang_${binary.index + 1}" }, declaredMime)
        val data = AttachmentData(AttachmentLocation.XmlBinary(binary.index, binary.fileName), binary.size, binary.contentHash)
        val key = registerAttachment(source.refTo(name, mimeTypeFor(name, declaredMime), data))
        link.attr("href", attachmentUrl(key))
        link.removeAttr("download")
        linkedContent += data.contentId
    }
}

private fun InvoiceSource.refTo(name: String, mimeType: String, data: AttachmentData) = AttachmentRef(
    name = name,
    mimeType = mimeType,
    filePath = filePath,
    fileSize = fileSize,
    fileModified = fileModified,
    location = data.location,
    size = data.size,
    contentHash = data.contentHash,
)

/**
 * Assigns embedded PDF files to links without own data. Each pass only looks at links and
 * files that are still free, so a strict match is never taken away by a looser one.
 */
private fun matchEmbeddedFiles(open: List<AttachmentLink>, files: List<EmbeddedFile>) {
    if (open.isEmpty() || files.isEmpty()) return

    fun assign(link: AttachmentLink, file: EmbeddedFile) {
        link.data = file.data
        link.matchedName = file.name
        file.used = true
    }

    fun free() = files.filter { !it.used }
    fun unmatched() = open.filter { it.data == null }

    // 1–3: same name, same name ignoring case, one name ends with the other
    // ("Aufmass.png" ↔ "EN16931_Elektron_Aufmass.png").
    val namePasses: List<(String, String) -> Boolean> = listOf(
        { wanted, actual -> actual == wanted },
        { wanted, actual -> actual.equals(wanted, ignoreCase = true) },
        { wanted, actual -> actual.endsWith(wanted, ignoreCase = true) || wanted.endsWith(actual, ignoreCase = true) },
    )
    for (matches in namePasses) {
        for (link in unmatched()) {
            free().firstOrNull { file -> link.wantedNames.any { matches(it, file.name) } }?.let { assign(link, it) }
        }
    }

    // 4: same file type and the most shared name parts; ties stay open.
    for (link in unmatched()) {
        if (link.wantedNames.isEmpty()) continue
        val ext = link.wantedExtension
        val scored = free()
            .filter { ext == null || extensionOf(it.name) == ext }
            .map { file -> file to link.wantedNames.maxOf { sharedNameParts(it, file.name) } }
            .filter { it.second > 0 }
        val best = scored.maxByOrNull { it.second } ?: continue
        if (scored.count { it.second == best.second } == 1) assign(link, best.first)
    }

    // 5: exactly one free file of the wanted type.
    for (link in unmatched()) {
        val ext = link.wantedExtension ?: continue
        free().filter { extensionOf(it.name) == ext }.singleOrNull()?.let { assign(link, it) }
    }

    // 6: as many open links as free files, with compatible types: pair them in order.
    val stillOpen = unmatched()
    val remaining = free()
    if (stillOpen.isNotEmpty() && stillOpen.size == remaining.size) {
        val pairs = stillOpen.zip(remaining)
        val compatible = pairs.all { (link, file) ->
            val wanted = link.wantedExtension
            val actual = extensionOf(file.name)
            wanted == null || actual == null || wanted == actual
        }
        if (compatible) pairs.forEach { (link, file) -> assign(link, file) }
    }
}

/** Number of name parts (≥ 3 characters, split at separators and camelCase) both names share. */
private fun sharedNameParts(a: String, b: String): Int = (nameParts(a) intersect nameParts(b)).size

private fun nameParts(name: String): Set<String> {
    val stem = name.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
    val parts = stem.split(NAME_SEPARATORS).filter { it.isNotEmpty() }
    return (parts + parts.flatMap { it.split(CAMEL_CASE_BOUNDARY) })
        .map { it.lowercase() }
        .filter { it.length >= 3 }
        .toSet()
}

private fun markMissing(link: Element) {
    link.replaceWith(
        Element("span")
            .attr("style", "color:#888;font-style:italic")
            .text(runBlocking { getString(Res.string.AppVisualisationAttachmentMissing) })
    )
}

private fun appendEmbeddedFiles(doc: Document, files: List<EmbeddedFile>, source: InvoiceSource) {
    val container = doc.getElementById("anlagen") ?: doc.body()
    val box = container.appendElement("div").attr("class", "boxtabelle boxabstandtop")
        .appendElement("div").attr("class", "boxzeile")
        .appendElement("div").attr("class", "box")
    box.appendElement("div").attr("class", "boxtitel")
        .text(runBlocking { getString(Res.string.AppVisualisationAttachmentEmbeddedFiles) })
    val fileLabel = runBlocking { getString(Res.string.AppVisualisationAttachmentFile) }
    val table = box.appendElement("div").attr("class", "boxtabelle boxinhalt borderSpacing")

    for (file in files) {
        val mimeType = mimeTypeFor(file.name, null)
        val name = withExtension(file.name, mimeType)
        val key = registerAttachment(source.refTo(name, mimeType, file.data))
        val row = table.appendElement("div").attr("class", "boxzeile")
        row.appendElement("div").attr("class", "boxdaten legende").text(fileLabel)
        row.appendElement("div").attr("class", "boxdaten wert")
            .appendElement("a").attr("href", attachmentUrl(key)).text(name)
            .parent()!!.appendText(" (${formatSize(file.size)})")
    }
}

private fun attachmentUrl(key: String): String =
    "zugferd-attachment://" + URLEncoder.encode(key, Charsets.UTF_8)

private fun formatSize(bytes: Int): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes Bytes"
}

/** Strict Base64 decode that ignores whitespace; null for empty or invalid content. */
private fun decodeBase64OrNull(text: String): ByteArray? {
    if (text.isBlank()) return null
    val compact = StringBuilder(text.length)
    for (c in text) if (!c.isWhitespace()) compact.append(c)
    return try {
        Base64.getDecoder().decode(compact.toString()).takeIf { it.isNotEmpty() }
    } catch (e: IllegalArgumentException) {
        APP_LOGGER.warn("Base64-Daten eines Anhangs sind ungültig: ${e.message}")
        null
    }
}
