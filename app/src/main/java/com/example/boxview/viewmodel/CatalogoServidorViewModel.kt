package com.example.boxview.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.boxview.remoto.BoxViewApi
import com.example.boxview.remoto.CatalogoServidorRepository
import com.example.boxview.remoto.LoginServidorRequest
import com.example.boxview.remoto.ProductoServidorResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** Estado remoto independiente: nunca escribe en Room ni modifica existencias. */
data class CatalogoServidorUiState(
    val cargando: Boolean = false,
    val mensaje: String = "",
    val error: String = "",
    val conectado: Boolean = false,
    val usuario: String = "",
    val rol: String = "",
    val sucursal: Long? = null,
    val productos: List<ProductoServidorResponse> = emptyList()
)

class CatalogoServidorViewModel : ViewModel() {
    private val repositorio = CatalogoServidorRepository()
    private val _estado = MutableStateFlow(CatalogoServidorUiState())
    val estado = _estado.asStateFlow()
    private var api: BoxViewApi? = null
    private var token: String? = null // Solo memoria; no se guarda en Room ni SharedPreferences.

    fun verificarServidor(direccion: String) {
        if (_estado.value.cargando) return
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, error = "", mensaje = "")
            try {
                val (_, instancia) = repositorio.conectar(direccion)
                val respuesta = instancia.estado()
                _estado.value = _estado.value.copy(mensaje = "${respuesta.aplicacion}: ${respuesta.estado}")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _estado.value = _estado.value.copy(error = mensajeError(e)) }
            finally { _estado.value = _estado.value.copy(cargando = false) }
        }
    }

    fun iniciarSesion(direccion: String, correo: String, clave: String, sucursalLocal: Long) {
        if (_estado.value.cargando) return
        viewModelScope.launch {
            _estado.value = CatalogoServidorUiState(cargando = true)
            api = null
            token = null
            try {
                require(correo.isNotBlank() && clave.isNotBlank()) { "Ingresa el correo y contraseña del backend." }
                val (_, instancia) = repositorio.conectar(direccion)
                val sesion = instancia.iniciarSesion(LoginServidorRequest(correo.trim(), clave))
                require(sesion.rol == "ADMIN_SUCURSAL" && sesion.sucursalId == sucursalLocal) {
                    "La cuenta del servidor no corresponde al administrador de esta sucursal."
                }
                require(sesion.token.isNotBlank()) { "El servidor no devolvió un token válido." }
                val productos = instancia.catalogo("Bearer ${sesion.token}")
                api = instancia
                token = sesion.token
                _estado.value = CatalogoServidorUiState(
                    conectado = true, usuario = sesion.correo, rol = sesion.rol,
                    sucursal = sesion.sucursalId, productos = productos,
                    mensaje = "Sesión remota iniciada. Catálogo consultado correctamente."
                )
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                api = null
                token = null
                _estado.value = CatalogoServidorUiState(error = mensajeError(e))
            } finally { _estado.value = _estado.value.copy(cargando = false) }
        }
    }

    fun actualizarCatalogo() {
        if (_estado.value.cargando) return
        val instancia = api ?: return
        val actual = token ?: return
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, error = "", mensaje = "")
            try {
                val productos = instancia.catalogo("Bearer $actual")
                _estado.value = _estado.value.copy(productos = productos, mensaje = "Catálogo remoto actualizado.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (e is HttpException && e.code() == 401) {
                    token = null
                    api = null
                    _estado.value = CatalogoServidorUiState(error = "La sesión venció. Inicia sesión nuevamente.")
                } else _estado.value = _estado.value.copy(error = mensajeError(e))
            } finally { _estado.value = _estado.value.copy(cargando = false) }
        }
    }

    fun cerrarSesion() {
        if (_estado.value.cargando) return
        val instancia = api
        val actual = token
        api = null
        token = null
        _estado.value = CatalogoServidorUiState(mensaje = "Sesión remota cerrada en Android.")
        if (instancia != null && actual != null) {
            viewModelScope.launch {
                try { instancia.cerrarSesion("Bearer $actual") }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Token local descartado; revocación remota no confirmada. */ }
            }
        }
    }

    private fun mensajeError(error: Exception): String = when (error) {
        is HttpException -> when (error.code()) {
            401 -> "Credenciales incorrectas o sesión vencida (401)."
            403 -> "La cuenta no tiene permiso para consultar este catálogo (403)."
            404 -> "Ruta no encontrada (404). Revisa el backend ejecutado."
            else -> "El servidor devolvió HTTP ${error.code()}."
        }
        is IOException -> "Sin conexión. Verifica Spring Boot, el puerto y la dirección del emulador."
        is IllegalArgumentException -> error.message ?: "Revisa los datos ingresados."
        else -> "No se pudo consultar el servidor: ${error.message ?: "error inesperado"}."
    }
}
