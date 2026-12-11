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

import de.openindex.zugferd.quba.generated.resources.AppTabClose
import de.openindex.zugferd.quba.generated.resources.AppTabListEmpty
import de.openindex.zugferd.quba.generated.resources.AppTabListSearch
import de.openindex.zugferd.quba.generated.resources.AppTabListTitle
import de.openindex.zugferd.quba.generated.resources.Res
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Font
import java.awt.Graphics
import java.awt.KeyboardFocusManager
import java.awt.Point
import java.awt.Window
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.BorderFactory
import javax.swing.DefaultListModel
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JPopupMenu
import javax.swing.JScrollPane
import javax.swing.JTextField
import javax.swing.ListCellRenderer
import javax.swing.ListSelectionModel
import javax.swing.SwingUtilities
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/** From this many tabs on, the list gets a search field. */
private const val SEARCH_FROM_TABS = 8

/** Rows shown before the list scrolls. */
private const val MAX_VISIBLE_ROWS = 15

/** Width of the close mark at the right end of each row, in pixels. */
private const val CLOSE_AREA_WIDTH = 28

private const val LIST_WIDTH = 380

/**
 * Lists all open tabs with their full file names, for when the tab bar is too narrow to show
 * them. A click selects a tab, a click on × closes it; with many tabs a search field filters
 * the list (Enter opens the first hit).
 *
 * A native Swing popup like [showTabContextMenu]: as a heavyweight window it stays above the
 * embedded Chromium view, which would cover a Compose popup.
 */
fun showTabListPopup(
    screenX: Int,
    screenY: Int,
    names: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
) {
    SwingUtilities.invokeLater {
        val window = KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow
            ?: return@invokeLater
        TabListPopup(names, selectedIndex, onSelect, onClose).show(window, screenX, screenY)
    }
}

private class TabListPopup(
    private val names: List<String>,
    private val activeIndex: Int,
    private val onSelect: (Int) -> Unit,
    private val onClose: (Int) -> Unit,
) {
    private val popup = JPopupMenu().apply { isLightWeightPopupEnabled = false }

    /** Tab indices of the rows currently shown. */
    private val rows = DefaultListModel<Int>()

    private val list = JList(rows).apply {
        selectionMode = ListSelectionModel.SINGLE_SELECTION
        visibleRowCount = minOf(names.size, MAX_VISIBLE_ROWS)
        fixedCellWidth = LIST_WIDTH
        cellRenderer = TabRowRenderer(names, activeIndex)
    }

    private val emptyLabel = JLabel(getStringBlocking(Res.string.AppTabListEmpty).title()).apply {
        border = BorderFactory.createEmptyBorder(6, 10, 6, 10)
        isVisible = false
    }

    private val search: JTextField? =
        if (names.size >= SEARCH_FROM_TABS) createSearchField() else null

    init {
        addListHandlers()
        showMatching("")
        popup.add(createHeader())
        popup.add(JScrollPane(list).apply { border = BorderFactory.createEmptyBorder() })
        popup.add(emptyLabel)
    }

    fun show(window: Window, screenX: Int, screenY: Int) {
        val windowLoc = window.locationOnScreen
        popup.show(window, screenX - windowLoc.x, screenY - windowLoc.y)
        list.ensureIndexIsVisible(list.selectedIndex)
        (search ?: list).requestFocusInWindow()
    }

    private fun choose(row: Int, close: Boolean) {
        if (row !in 0 until rows.size()) return
        popup.isVisible = false
        if (close) onClose(rows[row]) else onSelect(rows[row])
    }

    private fun showMatching(query: String) {
        rows.clear()
        names.indices
            .filter { query.isBlank() || names[it].contains(query.trim(), ignoreCase = true) }
            .forEach(rows::addElement)
        list.selectedIndex = rows.indexOf(activeIndex).takeIf { it >= 0 } ?: 0
        emptyLabel.isVisible = rows.isEmpty
    }

    private fun moveSelection(by: Int) {
        if (rows.isEmpty) return
        list.selectedIndex = (list.selectedIndex + by).coerceIn(0, rows.size() - 1)
        list.ensureIndexIsVisible(list.selectedIndex)
    }

    /** Row under [point], or -1. */
    private fun rowAt(point: Point): Int {
        val row = list.locationToIndex(point)
        return if (row >= 0 && list.getCellBounds(row, row)?.contains(point) == true) row else -1
    }

    private fun isOnCloseMark(row: Int, point: Point): Boolean {
        val bounds = list.getCellBounds(row, row) ?: return false
        return point.x >= bounds.maxX - CLOSE_AREA_WIDTH
    }

    private fun addListHandlers() {
        list.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                val row = rowAt(e.point)
                if (row >= 0) choose(row, close = isOnCloseMark(row, e.point))
            }
        })
        list.addMouseMotionListener(object : MouseAdapter() {
            override fun mouseMoved(e: MouseEvent) {
                val row = rowAt(e.point)
                if (row >= 0) list.selectedIndex = row
                list.toolTipText = when {
                    row < 0 -> null
                    isOnCloseMark(row, e.point) -> getStringBlocking(Res.string.AppTabClose).title()
                    else -> names[rows[row]]
                }
            }
        })
        list.addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                if (e.keyCode == KeyEvent.VK_ENTER) choose(list.selectedIndex, close = false)
            }
        })
    }

    private fun createHeader() = JPanel(BorderLayout()).apply {
        isOpaque = false
        add(JLabel("${getStringBlocking(Res.string.AppTabListTitle).title()} (${names.size})").apply {
            font = font.deriveFont(Font.BOLD)
            border = BorderFactory.createEmptyBorder(6, 10, 6, 10)
        }, BorderLayout.NORTH)
        search?.let { field ->
            add(JPanel(BorderLayout()).apply {
                isOpaque = false
                border = BorderFactory.createEmptyBorder(0, 8, 6, 8)
                add(field, BorderLayout.CENTER)
            }, BorderLayout.SOUTH)
        }
    }

    private fun createSearchField() = HintTextField(getStringBlocking(Res.string.AppTabListSearch).title()).apply {
        document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = showMatching(text)
            override fun removeUpdate(e: DocumentEvent) = showMatching(text)
            override fun changedUpdate(e: DocumentEvent) = showMatching(text)
        })
        addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                when (e.keyCode) {
                    KeyEvent.VK_ENTER -> choose(maxOf(list.selectedIndex, 0), close = false)
                    KeyEvent.VK_DOWN -> moveSelection(1)
                    KeyEvent.VK_UP -> moveSelection(-1)
                }
            }
        })
    }
}

/** One row: file type, file name (bold for the active tab) and the close mark. */
private class TabRowRenderer(
    private val names: List<String>,
    private val activeIndex: Int,
) : ListCellRenderer<Int> {
    private val typeLabel = JLabel().apply { border = BorderFactory.createEmptyBorder(0, 0, 0, 8) }
    private val nameLabel = JLabel()
    private val closeLabel = JLabel("×", JLabel.CENTER).apply {
        preferredSize = java.awt.Dimension(CLOSE_AREA_WIDTH, 0)
    }
    private val row = JPanel(BorderLayout()).apply {
        border = BorderFactory.createEmptyBorder(4, 10, 4, 0)
        add(typeLabel, BorderLayout.WEST)
        add(nameLabel, BorderLayout.CENTER)
        add(closeLabel, BorderLayout.EAST)
    }

    override fun getListCellRendererComponent(
        list: JList<out Int>,
        value: Int,
        index: Int,
        isSelected: Boolean,
        cellHasFocus: Boolean,
    ): Component {
        val fileName = names[value]
        typeLabel.text = fileName.substringAfterLast('.', "").uppercase().take(4)
        nameLabel.text = fileName
        nameLabel.font = list.font.deriveFont(if (value == activeIndex) Font.BOLD else Font.PLAIN)
        val foreground = if (isSelected) list.selectionForeground else list.foreground
        row.background = if (isSelected) list.selectionBackground else list.background
        nameLabel.foreground = foreground
        closeLabel.foreground = foreground
        typeLabel.foreground = if (isSelected) foreground else java.awt.Color.GRAY
        return row
    }
}

/** Text field that shows [hint] in grey while it is empty. */
private class HintTextField(private val hint: String) : JTextField(24) {
    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        if (text.isNotEmpty()) return
        g.color = java.awt.Color.GRAY
        g.font = font
        val metrics = g.fontMetrics
        g.drawString(hint, insets.left + 2, (height - metrics.height) / 2 + metrics.ascent)
    }
}
