package com.example.boxview.remoto

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SesionServidorRepositoryTest {
    private class ApiFalsa : BoxViewApi {
        var login = 0
        var perfiles = 0
        var logout = 0
        var encabezado = ""
        var perfil = UsuarioServidorResponse(44, "admin@boxview.cl", "ADMIN_SUCURSAL", 1)
        var fallaLogout = false
        override suspend fun estado() = EstadoServidorResponse("BoxView", "OK")
        override suspend fun iniciarSesion(datos: LoginServidorRequest): SesionServidorResponse {
            login++
            return SesionServidorResponse("token-prueba", "Bearer", "2030-01-01T00:00:00Z", 44, datos.correo, "ADMIN_SUCURSAL", 1)
        }
        override suspend fun perfil(autorizacion: String): UsuarioServidorResponse {
            perfiles++; encabezado = autorizacion; return perfil
        }
        override suspend fun catalogo(autorizacion: String): List<ProductoServidorResponse> {
            encabezado = autorizacion; return emptyList()
        }
        private val producto = ProductoServidorResponse(17, "ROP-017", "Polera", "Vestuario", 3, null, 1, true)
        override suspend fun catalogoAdministracion(autorizacion: String, incluirInactivos: Boolean): List<ProductoServidorResponse> {
            encabezado = autorizacion; check(incluirInactivos); return listOf(producto)
        }
        override suspend fun editarProducto(autorizacion: String, id: Long, datos: EditarProductoServidorRequest): ProductoServidorResponse {
            encabezado = autorizacion; check(id == producto.id); return producto.copy(nombre = datos.nombre, categoria = datos.categoria, minimo = datos.minimo)
        }
        override suspend fun desactivarProducto(autorizacion: String, id: Long) { encabezado = autorizacion; check(id == producto.id) }
        override suspend fun reactivarProducto(autorizacion: String, id: Long): ProductoServidorResponse { encabezado = autorizacion; check(id == producto.id); return producto }
        override suspend fun estadoEmpleado(autorizacion: String, datos: EstadoEmpleadoServidorRequest) { encabezado = autorizacion }
        override suspend fun registrarEmpleado(autorizacion: String, datos: AltaEmpleadoServidorRequest) { encabezado = autorizacion }
        override suspend fun cambiarClave(autorizacion: String, datos: CambiarClaveServidorRequest) { encabezado = autorizacion }
        override suspend fun cerrarSesion(autorizacion: String) {
            logout++; encabezado = autorizacion
            if (fallaLogout) throw IOException("sin conexión")
        }
    }
    @Test fun unaSesionReutilizaTokenYRevocaAlSalir() = runBlocking {
        val api = ApiFalsa(); val repo = SesionServidorRepository { api }
        assertEquals(44L, repo.iniciar("admin@boxview.cl", "clave").usuarioId)
        repo.catalogo(); repo.verificar()
        assertEquals(1, api.login); assertEquals(2, api.perfiles)
        assertEquals("Bearer token-prueba", api.encabezado)
        assertTrue(repo.cerrar()); assertEquals(1, api.logout)
        assertTrue(runCatching { repo.catalogo() }.isFailure)
    }
    @Test fun perfilIncompatibleRevocaSesion() = runBlocking {
        val api = ApiFalsa(); val repo = SesionServidorRepository { api }
        api.perfil = api.perfil.copy(sucursalId = 2)
        assertTrue(runCatching { repo.iniciar("admin@boxview.cl", "clave") }.isFailure)
        assertEquals(1, api.logout)
        assertTrue(runCatching { repo.verificar() }.isFailure)
    }
    @Test fun logoutSinConexionDescartaTokenLocal() = runBlocking {
        val api = ApiFalsa(); val repo = SesionServidorRepository { api }
        repo.iniciar("admin@boxview.cl", "clave"); api.fallaLogout = true
        assertFalse(repo.cerrar())
        assertTrue(runCatching { repo.catalogo() }.isFailure)
    }
    @Test fun catalogoYClaveReutilizanSesion() = runBlocking {
        val api = ApiFalsa(); val repo = SesionServidorRepository { api }
        assertTrue(runCatching { repo.catalogoAdministracion() }.isFailure)
        repo.iniciar("admin@boxview.cl", "clave")
        assertEquals(17L, repo.catalogoAdministracion().single().id)
        assertEquals("Camisa", repo.editarProducto(17, EditarProductoServidorRequest("Camisa", "Vestuario", 2)).nombre)
        repo.desactivarProducto(17); assertTrue(repo.reactivarProducto(17).activo)
        repo.registrarEmpleado("nuevo@boxview.cl", "claveNueva123", "OPERADOR_BODEGA")
        repo.estadoEmpleado("nuevo@boxview.cl", false)
        repo.cambiarClave("clave", "claveNueva123")
        assertEquals("Bearer token-prueba", api.encabezado); assertEquals(1, api.login)
        repo.cerrar()
        assertTrue(runCatching { repo.editarProducto(17, EditarProductoServidorRequest("Camisa", "Vestuario", 2)) }.isFailure)
    }
    @Test fun noAbreSegundaSesion() = runBlocking {
        val api = ApiFalsa(); val repo = SesionServidorRepository { api }
        repo.iniciar("admin@boxview.cl", "clave")
        assertTrue(runCatching { repo.iniciar("admin@boxview.cl", "clave") }.isFailure)
        assertEquals(1, api.login)
        assertTrue(repo.cerrar())
    }
}
