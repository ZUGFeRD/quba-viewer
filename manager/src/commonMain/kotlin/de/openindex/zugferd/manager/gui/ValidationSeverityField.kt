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

package de.openindex.zugferd.manager.gui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.openindex.zugferd.manager.model.ValidationSeverity
import de.openindex.zugferd.quba.generated.resources.Res
import de.openindex.zugferd.quba.generated.resources.ValidationSeverity
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

@Composable
@Suppress("unused")
fun ValidationSeverityField(
    label: StringResource,
    value: ValidationSeverity? = null,
    options: Map<ValidationSeverity, StringResource> = buildMap {
        ValidationSeverity.entries.forEach { e -> put(e, e.title) }
    },
    requiredIndicator: Boolean = false,
    onSelect: (ValidationSeverity) -> Unit,
    modifier: Modifier = Modifier,
) = DropDown(
    label = label,
    value = value,
    options = options,
    requiredIndicator = requiredIndicator,
    onSelect = onSelect,
    modifier = modifier,
)

@Composable
@Suppress("unused")
fun ValidationSeverityField(
    label: PluralStringResource = Res.plurals.ValidationSeverity,
    value: ValidationSeverity? = null,
    options: Map<ValidationSeverity, StringResource> = buildMap {
        ValidationSeverity.entries.forEach { e -> put(e, e.title) }
    },
    requiredIndicator: Boolean = false,
    onSelect: (ValidationSeverity) -> Unit,
    modifier: Modifier = Modifier,
) = DropDown(
    label = label,
    value = value,
    options = options,
    requiredIndicator = requiredIndicator,
    onSelect = onSelect,
    modifier = modifier,
)
