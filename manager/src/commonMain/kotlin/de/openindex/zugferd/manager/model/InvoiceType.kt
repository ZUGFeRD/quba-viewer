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

package de.openindex.zugferd.manager.model

import de.openindex.zugferd.manager.utils.getString
import org.quba.viewer.quba.generated.resources.InvoiceType_380
import org.quba.viewer.quba.generated.resources.InvoiceType_381
import org.quba.viewer.quba.generated.resources.InvoiceType_384
import org.quba.viewer.quba.generated.resources.InvoiceType_386
import org.quba.viewer.quba.generated.resources.InvoiceType_389
import org.quba.viewer.quba.generated.resources.Res
import org.jetbrains.compose.resources.StringResource

/**
 * BT-3
 */
enum class InvoiceType(
    val code: String,
    val title: StringResource
) {
    /**
     * Commercial Invoice / Handelsrechnung
     */
    INVOICE(
        code = "380",
        title = Res.string.InvoiceType_380,
    ),

    /**
     * Credit Note / Gutschrift
     */
    CREDIT_NOTE(
        code = "381",
        title = Res.string.InvoiceType_381,
    ),

    /**
     * Corrected Invoice / Korrekturrechnung
     */
    CORRECTED_INVOICE(
        code = "384",
        title = Res.string.InvoiceType_384,
    ),

    /**
     * Prepayment Invoice / Vorauszahlungsrechnung
     */
    PREPAYMENT_INVOICE(
        code = "386",
        title = Res.string.InvoiceType_386,
    ),

    /**
     * Self-Billed Invoice / Selbstberechnete Rechnung
     */
    SELF_BILLED_INVOICE(
        code = "389",
        title = Res.string.InvoiceType_389,
    ),

    ;

    @Suppress("unused")
    suspend fun translateTitle(): String = getString(title)

    companion object {
        @Suppress("unused")
        fun getByCode(code: String?): InvoiceType? =
            if (code != null)
                InvoiceType.entries.firstOrNull { it.code == code }
            else
                null
    }
}
