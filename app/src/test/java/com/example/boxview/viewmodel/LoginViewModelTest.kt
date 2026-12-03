package com.example.boxview.viewmodel

import com.example.boxview.repository.AuthRepository
import com.example.boxview.modelo.remote.UsuarioResponse
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val repo = mockk<AuthRepository>()
    private lateinit var vm: LoginViewModel

    @Before
    fun preparar() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = LoginViewModel(repo)
    }

    @After
    fun terminar() {
        Dispatchers.resetMain()
    }

    @Test
    fun correoInvalido() {
        // Arrange
        vm.cambiarCorreo("correo")
        vm.cambiarClave("12345678")

        // Act
        vm.ingresar()

        // Assert
        assertEquals("Correo inválido", vm.estado.value.error)
        coVerify(exactly = 0) { repo.ingresar(any(), any()) }
    }

    @Test
    fun claveCorta() {
        // Arrange
        vm.cambiarCorreo("a@b.cl")
        vm.cambiarClave("123")

        // Act
        vm.ingresar()

        // Assert
        assertEquals("Contraseña demasiado corta", vm.estado.value.error)
        coVerify(exactly = 0) { repo.ingresar(any(), any()) }
    }

    @Test
    fun ingresoCorrecto() = runTest {
        // Arrange
        val usuario = UsuarioResponse(1, "Camila", "a@b.cl", "OPERADOR_BODEGA", true, null, 1)
        coEvery { repo.ingresar(any(), any()) } returns Result.success(usuario)
        vm.cambiarCorreo("a@b.cl")
        vm.cambiarClave("12345678")

        // Act
        vm.ingresar()

        // Assert
        assertEquals(usuario, vm.estado.value.usuario)
        assertFalse(vm.estado.value.cargando)
        coVerify(exactly = 1) { repo.ingresar("a@b.cl", "12345678") }
    }
}
