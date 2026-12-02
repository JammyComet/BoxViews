package com.example.boxview.viewmodel

import com.example.boxview.modelo.*
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ConsolidacionMensualMockKTest {
    private val db = mockk<AppDatabase>()
    private val dao = mockk<CampaniasMensualesDao>()
    private val campania = CampaniaMensual(id=7,tipo="BODEGA",ubicacionId=3,sucursalId=1,mes="2026-11")
    init { every { db.campaniasMensualesDao() } returns dao }

    @Test fun nuevaCampaniaRegistraTodasLasZonas() = runBlocking {
        coEvery { dao.buscar("BODEGA",3,"2026-11") } returns null
        coEvery { dao.crearCampania(any()) } returns 7
        coEvery { dao.crearZona(any()) } just Runs
        val nueva = ConsolidacionMensual.preparar(db,"BODEGA",3,1,"Noviembre 2026",mapOf(11L to "A",12L to "B"))
        assertEquals(7L,nueva.id)
        assertEquals("2026-11",nueva.mes)
        coVerify(exactly=1) { dao.crearZona(ZonaCampania(7,11,"A")) }
        coVerify(exactly=1) { dao.crearZona(ZonaCampania(7,12,"B")) }
    }
    @Test fun campaniaAbiertaSeReutilizaSinDuplicar() = runBlocking {
        coEvery { dao.buscar("BODEGA",3,"2026-11") } returns campania
        assertEquals(campania,ConsolidacionMensual.preparar(db,"BODEGA",3,1,"Noviembre 2026",emptyMap()))
        coVerify(exactly=0) { dao.crearCampania(any()) }
    }
    @Test fun rechazaMesCerradoYNombreInvalido() = runBlocking {
        coEvery { dao.buscar("BODEGA",3,"2026-11") } returns campania.copy(estado="FINALIZADA")
        assertTrue(runCatching { ConsolidacionMensual.preparar(db,"BODEGA",3,1,"Noviembre 2026",emptyMap()) }.isFailure)
        assertTrue(runCatching { ConsolidacionMensual.preparar(db,"BODEGA",3,1,"Sin fecha",emptyMap()) }.isFailure)
        coVerify(exactly=0) { dao.crearCampania(any()) }
    }
    @Test fun reservaRechazaZonaYaOcupada() = runBlocking {
        coEvery { dao.reservarZona(7,11,4) } returns 0
        assertTrue(runCatching { ConsolidacionMensual.reservar(db,campania,setOf(11L),4) }.isFailure)
        assertTrue(runCatching { ConsolidacionMensual.reservar(db,campania,emptySet(),4) }.isFailure)
        coVerify(exactly=1) { dao.reservarZona(7,11,4) }
    }
    @Test fun liberaSoloConCampania() = runBlocking {
        coEvery { dao.liberarZonas(7,4) } returns 1
        ConsolidacionMensual.liberar(db,null,4)
        ConsolidacionMensual.liberar(db,7,4)
        coVerify(exactly=1) { dao.liberarZonas(7,4) }
    }
    @Test fun resumenNoConfundeFaltanteConZonaSinContar() {
        val filas = listOf(FilaResumenInventario("ROP-1","Polera",10,7),FilaResumenInventario("ROP-1","Polera",5,8),FilaResumenInventario("ROP-1","Polera",4,null))
        val r = resumirProductosInventario(filas).single()
        assertEquals(19,r.sistema); assertEquals(15,r.fisico); assertEquals(0,r.diferencia)
        assertEquals(1,r.registrosSinContar); assertEquals(3,r.faltantesBrutos); assertEquals(3,r.sobrantesBrutos); assertEquals(2,r.lineasConDiferencia)
    }

    @Test fun consolidacionTiendaFinalizaSoloAlTerminarTodasLasZonas() = runBlocking {
        val tiendaDao=mockk<OperacionesTiendaDao>()
        every { db.operacionesTiendaDao() } returns tiendaDao
        val inv=InventarioTienda(12,1,"Noviembre 2026",campaniaId=7)
        val linea=LineaInventarioTienda(21,12,3,11,8,cantidadContada=6,codigoProductoCierre="ROP-003",nombreProductoCierre="Polera",rutaUbicacionCierre="P1")
        coEvery { tiendaDao.lineasInventario(12) } returns listOf(linea)
        coEvery { dao.buscarId(7) } returns campania.copy(tipo="TIENDA",ubicacionId=1)
        coEvery { dao.zonas(7) } returns listOf(ZonaCampania(7,11,"P1",estado="EN_CURSO",inventarioId=12))
        coEvery { dao.guardarDetalle(any()) } returns 1L
        coEvery { dao.entregarZonas(7,12,any()) } returns 1
        coEvery { dao.zonasPendientes(7) } returns 1
        ConsolidacionMensual.cerrarTienda(db,inv)
        coVerify(exactly=1) { dao.guardarDetalle(match { it.codigo=="ROP-003" && it.cantidadSistema==8 && it.cantidadContada==6 && it.ajusteAplicado }) }
        coVerify(exactly=0) { dao.finalizar(any(),any()) }
        val segundo=inv.copy(id=13)
        coEvery { tiendaDao.lineasInventario(13) } returns listOf(linea.copy(id=22,inventarioId=13,posicionId=12,cantidadContada=8))
        coEvery { dao.zonas(7) } returns listOf(ZonaCampania(7,12,"P2",estado="EN_CURSO",inventarioId=13))
        coEvery { dao.entregarZonas(7,13,any()) } returns 1
        coEvery { dao.zonasPendientes(7) } returns 0
        coEvery { dao.finalizar(7,any()) } returns 1
        ConsolidacionMensual.cerrarTienda(db,segundo)
        coVerify(exactly=1) { dao.guardarDetalle(match { it.inventarioId==13L && !it.ajusteAplicado }) }
        coVerify(exactly=1) { dao.finalizar(7,any()) }
    }
}
