package com.example.boxview.remoto

import java.net.URI

/**
 * Configuración de la API remota. HTTP únicamente para direcciones privadas
 * durante el desarrollo (Android emulado o LAN); en release se exige HTTPS.
 */
object ServidorUrl {
    fun normalizar(texto: String, permitirHttpLocal: Boolean): String {
        val entrada = texto.trim()
        require(entrada.isNotEmpty()) { "Escribe la dirección del servidor." }
        val uri = try { URI(entrada) } catch (_: Exception) {
            throw IllegalArgumentException("La dirección del servidor no es válida.")
        }
        val esquema = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        require(esquema == "https" || esquema == "http") { "Usa una dirección http:// o https://." }
        require(!host.isNullOrBlank() && uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
                (uri.path.isNullOrBlank() || uri.path == "/")) {
            "Escribe solo la dirección y el puerto del servidor."
        }
        require(uri.port in -1..65535 && uri.port != 0) { "El puerto del servidor no es válido." }
        if (esquema == "http") {
            val local = host == "10.0.2.2" || host == "localhost" || host == "127.0.0.1" ||
                Regex("10\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}").matches(host) ||
                Regex("192\\.168\\.[0-9]{1,3}\\.[0-9]{1,3}").matches(host) ||
                Regex("172\\.(1[6-9]|2[0-9]|3[01])\\.[0-9]{1,3}\\.[0-9]{1,3}").matches(host)
            require(permitirHttpLocal && local) { "HTTP solo se permite para el servidor local en modo desarrollo. Usa HTTPS." }
        }
        return entrada.trimEnd('/') + "/"
    }
}
