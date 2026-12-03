package com.example.boxview

import retrofit2.HttpException
import org.json.JSONObject

// Convierte errores inesperados en mensajes comprensibles para quien usa BoxView.
private val detallesTecnicos = listOf(
    "logcat",
    "sqlite",
    "room",
    "android.",
    "androidx.",
    "java.",
    "kotlin.",
    "exception",
    "database",
    "constraint",
    "foreign key",
    "migration",
    "migración",
    "stacktrace",
    ".kt",
    ".db",
    "demostración",
    "datos iniciales",
    "\n",
    "\r"
)

// Mensajes de error para la interfaz.
fun mensajeErrorUsuario(error: Throwable, mensajeAlternativo: String): String {
    if (error is HttpException) {
        val mensaje = runCatching {
            error.response()?.errorBody()?.string()?.let { JSONObject(it).optString("mensaje") }
        }.getOrNull()?.trim().orEmpty()
        if (mensaje.length in 1..140 && detallesTecnicos.none { mensaje.contains(it, ignoreCase = true) }) return mensaje
        if (error.code() == 401) {
            com.example.boxview.modelo.remote.DatosRemotos.registrarSesionVencida()
            return "Credenciales incorrectas o sesión vencida"
        }
        if (error.code() == 403) return "No tienes permiso para realizar esta operación"
    }
    val detalle = error.message?.trim().orEmpty()
    val validacion = error is IllegalArgumentException || error is IllegalStateException
    val esTecnico = detallesTecnicos.any { detalle.contains(it, ignoreCase = true) }
    return if (validacion && detalle.length in 1..140 && !esTecnico) detalle else mensajeAlternativo
}
