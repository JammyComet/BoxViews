package com.example.boxview.ui.components

// Componente: Muestra nombres claros en el historial.

/** Formatea los motivos históricos sin modificar los registros del servidor. */
fun motivoVisibleHistorial(motivo: String, tipo: String): String {
    val limpio = motivo.trim()
    return when {
        limpio.equals("Venta registrada en la demostración inicial", ignoreCase = true) -> "Venta registrada"
        limpio.equals("Prenda dañada, baja inicial de demostración", ignoreCase = true) -> "Prenda dañada"
        limpio.contains("demostración inicial", ignoreCase = true) && tipo == "VENTA" -> "Venta registrada"
        else -> limpio
    }
}

// Los estados internos se conservan; solo se traduce su presentación.
fun nombreEstadoVisible(estado: String): String = when (estado) {
    "ORDEN_ASIGNADA" -> "Por preparar"
    "PENDIENTE_REVISION" -> "Pendiente de revisión"
    "EN_TRANSITO" -> "En tránsito"
    "EN_REVISION" -> "En revisión"
    "CON_DIFERENCIA" -> "Con diferencias"
    else -> estado.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
}
