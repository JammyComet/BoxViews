package com.example.boxview.modelo

// Modelo: Entidades de campañas e inventarios mensuales.
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Campaña mensual. Un estante cuenta una sola vez, aunque se cierre en otro día.
data class CampaniaMensual(
    val id: Long = 0,
    val tipo: String,
    val ubicacionId: Long,
    val sucursalId: Long,
    val mes: String,
    val estado: String = "ABIERTA",
    val fechaInicio: Long = System.currentTimeMillis(),
    val fechaFinal: Long? = null,
    val revision: String = "NUEVO",
    val revisadaPor: Long? = null,
    val fechaRevision: Long? = null
)

data class ZonaCampania(
    val campaniaId: Long,
    val posicionId: Long,
    val ruta: String,
    val estado: String = "PENDIENTE",
    val inventarioId: Long? = null,
    val fechaConteo: Long? = null
)

data class DetalleCampania(
    val id: Long = 0,
    val campaniaId: Long,
    val inventarioId: Long,
    val posicionId: Long,
    val codigo: String,
    val producto: String,
    val ruta: String,
    val cantidadSistema: Int,
    val cantidadContada: Int?,
    val ajusteAplicado: Boolean,
    val fechaCierre: Long
)

fun mesInventarioActual(): String = SimpleDateFormat("yyyy-MM", Locale.ROOT).format(Date())

fun mesCampaniaInventario(nombre: String): String {
    val meses = listOf(
        "enero",
        "febrero",
        "marzo",
        "abril",
        "mayo",
        "junio",
        "julio",
        "agosto",
        "septiembre",
        "octubre",
        "noviembre",
        "diciembre"
    )
    val coincidencia = Regex("^(\\p{L}+)\\s+(20\\d{2})(?:\\b|\\s|-)", RegexOption.IGNORE_CASE).find(nombre.trim())
    if (coincidencia != null) {
        val numero = meses.indexOf(coincidencia.groupValues[1].lowercase(Locale.ROOT))
        if (numero >= 0) return "${coincidencia.groupValues[2]}-${(numero + 1).toString().padStart(2, '0')}"
    }
    return ""
}
