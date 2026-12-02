package com.example.boxview.viewmodel

import com.example.boxview.modelo.*
import com.example.boxview.mensajeErrorUsuario
import org.junit.Assert.*
import org.junit.Test

class ReglasNegocioTest {
    @Test fun camposCatalogoRespetanLimites() {
        validarCamposCatalogo("ABC","AB",0)
        validarCamposCatalogo("A".repeat(80),"B".repeat(40),100000)
        listOf(Triple("AB","AB",0),Triple("A".repeat(81),"AB",0),Triple("ABC","A",0),Triple("ABC","B".repeat(41),0),Triple("ABC","AB",-1),Triple("ABC","AB",100001)).forEach { (n,c,m) ->
            assertThrows(IllegalArgumentException::class.java) { validarCamposCatalogo(n,c,m) }
        }
    }
    @Test fun codigosSeNormalizanYValidan() {
        assertEquals("Polera azul", limpiarTextoCatalogo("  Polera   azul  "))
        assertEquals("ROP-001",normalizarCodigoCatalogo(" rop-001 "))
        assertTrue(codigoCatalogoValido("ROP-001"))
        assertTrue(codigoCatalogoValido("A.B_C"))
        listOf("AB","-ABC","abc","ABC DEF","A".repeat(41)).forEach { assertFalse(codigoCatalogoValido(it)) }
        assertEquals("ROP-001",crearCodigoCatalogoAutomatico(1))
        assertEquals("ROP-1234",crearCodigoCatalogoAutomatico(1234))
    }
    @Test fun qrNoConfundeProductoConCaja() {
        assertEquals("QR-ABC",validarContenidoQr(" QR-ABC "))
        listOf("AB","CAJ-001","caj-002","ABC\nDEF","X".repeat(161)).forEach { assertThrows(IllegalArgumentException::class.java) { validarContenidoQr(it) } }
        assertTrue(coincideQrVinculado(" qr-abc ","QR-ABC"))
        assertFalse(coincideQrVinculado("ROP-001", "QR-ABC"))
        assertFalse(coincideQrVinculado("QR-ABC",null))
        assertFalse(coincideQrVinculado("QR-ABC",""))
    }
    @Test fun rutValidaDigitoVerificador() {
        assertTrue(rutValido("12.345.678-5"))
        assertTrue(rutValido("123456785"))
        assertFalse(rutValido("12.345.678-0"))
        assertFalse(rutValido("abc"))
        assertFalse(rutValido(""))
        assertTrue(rutValido("10.000.004-0"))
        assertTrue(rutValido("10.000.013-K"))
    }
    @Test fun claveNuevaDebeSerValidaYDistinta() {
        validarNuevaClave("anterior","nueva123")
        assertThrows(IllegalArgumentException::class.java) { validarNuevaClave("","nueva123") }
        assertThrows(IllegalArgumentException::class.java) { validarNuevaClave("anterior","1234567") }
        assertThrows(IllegalArgumentException::class.java) { validarNuevaClave("anterior","anterior") }
        assertThrows(IllegalArgumentException::class.java) { validarNuevaClave("anterior","á".repeat(37)) }
    }
    @Test fun estadosDeDespachoRepresentanLlegadaReal() {
        assertEquals("En tránsito",estadoDespachoParaBodega("EN_TRANSITO"))
        listOf("EN_REVISION","RECIBIDA","CON_DIFERENCIA").forEach { assertEquals("Llegó a tienda",estadoDespachoParaBodega(it)); assertTrue(llegadaATiendaRegistrada(it)) }
        assertEquals("Por preparar",estadoDespachoParaBodega("ORDEN_ASIGNADA"))
        assertEquals("Esperando revisión de despacho",estadoDespachoParaBodega("PENDIENTE_REVISION"))
        assertEquals("Cancelada",estadoDespachoParaBodega("CANCELADA"))
        assertEquals("Otro estado",estadoDespachoParaBodega("OTRO_ESTADO"))
        assertFalse(llegadaATiendaRegistrada("EN_TRANSITO"))
    }
    @Test fun fechaCampaniaDebeTenerMesYAno() {
        assertEquals("2026-11",mesCampaniaInventario("Noviembre 2026 - Estante A"))
        assertEquals("2026-01",mesCampaniaInventario(" enero 2026"))
        assertEquals("",mesCampaniaInventario("Estante A"))
        assertEquals("",mesCampaniaInventario("Mesfalso 2026"))
        assertEquals("",mesCampaniaInventario("Enero 1999"))
    }
    @Test fun erroresTecnicosNoSeExponenAlUsuario() {
        assertEquals("Revisa el dato",mensajeErrorUsuario(IllegalArgumentException(" Revisa el dato "),"Error"))
        assertEquals("Error",mensajeErrorUsuario(IllegalStateException("SQLite constraint"),"Error"))
        assertEquals("Error",mensajeErrorUsuario(RuntimeException("detalle"),"Error"))
        assertEquals("Error",mensajeErrorUsuario(IllegalStateException("x".repeat(141)),"Error"))
        assertEquals("Error",mensajeErrorUsuario(IllegalStateException(),"Error"))
    }
}
