package com.example.boxview.remoto

import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class IndicadorExternoMockKTest {
    @Test fun ignoraDatosInvalidosYSeleccionaFechaMasReciente() = runBlocking {
        val api = mockk<IndicadorExternoApi>()
        coEvery { api.dolar() } returns SerieIndicador(listOf(ValorIndicador("2026-02-01",900.0), ValorIndicador("",5000.0), ValorIndicador("2026-03-01",0.0), ValorIndicador("2026-01-01",800.0), ValorIndicador("2026-04-01",Double.POSITIVE_INFINITY)))
        val repo = IndicadorExternoRepository { api }
        assertEquals(ValorIndicador("2026-02-01",900.0),repo.dolar())
        coVerify(exactly=1) { api.dolar() }
    }
    @Test fun propagaErrorDeRedSinInventarCotizacion() = runBlocking {
        val api = mockk<IndicadorExternoApi>()
        coEvery { api.dolar() } throws IOException("red")
        assertTrue(runCatching { IndicadorExternoRepository { api }.dolar() }.exceptionOrNull() is IOException)
    }
    @Test fun respuestaSinValoresValidosEsError() = runBlocking {
        val api = mockk<IndicadorExternoApi>()
        coEvery { api.dolar() } returns SerieIndicador(listOf(ValorIndicador("2026-01-01",-1.0)))
        assertTrue(runCatching { IndicadorExternoRepository { api }.dolar() }.exceptionOrNull() is IllegalStateException)
    }
}
