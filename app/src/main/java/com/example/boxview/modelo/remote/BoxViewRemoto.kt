package com.example.boxview.modelo.remote

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import java.io.IOException

internal suspend fun TokenDao.autorizacion(): String =
    "Bearer " + (leer()?.takeIf(String::isNotBlank) ?: throw SesionNoDisponible())

private class SesionNoDisponible : IllegalStateException("Debes iniciar sesión")

internal fun UsuarioResponse.comoUsuario() = Usuario(
    id, nombre, correo, rol, activo, rut, sucursalResponsableId
)

internal enum class ErrorConsulta(val mensaje: String) {
    CONEXION("No se pudo conectar con BoxView."),

    SERVIDOR("El servidor no pudo completar la consulta."),

    SIN_PERMISO("Tu cuenta no tiene permiso para consultar esta información."),

    SESION("Tu sesión terminó. Vuelve a iniciar sesión.")
}

// La revisión hace que cada pantalla consulte sus datos después de una operación o un reintento.
internal object DatosRemotos {
    private val revision = MutableStateFlow(0L)
    private val pendientes = MutableStateFlow(0)
    val consultasPendientes = pendientes.asStateFlow()
    private val problema = MutableStateFlow<ErrorConsulta?>(null)
    val error = problema.asStateFlow()

    fun limpiarError() {
        problema.value = null
    }

    fun actualizar() {
        limpiarError()
        revision.update { it + 1 }
    }

    fun registrarSesionVencida() {
        problema.value = ErrorConsulta.SESION
    }

    fun <T> observar(alFallar: T, consultar: suspend () -> T) = revision.map { intento ->
        pendientes.update { it + 1 }
        try {
            consultar()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fallo = when {
                e is SesionNoDisponible || e is HttpException && e.code() == 401 -> ErrorConsulta.SESION
                e is HttpException && e.code() == 403 -> ErrorConsulta.SIN_PERMISO
                e is IOException -> ErrorConsulta.CONEXION
                else -> ErrorConsulta.SERVIDOR
            }
            if (revision.value == intento) problema.update { anterior ->
                if (anterior == ErrorConsulta.SESION) anterior else fallo
            }
            alFallar
        } finally {
            pendientes.update { it - 1 }
        }
    }
}
