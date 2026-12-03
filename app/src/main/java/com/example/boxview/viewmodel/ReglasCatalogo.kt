package com.example.boxview.viewmodel

import java.util.Locale

/** Reglas puras del catálogo; se pueden probar sin Android ni Room. */
fun limpiarTextoCatalogo(texto: String): String =
    texto.trim().replace(Regex("\\s+"), " ")

fun normalizarCodigoCatalogo(texto: String): String = texto.trim().uppercase(Locale.ROOT)

fun codigoCatalogoValido(codigo: String): Boolean =
    codigo.matches(Regex("[A-Z0-9][A-Z0-9._-]{2,39}"))

fun crearCodigoCatalogoAutomatico(numero: Long): String =
    "ROP-" + numero.toString().padStart(3, '0')

fun validarCamposCatalogo(nombre: String, categoria: String, minimo: Int) {
    require(nombre.length in 3..80) { "El nombre debe tener entre 3 y 80 caracteres" }
    require(categoria.length in 2..40) { "La categoría debe tener entre 2 y 40 caracteres" }
    require(minimo in 0..100000) { "El mínimo debe estar entre 0 y 100000" }
}

/** Solo el QR actualmente vinculado valida un escaneo; el código se escribe manualmente. */
fun coincideQrVinculado(lectura: String, qrVinculado: String?): Boolean =
    !qrVinculado.isNullOrBlank() && lectura.trim().equals(qrVinculado, ignoreCase = true)

fun validarContenidoQr(lectura: String): String {
    val valor = lectura.trim()
    require(valor.length in 3..160 && valor.none { it.isISOControl() }) {
        "El QR debe contener entre 3 y 160 caracteres legibles"
    }
    require(!valor.startsWith("CAJ-", ignoreCase = true)) {
        "El QR pertenece a una caja, no a un producto"
    }
    return valor
}
