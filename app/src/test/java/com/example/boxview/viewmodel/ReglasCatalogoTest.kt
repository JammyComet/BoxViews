package com.example.boxview.viewmodel

import org.junit.Test
import org.junit.Assert.*

class ReglasCatalogoTest {
    @Test
    fun normalizaCodigo() {
        // Arrange
        val entrada = " rop-001 "

        // Act
        val codigo = normalizarCodigoCatalogo(entrada)

        // Assert
        assertEquals("ROP-001", codigo)
        assertTrue(codigoCatalogoValido(codigo))
    }

    @Test
    fun rechazaQrCaja() {
        // Arrange
        val lectura = "CAJ-001"

        // Act
        val validacion = runCatching { validarContenidoQr(lectura) }

        // Assert
        assertTrue(validacion.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun soloCoincideQrVinculado() {
        // Arrange
        val codigo = " QR-123 "

        // Act
        val coincide = coincideQrVinculado(codigo, "qr-123")
        val sinQr = coincideQrVinculado("ROP-001", null)

        // Assert
        assertTrue(coincide)
        assertFalse(sinQr)
    }
}
