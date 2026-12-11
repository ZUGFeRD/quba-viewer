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
import de.openindex.zugferd.manager.AppSection
import de.openindex.zugferd.manager.sections.VisualsSectionState
import de.openindex.zugferd.quba.generated.resources.AppExportPdfFailed
import de.openindex.zugferd.quba.generated.resources.AppExportSaved
import de.openindex.zugferd.quba.generated.resources.AppSaveAs
import de.openindex.zugferd.quba.generated.resources.Res
import io.github.vinceglb.filekit.core.FileKit
import io.github.vinceglb.filekit.core.FileKitPlatformSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.io.File
import java.net.URI

/*
 * Everything that saves a file to a place the user picks, from the HTML and PDF view:
 * the visualization as PDF, attachments and the download button of the PDF view. All of them
 * use the system's own save dialog and say afterwards where the file went.
 */

/**
 * Asks where to save [fileName] and writes [content] there, in the background. [parent] keeps
 * the dialog in front of its window (the active one if null). A message names the saved file.
 */
internal fun saveFileAs(
    fileName: String,
    title: String,
    parent: Window? = null,
    content: () -> ByteArray,
) {
    val owner = parent ?: activeWindow()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val target = FileKit.saveFile(
                bytes = content(),
                baseName = fileName.substringBeforeLast('.', fileName),
                extension = extensionOf(fileName) ?: "bin",
                platformSettings = FileKitPlatformSettings(parentWindow = owner),
            ) ?: return@launch
            showSavedMessage(title, target.file)
        } catch (e: Exception) {
            APP_LOGGER.error("Datei '$fileName' konnte nicht gespeichert werden.", e)
        }
    }
}

/**
 * Renders the invoice XML of the currently active Visualisieren tab via Mustang's own
 * PDF template (all sections combined, no tab bar, see [exportVisualizationAsPdf]),
 * embeds the XML into it, and lets the user choose where to save the result.
 *
 * Rendering takes several seconds (the first time Mustang also scans the system fonts), so a
 * message says when the file is there; until then the target folder is still empty.
 */
internal fun exportCurrentVisualizationAsPdf() {
    val tab = (AppSection.VISUALISATION.state as? VisualsSectionState)
        ?.let { state -> state.documents.getOrNull(state.selectedIndex) }
    val xml = tab?.xml
    if (tab == null || xml == null) {
        APP_LOGGER.warn("PDF-Export: kein Tab mit Rechnungs-XML ausgewählt.")
        return
    }
    val title = exportVisualizationPdfMenuLabel()
    val owner = activeWindow()

    CoroutineScope(Dispatchers.IO).launch {
        try {
            // The PDF is rendered only after the user picked a target, so no dialog for nothing.
            val target = FileKit.saveFile(
                bytes = null,
                baseName = tab.name.substringBeforeLast(".").ifBlank { "visualisierung" },
                extension = "pdf",
                platformSettings = FileKitPlatformSettings(parentWindow = owner),
            )
            if (target == null) {
                APP_LOGGER.info("PDF-Export abgebrochen.")
                return@launch
            }

            val started = System.currentTimeMillis()
            APP_LOGGER.info("PDF-Export nach ${target.file} gestartet.")
            exportVisualizationAsPdf(xml, target)
            APP_LOGGER.info("PDF-Export fertig in ${System.currentTimeMillis() - started} ms.")
            showSavedMessage(title, target.file)
        } catch (e: Throwable) {
            // Also Errors: a class missing from the bundled runtime would otherwise end the export silently.
            APP_LOGGER.error("Visualisierung konnte nicht als PDF exportiert werden.", e)
            showWarningMessage(title, runBlocking { getString(Res.string.AppExportPdfFailed) })
        }
    }
}

/**
 * Handles the download button of Chromium's PDF viewer in the main view. The first of [urls]
 * that is a local file is offered for "Save as".
 */
internal fun saveDownloadedFileAs(urls: List<String>, suggestedName: String?) {
    val source = urls.firstNotNullOfOrNull { url ->
        runCatching { File(URI(url.substringBefore('#'))) }.getOrNull()?.takeIf { it.isFile }
    }
    if (source == null) {
        APP_LOGGER.warn("Download nicht unterstützt: ${urls.joinToString { it.take(100) }}")
        return
    }
    saveFileAs(
        fileName = suggestedName?.takeIf { it.isNotBlank() } ?: source.name,
        title = runBlocking { getString(Res.string.AppSaveAs) }.title(),
    ) { source.readBytes() }
}

private fun showSavedMessage(title: String, file: File) =
    showInfoMessage(title, runBlocking { getString(Res.string.AppExportSaved, file.absolutePath) })

private fun activeWindow(): Window? =
    KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
