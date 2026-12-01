package com.example.boxview.remoto

import retrofit2.HttpException
import java.io.IOException
import com.google.gson.JsonParser
import com.example.boxview.mensajeErrorUsuario

fun mensajeServidor(error: Exception): String = when (error) {
    is HttpException -> when (error.code()) {
        401 -> "Sesión vencida o credenciales incorrectas."
        403 -> "No tienes permiso para esta operación."
        404 -> "El registro no está disponible."
        409, 422, 400 -> runCatching {
            JsonParser.parseString(error.response()?.errorBody()?.string().orEmpty()).asJsonObject
                .get("mensaje").asString.take(200)
        }.getOrDefault("Revisa los datos o actualiza antes de reintentar.")
        else -> "Error del servidor (${error.code()})."
    }
    is IOException -> "No hay conexión o no se confirmó el resultado. Actualiza antes de repetir la operación."
    else -> mensajeErrorUsuario(error, "No se pudo completar la operación.")
}
