package com.example.boxview.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.mensajeErrorUsuario
import com.example.boxview.modelo.Producto
import com.example.boxview.modelo.mesCampaniaInventario
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.InventarioRepository
import com.example.boxview.repository.ProductoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class InventarioMensualViewModel(app: Application) : AndroidViewModel(app) {
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val inventario = InventarioRepository(RetrofitService.api, token)
    private val catalogo = ProductoRepository(RetrofitService.api, token)

    fun campanias(tipo: String, id: Long) =
        DatosRemotos.observar(emptyList<CampaniaResponse>()) { inventario.campanias(tipo, id) }

    fun productos(sid: Long) = DatosRemotos.observar(emptyList<Producto>()) { catalogo.listarProductos(sid) }

    fun normalizarMes(texto: String): String =
        if (texto.matches(Regex("20[0-9]{2}-(0[1-9]|1[0-2])"))) texto else mesCampaniaInventario(texto)

    fun incrementarConteo(cantidad: String?): String =
        ((cantidad?.toIntOrNull() ?: 0) + 1).coerceAtMost(1_000_000).toString()

    fun cantidadesValidas(conteos: Map<Long, String>): Boolean =
        conteos.size <= 500 && conteos.values.all { it.toIntOrNull()?.let { n -> n in 0..1_000_000 } == true }

    fun abrir(
        tipo: String,
        id: Long,
        mes: String,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        val mesValido = normalizarMes(mes)
        require(mesValido.isNotBlank()) { "Indica el mes en formato AAAA-MM" }
        inventario.abrirCampania(CampaniaRequest(tipo, id, mesValido))
        "Inventario mensual abierto"
    }

    fun actualizar(id: Long, datos: ActualizacionCampaniaRequest, respuesta: (Boolean, String) -> Unit) = realizar(respuesta) {
        inventario.actualizarCampania(id, datos)
        when (datos.estado) {
            "AVANCE" -> "Avance guardado"
            "ENTREGADA" -> "Conteo entregado a jefatura"
            "PENDIENTE" -> "Estante devuelto para reconteo"
            "EN_CURSO" -> "Conteo asignado"
            "CONTADA" -> "Conteo cerrado"
            "CANCELADA" -> "Inventario cancelado"
            else -> "Inventario actualizado"
        }
    }

    private fun realizar(respuesta: (Boolean, String) -> Unit, tarea: suspend () -> String) {
        viewModelScope.launch {
            try {
                val mensaje = tarea()
                DatosRemotos.actualizar()
                AvisosOperacion.confirmar(mensaje)
                respuesta(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeErrorUsuario(e, "No se pudo actualizar el inventario")) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            InventarioMensualViewModel(app) as T
    }
}
