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

package de.openindex.zugferd.manager.sections

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.openindex.zugferd.manager.AppState
import de.openindex.zugferd.manager.model.ValidationSeverity
import de.openindex.zugferd.manager.model.ValidationType
import de.openindex.zugferd.manager.utils.InvoiceDocuments
import de.openindex.zugferd.manager.utils.SectionState
import de.openindex.zugferd.manager.utils.Validation
import de.openindex.zugferd.manager.utils.directory
import de.openindex.zugferd.manager.utils.getString
import de.openindex.zugferd.manager.utils.getValidationXmlReport
import de.openindex.zugferd.manager.utils.renderValidationReportPdf
import de.openindex.zugferd.manager.utils.showInfoMessage
import de.openindex.zugferd.manager.utils.showWarningMessage
import de.openindex.zugferd.manager.utils.title
import de.openindex.zugferd.quba.generated.resources.AppCheckSelectFile
import de.openindex.zugferd.quba.generated.resources.AppCheckSummaryExport
import de.openindex.zugferd.quba.generated.resources.AppCheckSummaryExportPdf
import de.openindex.zugferd.quba.generated.resources.AppExportSaved
import de.openindex.zugferd.quba.generated.resources.AppExportPdfFailed
import de.openindex.zugferd.quba.generated.resources.Res
import io.github.vinceglb.filekit.core.FileKit
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import io.github.vinceglb.filekit.core.PlatformFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource

/**
 * Holds all state for a single document tab in the check section.
 * All fields are Compose-observable via mutableStateOf.
 */
class CheckTab(file: PlatformFile) {
    var file by mutableStateOf(file)
    var name by mutableStateOf(file.name)
    var isLoading by mutableStateOf(false)
    var xml by mutableStateOf<String?>(null)
    var html by mutableStateOf<String?>(null)
    var validation by mutableStateOf<Validation?>(null)
    var filterType by mutableStateOf(ValidationType.entries.toList())
    var filterSeverity by mutableStateOf(ValidationSeverity.entries.toList())
    internal var loadJob: Job? = null
}

class CheckSectionState : SectionState() {

    /**
     * Loading runs here instead of in a composable scope, so switching to another section
     * doesn't cancel it halfway and leave a tab with an endless spinner.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** All currently open document tabs. */
    val tabs = mutableStateListOf<CheckTab>()

    /** Index of the currently active tab. */
    var selectedIndex by mutableStateOf(0)

    /** The currently active tab, or null if no tabs are open. */
    val selectedTab: CheckTab?
        get() = tabs.getOrNull(selectedIndex)

    /**
     * The file of the active tab — kept as a computed property for
     * backward compatibility with the Visualisieren ↔ Prüfen file sync.
     */
    val selectedPdf: PlatformFile?
        get() = selectedTab?.file

    // Search state is section-level (shared across all tabs).
    var isSearchOpen by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var searchSequence by mutableStateOf(0)

    /** Closes the tab at [index] and adjusts the selected index accordingly. */
    fun removeTab(index: Int) {
        if (index !in tabs.indices) return
        tabs.removeAt(index).loadJob?.cancel()
        selectedIndex = when {
            tabs.isEmpty() -> 0
            index <= selectedIndex -> (selectedIndex - 1).coerceAtLeast(0)
            else -> selectedIndex
        }
    }

    /** Closes all tabs except the one at [index]. */
    fun removeOtherTabs(index: Int) {
        val keep = tabs.getOrNull(index) ?: return
        tabs.filter { it !== keep }.forEach { it.loadJob?.cancel() }
        tabs.retainAll { it === keep }
        selectedIndex = 0
    }

    /** Closes all tabs to the right of [index]. */
    fun removeTabsToRight(index: Int) {
        while (tabs.size > index + 1) {
            tabs.removeAt(tabs.lastIndex).loadJob?.cancel()
        }
        selectedIndex = selectedIndex.coerceAtMost(tabs.lastIndex.coerceAtLeast(0))
    }

    /** Moves the tab at [from] to position [to], adjusting the selected index. */
    fun moveTab(from: Int, to: Int) {
        if (from == to || from !in tabs.indices || to !in tabs.indices) return
        tabs.add(to, tabs.removeAt(from))
        selectedIndex = to
    }

    /**
     * Opens a file picker and loads the chosen file in a new tab.
     * If the file is already open in a tab, switches to that tab instead.
     */
    suspend fun selectFile(appState: AppState) {
        val file = FileKit.pickFile(
            type = PickerType.File(extensions = listOf("pdf", "xml")),
            mode = PickerMode.Single,
            title = getString(Res.string.AppCheckSelectFile).title(),
            initialDirectory = appState.preferences.previousPdfLocation,
        ) ?: return
        openFile(file, appState)
    }

    /**
     * Loads [file] directly — called by the Visualisieren ↔ Prüfen auto-sync.
     * If the file is already open in a tab, switches to that tab.
     */
    suspend fun selectFile(file: PlatformFile, appState: AppState) = withContext(Dispatchers.Main) {
        val path = file.file.absolutePath
        val existingIndex = tabs.indexOfFirst { it.file.file.absolutePath == path }
        if (existingIndex >= 0) {
            selectedIndex = existingIndex
            return@withContext
        }
        openFile(file, appState)
    }

    /**
     * Opens [file] in a new tab. Runs on the UI thread: callers on several threads at once would
     * otherwise change and search the tab list concurrently, which throws and closes the window.
     */
    private suspend fun openFile(file: PlatformFile, appState: AppState) = withContext(Dispatchers.Main) {
        appState.lastSelectedFile = file
        file.directory?.let { appState.preferences.setPreviousPdfLocation(it) }

        val tab = CheckTab(file)
        tabs.add(tab)
        selectedIndex = tabs.lastIndex

        tab.loadJob = scope.launch { loadTab(tab) }
    }

    private suspend fun loadTab(tab: CheckTab) = coroutineScope {
        tab.isLoading = true
        tab.xml = null
        tab.html = null
        tab.validation = null

        val file = tab.file

        // Validation doesn't depend on the extracted XML, so it starts right away
        // and runs alongside XML extraction and HTML rendering.
        launch {
            tab.validation = InvoiceDocuments.validation(file)
            tab.filterType = ValidationType.entries.toList()
            tab.filterSeverity = ValidationSeverity.entries.toList()
        }

        // Phase 1: XML, so the viewer can show it immediately.
        try {
            tab.xml = InvoiceDocuments.source(file).prettyXml
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            tab.isLoading = false
        }

        // Phase 2: HTML.
        loadHtml(tab, file)
    }

    /** Renders the HTML view of [tab] in the current app language. On failure the old HTML stays. */
    private suspend fun loadHtml(tab: CheckTab, file: PlatformFile) {
        try {
            tab.html = InvoiceDocuments.html(file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Renders the HTML view of every open tab again, e.g. after the app language changed.
     * Each tab keeps showing its current HTML until the new one is ready. A tab that is still
     * loading finishes first and is then rendered again, so it ends up in the new language too.
     */
    fun refreshHtml() {
        for (tab in tabs) {
            val file = tab.file
            val previous = tab.loadJob
            tab.loadJob = scope.launch {
                try {
                    previous?.join()
                } catch (e: CancellationException) {
                    // Tab closed while waiting: stop the earlier loading as well.
                    previous?.cancel()
                    throw e
                }
                loadHtml(tab, file)
            }
        }
    }

    /**
     * Loads every tab showing the file at [path] again (XML, HTML and validation), e.g. after
     * the file was changed on disk.
     */
    fun reloadFile(path: String) {
        for (tab in tabs) {
            if (tab.file.file.absolutePath != path) continue
            tab.loadJob?.cancel()
            tab.loadJob = scope.launch { loadTab(tab) }
        }
    }

    /** Tab whose validation report is being rendered as PDF right now, for a busy indicator. */
    var exportingPdfTab by mutableStateOf<CheckTab?>(null)
        private set

    /** Saves Mustang's XML validation report for [tab]'s file where the user picks. */
    suspend fun exportXmlReport(tab: CheckTab) {
        val report = xmlReport(tab) ?: return
        saveReport(tab, report.toByteArray(Charsets.UTF_8), "xml", Res.string.AppCheckSummaryExport)
    }

    /**
     * Saves the validation report for [tab]'s file as PDF where the user picks. The PDF is
     * rendered before the save dialog opens, so a failure never leaves an empty file behind.
     */
    suspend fun exportPdfReport(tab: CheckTab) {
        val pdf = renderReportPdf(tab) ?: return
        saveReport(tab, pdf, "pdf", Res.string.AppCheckSummaryExportPdf)
    }

    /** Save dialog next to the checked file; a message titled [title] names the saved file. */
    private suspend fun saveReport(tab: CheckTab, bytes: ByteArray, extension: String, title: StringResource) {
        val saved = FileKit.saveFile(
            bytes = bytes,
            baseName = tab.file.name.substringBeforeLast(".").plus("_validation"),
            extension = extension,
            initialDirectory = tab.file.path,
        ) ?: return
        showInfoMessage(
            title = getString(title).title(),
            text = getString(Res.string.AppExportSaved, saved.path ?: saved.name),
        )
    }

    /** Mustang's XML report for [tab]; reuses the validation result if there is one. */
    private suspend fun xmlReport(tab: CheckTab): String? =
        tab.validation?.xmlReport ?: getValidationXmlReport(tab.file)

    /** The report for [tab] as PDF, with a busy indicator; says so if it can't be created. */
    private suspend fun renderReportPdf(tab: CheckTab): ByteArray? {
        exportingPdfTab = tab
        val pdf = try {
            xmlReport(tab)?.let { renderValidationReportPdf(it) }
        } finally {
            exportingPdfTab = null
        }
        if (pdf == null) {
            showWarningMessage(
                title = getString(Res.string.AppCheckSummaryExportPdf).title(),
                text = getString(Res.string.AppExportPdfFailed),
            )
        }
        return pdf
    }
}
