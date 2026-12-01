package com.example.boxview.remoto

import org.junit.Assert.*
import org.junit.Test

class IdentidadSesionTest {
    @Test fun rolesYGerencia() {
        for (rol in listOf("ADMIN_SUCURSAL", "JEFE_BODEGA", "OPERADOR_BODEGA", "JEFE_TIENDA", "TRABAJADOR_TIENDA"))
            assertTrue(IdentidadSesion.compatible("a@b.cl", rol, 1, "A@B.CL", rol, true, setOf(1)))
        assertTrue(IdentidadSesion.compatible("g@b.cl", "GERENCIA", null, "g@b.cl", "GERENTE", true, emptySet()))
    }
    @Test fun rechazaSucursalAjena() {
        assertFalse(IdentidadSesion.compatible("a@b.cl", "ADMIN_SUCURSAL", 2, "a@b.cl", "ADMIN_SUCURSAL", true, setOf(1)))
    }
    @Test fun rechazaRolDistintoODesconocido() {
        assertFalse(IdentidadSesion.compatible("a@b.cl", "JEFE_TIENDA", 1, "a@b.cl", "TRABAJADOR_TIENDA", true, setOf(1)))
        assertFalse(IdentidadSesion.compatible("a@b.cl", "INVALIDO", 1, "a@b.cl", "INVALIDO", true, setOf(1)))
    }
    @Test fun rechazaCorreoDistintoOInactivo() {
        assertFalse(IdentidadSesion.compatible("a@b.cl", "ADMIN_SUCURSAL", 1, "c@b.cl", "ADMIN_SUCURSAL", true, setOf(1)))
        assertFalse(IdentidadSesion.compatible("a@b.cl", "ADMIN_SUCURSAL", 1, "a@b.cl", "ADMIN_SUCURSAL", false, setOf(1)))
    }
    @Test fun sucursalEsObligatoriaSalvoGerencia() {
        assertFalse(IdentidadSesion.compatible("a@b.cl", "ADMIN_SUCURSAL", null, "a@b.cl", "ADMIN_SUCURSAL", true, setOf(1)))
        assertFalse(IdentidadSesion.compatible("g@b.cl", "GERENCIA", 1, "g@b.cl", "GERENTE", true, setOf(1)))
    }
}
