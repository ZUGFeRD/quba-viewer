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

import java.awt.KeyboardFocusManager
import javax.swing.JOptionPane
import javax.swing.SwingUtilities

actual fun showWarningMessage(title: String, text: String) =
    showMessage(title, text, JOptionPane.WARNING_MESSAGE)

actual fun showInfoMessage(title: String, text: String) =
    showMessage(title, text, JOptionPane.INFORMATION_MESSAGE)

private fun showMessage(title: String, text: String, type: Int) {
    SwingUtilities.invokeLater {
        val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        JOptionPane.showMessageDialog(parent, text, title, type)
    }
}
