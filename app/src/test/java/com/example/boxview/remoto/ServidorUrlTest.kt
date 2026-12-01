package com.example.boxview.remoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ServidorUrlTest {
    @Test fun aceptaEmuladorSoloEnDebug() {
        assertEquals("http://10.0.2.2:8080/", ServidorUrl.normalizar("http://10.0.2.2:8080", true))
        assertThrows(IllegalArgumentException::class.java) {
            ServidorUrl.normalizar("http://10.0.2.2:8080", false)
        }
    }

    @Test fun aceptaHttpsYRechazaCredencialesEnUrl() {
        assertEquals("https://ejemplo.cl/", ServidorUrl.normalizar("https://ejemplo.cl", false))
        assertThrows(IllegalArgumentException::class.java) {
            ServidorUrl.normalizar("https://usuario:clave@ejemplo.cl", false)
        }
    }

    @Test fun noPermiteHttpPublico() {
        assertThrows(IllegalArgumentException::class.java) {
            ServidorUrl.normalizar("http://ejemplo.cl:8080", true)
        }
    }
}
