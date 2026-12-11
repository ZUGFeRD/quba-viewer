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

import java.io.File
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

/** Where an attachment sits inside its invoice file. */
sealed interface AttachmentLocation {
    /** A file embedded into the PDF, by its key in the embedded-files name tree. */
    data class PdfEmbedded(val treeKey: String) : AttachmentLocation

    /**
     * Base64 content inside the invoice XML (BT-125): the [index]-th binary object in
     * document order, and its `filename` attribute if it has one.
     */
    data class XmlBinary(val index: Int, val fileName: String?) : AttachmentLocation
}

/**
 * Reference to an invoice attachment instead of a copy of its bytes.
 *
 * Holds where the attachment is (file, position inside it) and what it must look like
 * (size, hash), about 200 bytes per attachment. The bytes are read from the invoice file
 * when the user opens the attachment ([loadAttachment]), so attachments of open or cached
 * invoices never sit in memory.
 *
 * @property fileSize size of the invoice file when the reference was made
 * @property fileModified modification time of the invoice file when the reference was made
 */
class AttachmentRef(
    val name: String,
    val mimeType: String,
    val filePath: String,
    val fileSize: Long,
    val fileModified: Long,
    val location: AttachmentLocation,
    val size: Int,
    val contentHash: Int,
)

/** The invoice file was changed since its attachments were linked; reloading it fixes that. */
class AttachmentFileChangedException(val ref: AttachmentRef) : Exception("Datei geändert: ${ref.filePath}")

/** The invoice file is gone (moved or deleted). */
class AttachmentFileGoneException(val ref: AttachmentRef) : Exception("Datei nicht mehr vorhanden: ${ref.filePath}")

/**
 * Attachment key → reference. Filled by the HTML post-processing, read on CEF threads.
 * References are small, so they are kept for the lifetime of the app. The key contains the
 * file's path, size and modification time, so two invoices (or two versions of one file)
 * with an attachment of the same name never open each other's file, and opening the same
 * file again reuses its keys.
 */
private val attachmentRefs = ConcurrentHashMap<String, AttachmentRef>()

/** Registers [ref] and returns the key to put into a `zugferd-attachment://` link. */
fun registerAttachment(ref: AttachmentRef): String {
    val fileId = Integer.toHexString("${ref.filePath}|${ref.fileSize}|${ref.fileModified}".hashCode())
    val where = when (val l = ref.location) {
        is AttachmentLocation.PdfEmbedded -> "e"
        is AttachmentLocation.XmlBinary -> "x${l.index}"
    }
    val key = "$fileId-$where-${Integer.toHexString(ref.contentHash)}-${ref.name}"
    attachmentRefs[key] = ref
    return key
}

/** The reference registered under [key], or null. */
fun findAttachment(key: String): AttachmentRef? = attachmentRefs[key]

/**
 * Reads the attachment [ref] points to from its invoice file.
 *
 * Checks first that the file is still the one the reference was made from (size and
 * modification time), and afterwards that the bytes have the expected size and hash. So a
 * changed or replaced file never shows the wrong attachment.
 *
 * @throws AttachmentFileGoneException if the file no longer exists
 * @throws AttachmentFileChangedException if the file was changed or the attachment is no longer in it
 */
fun loadAttachment(ref: AttachmentRef): AttachmentEntry {
    val file = File(ref.filePath)
    if (!file.isFile) throw AttachmentFileGoneException(ref)
    if (file.length() != ref.fileSize || file.lastModified() != ref.fileModified) {
        throw AttachmentFileChangedException(ref)
    }
    val bytes = when (val l = ref.location) {
        is AttachmentLocation.PdfEmbedded -> readEmbeddedFile(file, l.treeKey)
        is AttachmentLocation.XmlBinary -> readInvoiceXmlBytes(file)?.let { findXmlBinary(it, l, ref) }
    }
    if (bytes == null || bytes.size != ref.size || bytes.contentHashCode() != ref.contentHash) {
        throw AttachmentFileChangedException(ref)
    }
    return AttachmentEntry(ref.name, bytes, ref.mimeType)
}

/** Local names of the BT-125 binary object in CII and UBL. */
private val BINARY_OBJECT_NAMES = setOf("AttachmentBinaryObject", "EmbeddedDocumentBinaryObject")

/**
 * Finds the Base64 attachment [location] describes in [xml], streaming through the document.
 * A binary object whose `filename` matches is tried first, then the one at the recorded
 * position; only a candidate with the expected size and hash is accepted.
 */
private fun findXmlBinary(xml: ByteArray, location: AttachmentLocation.XmlBinary, ref: AttachmentRef): ByteArray? {
    val factory = XMLInputFactory.newFactory().apply {
        setProperty(XMLInputFactory.SUPPORT_DTD, false)
        setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true)
    }
    val reader = factory.createXMLStreamReader(xml.inputStream())
    try {
        var index = 0
        while (reader.hasNext()) {
            if (reader.next() != XMLStreamConstants.START_ELEMENT || reader.localName !in BINARY_OBJECT_NAMES) continue
            val fileName = reader.getAttributeValue(null, "filename")
            val candidate = index == location.index || (location.fileName != null && fileName == location.fileName)
            index++
            if (!candidate) continue
            val bytes = decodeBase64(reader.elementText) ?: continue
            if (bytes.size == ref.size && bytes.contentHashCode() == ref.contentHash) return bytes
        }
    } finally {
        reader.close()
    }
    return null
}

/** A Base64 binary object of the invoice XML: its position in document order, `filename`, size and hash. */
internal class XmlBinaryInfo(val index: Int, val fileName: String?, val size: Int, val contentHash: Int)

/** Every decodable Base64 binary object in [xml], in document order. */
internal fun xmlBinaryObjects(xml: ByteArray): List<XmlBinaryInfo> {
    val factory = XMLInputFactory.newFactory().apply {
        setProperty(XMLInputFactory.SUPPORT_DTD, false)
        setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true)
    }
    val reader = factory.createXMLStreamReader(xml.inputStream())
    val result = ArrayList<XmlBinaryInfo>()
    try {
        var index = 0
        while (reader.hasNext()) {
            if (reader.next() != XMLStreamConstants.START_ELEMENT || reader.localName !in BINARY_OBJECT_NAMES) continue
            val fileName = reader.getAttributeValue(null, "filename")
            val current = index++
            val bytes = decodeBase64(reader.elementText) ?: continue
            if (bytes.isNotEmpty()) result += XmlBinaryInfo(current, fileName, bytes.size, bytes.contentHashCode())
        }
    } finally {
        reader.close()
    }
    return result
}

private fun decodeBase64(text: String): ByteArray? {
    val compact = StringBuilder(text.length)
    for (c in text) if (!c.isWhitespace()) compact.append(c)
    return try {
        Base64.getDecoder().decode(compact.toString())
    } catch (e: IllegalArgumentException) {
        null
    }
}
