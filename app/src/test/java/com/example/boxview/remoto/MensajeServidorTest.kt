package com.example.boxview.remoto

import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class MensajeServidorTest {
    private fun http(codigo: Int, cuerpo: String = "{}") =
        HttpException(Response.error<Unit>(codigo, ResponseBody.create(null, cuerpo)))

    @Test fun distingueErroresDeAutenticacionPermisoYRegistro() {
        assertEquals("Sesión vencida o credenciales incorrectas.", mensajeServidor(http(401)))
        assertEquals("No tienes permiso para esta operación.", mensajeServidor(http(403)))
        assertEquals("El registro no está disponible.", mensajeServidor(http(404)))
        assertEquals("Error del servidor (503).", mensajeServidor(http(503)))
    }
    @Test fun erroresDeNegocioMuestranMensajeDelServidor() {
        for (codigo in listOf(400, 409, 422)) {
            assertEquals("Stock insuficiente", mensajeServidor(http(codigo, """{"mensaje":"Stock insuficiente"}""")))
        }
        assertEquals("x".repeat(200), mensajeServidor(http(409, """{"mensaje":"${"x".repeat(250)}"}""")))
    }
    @Test fun erroresSinMensajeUtilTienenAlternativa() {
        for (cuerpo in listOf("{}", "html", "null", "")) {
            assertEquals("Revisa los datos o actualiza antes de reintentar.", mensajeServidor(http(400, cuerpo)))
        }
        assertEquals("No se pudo completar la operación.", mensajeServidor(RuntimeException("detalle interno")))
        assertTrue(mensajeServidor(IOException("timeout")).contains("No hay conexión"))
    }
}
