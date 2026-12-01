package com.example.boxview.viewmodel

import com.example.boxview.remoto.ProductoServidorResponse

data class CatalogoAdminEstado(val productos: List<ProductoServidorResponse> = emptyList(),
    val cargando: Boolean = false, val error: String = "")

fun validarNuevaClave(actual: String, nueva: String) {
    require(actual.isNotBlank()) { "Indica tu contraseña actual" }
    require(nueva.length >= 8 && nueva.toByteArray(Charsets.UTF_8).size <= 72) { "Usa entre 8 caracteres y 72 bytes" }
    require(actual != nueva) { "La contraseña nueva debe ser diferente" }
}
