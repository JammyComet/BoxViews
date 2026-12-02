package com.example.boxview.remoto
import org.junit.Assert.*
import org.junit.Test

class StockServidorTest {
    private val p = ProductoServidorResponse(17,"ROP-017","Polera","Vestuario",5,"QR-17",1,true)
    private val otro = p.copy(id=18,codigo="ROP-018",activo=false)
    private val stock = listOf(ExistenciaServidor(17,"ROP-017",1,"BODEGA",1,3), ExistenciaServidor(17,"ROP-017",1,"TIENDA",1,2), ExistenciaServidor(17,"ROP-017",1,"BODEGA",3,1))
    @Test fun saldosPorUbicacionNoSeConfunden() {
        val s = StockServidor(listOf(p),stock)
        assertEquals(3L,s.cantidad(17,"BODEGA",1)); assertEquals(4L,s.total("BODEGA")); assertEquals(2L,s.total("TIENDA")); assertEquals(6L,s.cantidad(17))
    }
    @Test fun minimoDeSucursalTienePrioridad() {
        val s = StockServidor(listOf(p,otro),stock,listOf(MinimoServidor(17,7)))
        assertEquals(7,s.minimo(p)); assertEquals(listOf("ROP-017"),s.alertas().map { it.codigo }); assertEquals(6L,s.alertas().single().disponible)
    }
    @Test fun restaurarMinimoGeneralNoCreaAlertasFalsas() {
        val s = StockServidor(listOf(p),stock)
        assertEquals(5,s.minimo(p)); assertTrue(s.alertas().isEmpty())
    }
    @Test fun saldoCeroSoloParaProductosDelCatalogo() {
        val s = StockServidor(listOf(p),emptyList())
        assertEquals(0L,s.alertas().single().disponible); assertEquals("ROP-017",s.alertas().single().codigo)
    }
    @Test fun indicadorExternoEscogeUltimoDatoValido() {
        assertEquals(900.0,seleccionarIndicador(listOf(ValorIndicador("2026-01-01",800.0),ValorIndicador("2026-01-02",900.0),ValorIndicador("2026-01-03",Double.NaN))).valor,0.0)
    }
    @Test fun indicadorVacioNoInventaUnValor() {
        assertTrue(runCatching { seleccionarIndicador(emptyList()) }.isFailure)
    }
}
