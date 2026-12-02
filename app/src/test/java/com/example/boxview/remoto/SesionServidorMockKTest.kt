package com.example.boxview.remoto

import io.mockk.*
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Prueba el repositorio real. Se sustituye únicamente el transporte Retrofit. */
class SesionServidorMockKTest {
    private val api = mockk<BoxViewApi>()
    private val correo = "admin@boxview.cl"
    private val token = "Bearer token-test"
    private val login = SesionServidorResponse("token-test", "Bearer", "2030-01-01T00:00:00Z", 4, correo, "ADMIN_SUCURSAL", 1)
    private val perfil = UsuarioServidorResponse(4, correo, "ADMIN_SUCURSAL", 1)
    private val producto = ProductoServidorResponse(9,"ROP-009","Polera","Vestuario",5,"QR-009",1,true)
    private val solicitud = SolicitudServidor(12,1,3,4,"EXTERNO","Compra","PENDIENTE",null,null,null,emptyList())
    private val recepcion = RecepcionServidor(7,12,"LLEGADA","RECIBIDA")
    private val repo = SesionServidorRepository { api }

    private suspend fun entrar() {
        coEvery { api.iniciarSesion(LoginServidorRequest(correo,"clave")) } returns login
        coEvery { api.perfil(token) } returns perfil
        repo.iniciar(" $correo ","clave")
    }
    private fun http(codigo: Int) = HttpException(Response.error<Unit>(codigo, ResponseBody.create(null, "{}")))

    @Test fun stockCombinaCatalogoExistenciasYMinimosConMismoToken() = runBlocking {
        entrar()
        coEvery { api.catalogo(token) } returns listOf(producto)
        coEvery { api.existencias(token,1) } returns listOf(ExistenciaServidor(9,"ROP-009",1,"BODEGA",3,4))
        coEvery { api.minimos(token,1) } returns listOf(MinimoServidor(9,7))
        val stock = repo.stock(1)
        assertEquals(4L, stock.cantidad(9))
        assertEquals(7, stock.alertas().single().minimo)
        coVerifyOrder { api.catalogo(token); api.existencias(token,1); api.minimos(token,1) }
        coVerify(exactly=1) { api.iniciarSesion(any()) }
    }
    @Test fun minimosYRestablecimientoEnvianParametrosExactos() = runBlocking {
        entrar()
        coEvery { api.guardarMinimo(token,1,9,MinimoAlta(8)) } just Runs
        coEvery { api.restaurarMinimo(token,1,9) } just Runs
        coEvery { api.restablecerEmpleado(token,RestablecerEmpleadoAlta("empleado@boxview.cl","nueva123")) } just Runs
        repo.guardarMinimo(1,9,8)
        repo.restaurarMinimo(1,9)
        repo.restablecerEmpleado("empleado@boxview.cl","nueva123")
        coVerifyOrder { api.guardarMinimo(token,1,9,MinimoAlta(8)); api.restaurarMinimo(token,1,9); api.restablecerEmpleado(token,RestablecerEmpleadoAlta("empleado@boxview.cl","nueva123")) }
    }
    @Test fun abastecimientoYRecepcionReutilizanLaSesion() = runBlocking {
        entrar()
        val alta = SolicitudAlta(1,3,"EXTERNO","Compra",null,listOf(LineaAlta(9,null,4,null)))
        val cotizacion = CotizacionAlta("Proveedor", listOf(PrecioAlta(10,5000)))
        val decision = DecisionAlta("APROBADA","OK")
        val confirmacion = ConfirmacionAlta(listOf(LineaConfirmacion(10,4)), "OK")
        val ficha = ProductoSolicitudServidor(9,"ROP-009","Polera","Vestuario",5,"QR-009")
        coEvery { api.crearSolicitud(token,alta) } returns solicitud
        coEvery { api.solicitudes(token,1) } returns listOf(solicitud)
        coEvery { api.todasGerencia(token) } returns listOf(solicitud)
        coEvery { api.pendientes(token) } returns listOf(solicitud)
        coEvery { api.cotizar(token,12,cotizacion) } returns solicitud
        coEvery { api.decidir(token,12,decision) } returns solicitud
        coEvery { api.programar(token,12,ProgramacionAlta(12)) } returns EntregaServidor(12,"PROGRAMADA",12)
        coEvery { api.llegada(token,12,LlegadaAlta("")) } returns recepcion
        coEvery { api.recepcion(token,12) } returns recepcion
        coEvery { api.productosSolicitud(token,12) } returns listOf(ficha)
        coEvery { api.vincular(token,12,9,QrAlta("QR-009")) } returns ficha
        coEvery { api.confirmar(token,12,confirmacion) } returns recepcion
        assertEquals(solicitud,repo.crearSolicitud(alta))
        assertEquals(listOf(solicitud),repo.solicitudes(1))
        assertEquals(listOf(solicitud),repo.todasGerencia())
        assertEquals(listOf(solicitud),repo.pendientes())
        assertEquals(solicitud,repo.cotizar(12,cotizacion))
        assertEquals(solicitud,repo.decidir(12,decision))
        assertEquals(12L,repo.programar(12).entregaCajaId)
        assertEquals(recepcion,repo.llegada(12))
        assertEquals(recepcion,repo.recepcion(12))
        assertEquals(ficha,repo.productosSolicitud(12).single())
        assertEquals(ficha,repo.vincular(12,9,"QR-009"))
        assertEquals(recepcion,repo.confirmar(12,confirmacion))
        coVerify(exactly=1) { api.confirmar(token,12,confirmacion) }
        coVerify(exactly=1) { api.iniciarSesion(any()) }
    }
    @Test fun sinSesionNoEnviaCambiosAlServidor() = runBlocking {
        assertTrue(runCatching { repo.guardarMinimo(1,9,8) }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { repo.confirmar(12,ConfirmacionAlta(emptyList(),"")) }.isFailure)
        coVerify(exactly=0) { api.guardarMinimo(any(),any(),any(),any()) }
        coVerify(exactly=0) { api.confirmar(any(),any(),any()) }
        assertTrue(repo.cerrar())
    }
    @Test fun errorDeRedNoInventaStock() = runBlocking {
        entrar()
        coEvery { api.catalogo(token) } throws IOException("red")
        assertTrue(runCatching { repo.stock(1) }.exceptionOrNull() is IOException)
        coVerify(exactly=0) { api.existencias(any(),any()) }
    }
    @Test fun tokenInvalidoNoConservaSesion() = runBlocking {
        coEvery { api.iniciarSesion(any()) } returns login.copy(tipo="Basic")
        coEvery { api.cerrarSesion(token) } just Runs
        assertTrue(runCatching { repo.iniciar(correo,"clave") }.exceptionOrNull() is IllegalArgumentException)
        coVerify(exactly=0) { api.perfil(any()) }
        coVerify(exactly=1) { api.cerrarSesion(token) }
        assertTrue(runCatching { repo.catalogo() }.isFailure)
    }
    @Test fun cerrarCon401ConsideraSesionRevocada() = runBlocking {
        entrar()
        coEvery { api.cerrarSesion(token) } throws http(401)
        assertTrue(repo.cerrar())
        assertTrue(repo.cerrar())
        coVerify(exactly=1) { api.cerrarSesion(token) }
    }
    @Test fun cerrarCon500NoConfirmaRevocacion() = runBlocking {
        entrar()
        coEvery { api.cerrarSesion(token) } throws http(500)
        assertFalse(repo.cerrar())
        assertFalse(repo.cerrar())
        assertTrue(runCatching { repo.verificar() }.isFailure)
    }
    @Test fun loginRechazadoNoConsultaPerfil() = runBlocking {
        coEvery { api.iniciarSesion(any()) } throws http(401)
        assertTrue(runCatching { repo.iniciar(correo,"incorrecta") }.exceptionOrNull() is HttpException)
        coVerify(exactly=0) { api.perfil(any()) }
        assertTrue(repo.cerrar())
    }

    @Test fun cambiosDeCatalogoYPersonalConservanContratoAutenticado() = runBlocking {
        entrar()
        val cambio=EditarProductoServidorRequest("Polera azul","Vestuario",6)
        val actualizado=producto.copy(nombre="Polera azul",minimo=6)
        val alta=AltaEmpleadoServidorRequest("nuevo@boxview.cl","claveNueva123","OPERADOR_BODEGA")
        val estado=EstadoEmpleadoServidorRequest(alta.correo,false)
        val clave=CambiarClaveServidorRequest("anterior","nueva123")
        coEvery { api.editarProducto(token,9,cambio) } returns actualizado
        coEvery { api.desactivarProducto(token,9) } just Runs
        coEvery { api.reactivarProducto(token,9) } returns actualizado.copy(activo=true)
        coEvery { api.registrarEmpleado(token,alta) } just Runs
        coEvery { api.estadoEmpleado(token,estado) } just Runs
        coEvery { api.cambiarClave(token,clave) } just Runs
        assertEquals(actualizado,repo.editarProducto(9,cambio))
        repo.desactivarProducto(9); assertTrue(repo.reactivarProducto(9).activo)
        repo.registrarEmpleado(alta.correo,alta.contrasena,alta.rol)
        repo.estadoEmpleado(estado.correo,estado.activo)
        repo.cambiarClave(clave.actual,clave.nueva)
        coVerifyOrder { api.editarProducto(token,9,cambio); api.desactivarProducto(token,9); api.reactivarProducto(token,9); api.registrarEmpleado(token,alta); api.estadoEmpleado(token,estado); api.cambiarClave(token,clave) }
        coEvery { api.perfil(token) } returns perfil.copy(rol="JEFE_TIENDA")
        assertTrue(runCatching { repo.verificar() }.isFailure)
        coEvery { api.cerrarSesion(token) } just Runs
        assertTrue(repo.cerrar())
        assertTrue(runCatching { repo.registrarEmpleado(alta.correo,alta.contrasena,alta.rol) }.isFailure)
        coVerify(exactly=1) { api.registrarEmpleado(token,alta) }
    }
}
