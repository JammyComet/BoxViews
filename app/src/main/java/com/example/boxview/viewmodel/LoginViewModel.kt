package com.example.boxview.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.repository.AuthRepository
import com.example.boxview.modelo.remote.UsuarioResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class LoginUiState(
    val correo: String = "",
    val clave: String = "",
    val cargando: Boolean = false,
    val error: String? = null,
    val usuario: UsuarioResponse? = null
)

class LoginViewModel(private val repository: AuthRepository): ViewModel() {
    private val _estado = MutableStateFlow(LoginUiState())
    val estado = _estado.asStateFlow()

    fun cambiarCorreo(correo: String) {
        _estado.value = _estado.value.copy(correo = correo, error = null)
    }

    fun cambiarClave(clave: String) {
        _estado.value = _estado.value.copy(clave = clave, error = null)
    }

    fun ingresar() {
        val actual = _estado.value
        if (actual.cargando) return
        if (!actual.correo.trim().matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) {
            _estado.value = actual.copy(error = "Correo inválido");
            return
        }
        if (actual.clave.length < 5) {
            _estado.value = actual.copy(error = "Contraseña demasiado corta");
            return
        }
        _estado.value = actual.copy(cargando = true, error = null, usuario = null)
        viewModelScope.launch {
            val resultado = repository.ingresar(actual.correo, actual.clave)
            _estado.value = resultado.fold(
                onSuccess = { _estado.value.copy(cargando = false, clave = "", usuario = it) },
                onFailure = { _estado.value.copy(
                    cargando = false,
                    error = if (it is HttpException && it.code() == 401) "Correo o contraseña incorrectos" else "No se pudo iniciar sesión"
                ) }
            )
        }
    }

    fun reiniciar() {
        _estado.value = LoginUiState()
    }

    class Factory(private val repository: AuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LoginViewModel(repository) as T
    }
}
