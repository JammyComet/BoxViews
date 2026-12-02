package com.example.boxview.viewmodel

import com.example.boxview.modelo.Bodega
import com.example.boxview.modelo.InventarioDao
import com.example.boxview.modelo.Posicion
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Se prueban las reglas reales, sin ejecutar SQLite ni simular sus resultados finales. */
class PermisosBodegaMockKTest {
    private val dao = mockk<InventarioDao>()
    private fun accesoNormal() {
        coEvery { dao.autorizado(2,1) } returns 1
        coEvery { dao.bodegasActualesEmpleado(2) } returns listOf(Bodega(1,1,"Principal"),Bodega(3,1,"Reserva"))
        coEvery { dao.ordenesActivasOperador(2,1) } returns 0
        coEvery { dao.ingresosPendientesOperador(2,1) } returns 0
        coEvery { dao.periodoPendiente(1,2) } returns 0
    }
    @Test fun permiteRetiroSinPendientesYConOtraBodega() = runBlocking {
        accesoNormal()
        comprobarRetiroOperadorBodega(dao,2,1)
        coVerify(exactly=1) { dao.periodoPendiente(1,2) }
    }
    @Test fun sinAccesoNoConsultaAsignaciones() = runBlocking {
        coEvery { dao.autorizado(2,1) } returns 0
        assertTrue(runCatching { comprobarRetiroOperadorBodega(dao,2,1) }.exceptionOrNull() is IllegalArgumentException)
        coVerify(exactly=0) { dao.bodegasActualesEmpleado(any()) }
    }
    @Test fun ultimaBodegaActivaNoSeRetira() = runBlocking {
        accesoNormal()
        coEvery { dao.bodegasActualesEmpleado(2) } returns listOf(Bodega(1,1,"Principal"),Bodega(3,1,"Reserva",false))
        assertTrue(runCatching { comprobarRetiroOperadorBodega(dao,2,1) }.isFailure)
        coVerify(exactly=0) { dao.ordenesActivasOperador(any(),any()) }
    }
    @Test fun despachoPendienteBloqueaRetiro() = runBlocking {
        accesoNormal(); coEvery { dao.ordenesActivasOperador(2,1) } returns 1
        assertTrue(runCatching { comprobarRetiroOperadorBodega(dao,2,1) }.isFailure)
        coVerify(exactly=0) { dao.ingresosPendientesOperador(any(),any()) }
    }
    @Test fun recepcionPendienteBloqueaRetiro() = runBlocking {
        accesoNormal(); coEvery { dao.ingresosPendientesOperador(2,1) } returns 1
        assertTrue(runCatching { comprobarRetiroOperadorBodega(dao,2,1) }.isFailure)
        coVerify(exactly=0) { dao.periodoPendiente(any(),any()) }
    }
    @Test fun inventarioPendienteBloqueaRetiro() = runBlocking {
        accesoNormal(); coEvery { dao.periodoPendiente(1,2) } returns 1
        assertTrue(runCatching { comprobarRetiroOperadorBodega(dao,2,1) }.isFailure)
        coVerify(exactly=1) { dao.periodoPendiente(1,2) }
    }
    @Test fun ubicacionRespetaCategoriaDeSeccion() = runBlocking {
        val estante = Posicion(2,1,"A1",padreId=1)
        coEvery { dao.posicionPorId(1) } returns Posicion(1,1,"Sección A · Vestuario",tipo="SECCION")
        assertTrue(posicionCompatibleBodega(dao,estante,"vestuario"))
        assertFalse(posicionCompatibleBodega(dao,estante,"Calzado"))
        assertFalse(posicionCompatibleBodega(dao,estante.copy(activa=false),"Vestuario"))
        assertTrue(posicionCompatible("Sección B · Reserva","Calzado"))
        coVerify(exactly=2) { dao.posicionPorId(1) }
    }
    @Test fun cicloDeUbicacionesSeRechaza() = runBlocking {
        val estante = Posicion(2,1,"A1",padreId=3)
        coEvery { dao.posicionPorId(3) } returns Posicion(3,1,"A2",padreId=2)
        coEvery { dao.posicionPorId(2) } returns estante
        assertFalse(posicionCompatibleBodega(dao,estante,"Vestuario"))
    }
}
