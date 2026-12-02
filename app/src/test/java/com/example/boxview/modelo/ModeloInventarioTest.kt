package com.example.boxview.modelo

import org.junit.Assert.*
import org.junit.Test

class ModeloInventarioTest {
    @Test fun rutaBodegaOrdenaNivelesYUsaCodigoComoAlternativa() {
        val raiz = Posicion(1, 2, "A", nombre = "Zona A")
        val nivel = Posicion(2, 2, "E1", padreId = 1)
        val hoja = Posicion(3, 2, "P1", nombre = "Nivel 1", padreId = 2)
        assertEquals("Zona A / E1 / Nivel 1", rutaBodega(hoja, listOf(hoja, raiz, nivel)))
        assertEquals("E1", nivel.etiqueta())
        assertEquals("Zona A", rutaBodega(raiz, emptyList()))
    }
    @Test fun rutaBodegaToleraPadreAusenteYCiclo() {
        val a = Posicion(1, 2, "A", padreId = 2)
        val b = Posicion(2, 2, "B", padreId = 1)
        assertEquals("A", rutaBodega(a, emptyList()))
        assertEquals("B / A", rutaBodega(a, listOf(a, b)))
        assertEquals("A", rutaBodega(a.copy(padreId = 1), listOf(a)))
    }
    @Test fun rutaTiendaOrdenaNivelesYEvitaCiclos() {
        val raiz = PosicionTienda(1, 2, "V", "VENTAS", "General", nombre = "Ventas")
        val hoja = PosicionTienda(2, 2, "E", "VENTAS", "General", padreId = 1)
        assertEquals("Ventas / E", rutaTienda(hoja, listOf(hoja, raiz)))
        assertEquals("E", hoja.etiqueta())
        assertEquals("E", rutaTienda(hoja, emptyList()))
        assertEquals("Ventas / E", rutaTienda(hoja, listOf(raiz.copy(padreId = 2), hoja)))
    }
    @Test fun resumenDistingueFaltantesSobrantesYSinContar() {
        val filas = listOf(FilaResumenInventario("ROP-1", "Polera", 10, 7),
            FilaResumenInventario("ROP-1", "Polera", 4, 6),
            FilaResumenInventario("ROP-1", "Polera", 5, null),
            FilaResumenInventario("ROP-2", "Abrigo", 2, 2))
        val resultado = resumirProductosInventario(filas)
        assertEquals(listOf("ROP-2", "ROP-1"), resultado.map { it.codigo })
        assertEquals(ResumenProductoInventario("ROP-1", "Polera", 19, 13, -1, 1, 3, 2, 2), resultado[1])
        assertEquals(ResumenProductoInventario("ROP-2", "Abrigo", 2, 2, 0, 0), resultado[0])
    }
    @Test fun resumenNoConfundeConteoPendienteConCeroFisico() {
        val filas = listOf(FilaResumenInventario("A", "Producto", 8, null),
            FilaResumenInventario("A", "Producto", 4, 0))
        val resumen = resumirProductosInventario(filas).single()
        assertEquals(1, resumen.registrosSinContar)
        assertEquals(-4, resumen.diferencia)
        assertEquals(4, resumen.faltantesBrutos)
        assertEquals(1, resumen.lineasConDiferencia)
        assertTrue(resumirProductosInventario(emptyList()).isEmpty())
    }
    @Test fun todosLosMesesSeNormalizan() {
        val meses = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
        meses.forEachIndexed { i, mes ->
            assertEquals("2026-${(i+1).toString().padStart(2, '0')}", mesCampaniaInventario("$mes 2026 - Inventario"))
        }
        assertTrue(Regex("[0-9]{4}-(0[1-9]|1[0-2])").matches(mesInventarioActual()))
    }

    @Test fun resumenMantieneIdentidadYTotalesEnDistintosSaldos() {
        data class Caso(val sistema: Int, val fisico: Int?, val diferencia: Int, val faltante: Int, val sobrante: Int)
        val casos=listOf(Caso(8,8,0,0,0),Caso(8,0,-8,8,0),Caso(0,5,5,0,5),Caso(10,null,0,0,0),Caso(100000,99999,-1,1,0))
        casos.forEach { caso ->
            val fila=FilaResumenInventario("ROP-003","Polera",caso.sistema,caso.fisico)
            val r=resumirProductosInventario(listOf(fila)).single()
            assertEquals("ROP-003",r.codigo); assertEquals("Polera",r.producto)
            assertEquals(caso.sistema,r.sistema); assertEquals(caso.fisico ?: 0,r.fisico)
            assertEquals(caso.diferencia,r.diferencia); assertEquals(caso.faltante,r.faltantesBrutos)
            assertEquals(caso.sobrante,r.sobrantesBrutos); assertEquals(if(caso.fisico==null) 1 else 0,r.registrosSinContar)
            assertEquals(r.sobrantesBrutos-r.faltantesBrutos,r.diferencia)
        }
        val iguales=resumirProductosInventario(listOf(FilaResumenInventario("B","Polera",1,1),FilaResumenInventario("A","Polera",2,1)))
        assertEquals(listOf("A","B"),iguales.map { it.codigo })
    }
}
