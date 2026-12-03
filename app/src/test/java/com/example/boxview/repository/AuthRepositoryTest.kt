package com.example.boxview.repository

import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*

class AuthRepositoryTest {
    private val api = mockk<BoxViewApi>()
    private val dao = mockk<TokenDao>(relaxed = true)
    private val repo = AuthRepositoryImpl(api, dao)

    @Test
    fun guardaToken() = runTest {
        // Arrange
        val usuario = UsuarioResponse(1, "Camila", "a@b.cl", "OPERADOR_BODEGA", true, null, 1)
        coEvery { api.ingresar(any()) } returns LoginResponse("jwt", usuario)

        // Act
        val respuesta = repo.ingresar("a@b.cl", "12345678")

        // Assert
        assertEquals(usuario, respuesta.getOrThrow())
        coVerify { dao.guardar(TokenSesion(token = "jwt")) }
    }

    @Test
    fun errorNoGuardaToken() = runTest {
        // Arrange
        coEvery { api.ingresar(any()) } throws java.io.IOException("Sin conexión")

        // Act
        val respuesta = repo.ingresar("a@b.cl", "12345678")

        // Assert
        assertTrue(respuesta.isFailure)
        coVerify(exactly = 0) { dao.guardar(any()) }
    }

    @Test
    fun cerrarSesionBorraToken() = runTest {
        // Arrange: el DAO permite borrar la sesión.

        // Act
        repo.cerrarSesion()

        // Assert
        coVerify(exactly = 1) { dao.borrar() }
    }
}
