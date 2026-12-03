package com.example.boxview.repository

import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*

class ProductoRepositoryTest {
    private val api = mockk<BoxViewApi>()
    private val dao = mockk<TokenDao>()
    private val repo = ProductoRepository(api, dao)

    @Test
    fun consultaConToken() = runTest {
        // Arrange
        coEvery { dao.leer() } returns "jwt"
        coEvery { api.productos("Bearer jwt", 1) } returns emptyList()

        // Act
        val productos = repo.listarProductos(1)

        // Assert
        assertTrue(productos.isEmpty())
        coVerify { api.productos("Bearer jwt", 1) }
    }

    @Test
    fun sinTokenNoConsulta() = runTest {
        // Arrange
        coEvery { dao.leer() } returns null

        // Act
        val respuesta = runCatching { repo.listarProductos(1) }

        // Assert
        assertTrue(respuesta.isFailure)
        coVerify(exactly = 0) { api.productos(any(), any()) }
    }

    @Test
    fun actualizaConSucursalYToken() = runTest {
        // Arrange
        val datos = ProductoRequest("Polera blanca", "Poleras", 6)
        val producto = Producto(1, "ROP-001", "Polera blanca", "Poleras")
        coEvery { dao.leer() } returns "jwt"
        coEvery { api.actualizarProducto("Bearer jwt", 1, 2, datos) } returns producto

        // Act
        val actualizado = repo.actualizarProducto(1, 2, datos)

        // Assert
        assertEquals(producto, actualizado)
        coVerify { api.actualizarProducto("Bearer jwt", 1, 2, datos) }
    }
}
